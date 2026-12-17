/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0,
 * or the Eclipse Distribution License v. 1.0 which is available at
 * http://www.eclipse.org/org/documents/edl-v10.php.
 *
 * SPDX-License-Identifier: EPL-2.0 OR BSD-3-Clause
 */

package org.eclipse.yasson.internal.serializer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import jakarta.json.bind.adapter.JsonbAdapter;
import jakarta.json.bind.annotation.JsonbProperty;
import jakarta.json.bind.annotation.JsonbTypeAdapter;

import java.util.List;
import java.util.Map;

/**
 * Regression tests for edge cases in the serialization model builder that
 * involve adapters whose {@code toType} is {@code Object}, per-property
 * nillability customisation sharing a type with a sibling property,
 * adapter cycles, and adapters bound to the runtime type of a value.
 */
public class SerializationModelCreatorStateTest {

    // -----------------------------------------------------------------------
    // Adapter whose toType is Object
    // -----------------------------------------------------------------------

    /**
     * An adapter registered via {@code withAdapters} with {@code toType == Object}
     * must not throw {@code Exception} when the adapted type is
     * serialized directly as a root value.
     */
    @Test
    public void adapterToObject_rootValue() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(
                new JsonbConfig().withAdapters(new FooToObjectAdapter()))) {
            String json = assertDoesNotThrow(
                    () -> jsonb.toJson(new Foo("hello")),
                    "Serializing root Foo via JsonbAdapter<Foo,Object> must not throw Exception");
            assertEquals("\"hello\"", json);
        }
    }

    /**
     * Same adapter but the adapted type is an element inside a {@code List}.
     */
    @Test
    public void adapterToObject_insideList() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(
                new JsonbConfig().withAdapters(new FooToObjectAdapter()))) {
            List<Foo> list = List.of(new Foo("hello"), new Foo("world"));
            String json = assertDoesNotThrow(
                    () -> jsonb.toJson(list),
                    "Serializing List<Foo> via JsonbAdapter<Foo,Object> must not throw Exception");
            assertEquals("[\"hello\",\"world\"]", json);
        }
    }

    /**
     * Same adapter but the adapted type is a property of a bean.
     */
    @Test
    public void adapterToObject_beanProperty() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(
                new JsonbConfig().withAdapters(new FooToObjectAdapter()))) {
            FooHolder holder = new FooHolder(new Foo("hello"));
            String json = assertDoesNotThrow(
                    () -> jsonb.toJson(holder),
                    "Serializing a bean with a Foo property via JsonbAdapter<Foo,Object> must not throw Exception");
            assertEquals("{\"foo\":\"hello\"}", json);
        }
    }

    // -----------------------------------------------------------------------
    // Per-property nillability on sibling properties of the same type
    // -----------------------------------------------------------------------

    /**
     * Two sibling properties of the same user-defined type: the first is annotated
     * {@code @JsonbProperty(nillable = true)}, the second is not.  When both are
     * {@code null} the nillable property must appear as {@code null} in the output
     * and the plain one must be omitted — regardless of declaration order.
     */
    @Test
    public void nillableFirst_thenPlain_sameBeanType() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            NillableFirstBean bean = new NillableFirstBean();
            // both a and b are null
            String json = jsonb.toJson(bean);
            assertEquals("{\"a\":null}", json,
                    "Nillable property 'a' must appear as null; non-nillable 'b' must be omitted");
        }
    }

    /**
     * Same as above but with the declaration order reversed so that the
     * non-nillable property is built first and may seed the shared cache.
     */
    @Test
    public void plainFirst_thenNillable_sameBeanType() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            PlainFirstBean bean = new PlainFirstBean();
            // both a and b are null
            String json = jsonb.toJson(bean);
            assertEquals("{\"b\":null}", json,
                    "Nillable property 'b' must appear as null; non-nillable 'a' must be omitted");
        }
    }

    // -----------------------------------------------------------------------
    // Mutually-referencing adapters
    // -----------------------------------------------------------------------

    /**
     * Two adapters {@code A→B} and {@code B→A} registered together create a
     * cycle in the serializer-build graph.  Attempting to serialise an {@code A}
     * must throw {@code JsonbException} rather than producing a
     * {@code StackOverflowError}.
     */
    @Test
    public void mutualAdapterCycle_throwsJsonbException() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(
                new JsonbConfig().withAdapters(new AToBAdapter(), new BToAAdapter()))) {
            assertThrows(JsonbException.class,
                    () -> jsonb.toJson(new A()),
                    "Mutual adapter cycle (A→B, B→A) must throw JsonbException, not StackOverflowError");
        }
    }

    /**
     * Three adapters {@code A→B}, {@code B→C} and {@code C→A} close a cycle only on the
     * third hop. Detection must follow the whole sequence of adapter targets, not only
     * direct back-references.
     */
    @Test
    public void threeHopAdapterCycle_throwsJsonbException() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(
                new JsonbConfig().withAdapters(new Hop1Adapter(), new Hop2Adapter(), new Hop3Adapter()))) {
            JsonbException e = assertThrows(JsonbException.class,
                    () -> jsonb.toJson(new Hop1()),
                    "Adapter cycle Hop1→Hop2→Hop3→Hop1 must throw JsonbException, not StackOverflowError");
            assertTrue(e.getMessage().contains(Hop1.class.getName()),
                    "Message must name the type that closed the cycle: " + e.getMessage());
        }
    }

    /** The cycle is found when the cyclic type is a bean property, not only a root value. */
    @Test
    public void threeHopAdapterCycle_beanProperty() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(
                new JsonbConfig().withAdapters(new Hop1Adapter(), new Hop2Adapter(), new Hop3Adapter()))) {
            assertThrows(JsonbException.class, () -> jsonb.toJson(new Hop1Holder()));
        }
    }

    /** A chain of adapters that ends in a plain type is not a cycle and must still serialize. */
    @Test
    public void adapterChainWithoutCycle_serializes() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(
                new JsonbConfig().withAdapters(new Hop1Adapter(), new Hop2Adapter(), new Hop3ToStringAdapter()))) {
            assertEquals("\"end\"", jsonb.toJson(new Hop1()));
        }
    }

    // -----------------------------------------------------------------------
    // Class-level @JsonbTypeAdapter on the runtime type of an Object-typed value
    // -----------------------------------------------------------------------

    /** The declared type is {@code Object}, so the class-level adapter is only found from the runtime class. */
    @Test
    public void runtimeTypeAdapter_objectProperty() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            RuntimeAdaptedHolder holder = new RuntimeAdaptedHolder();
            holder.value = new RuntimeAdapted("x");
            assertEquals("{\"value\":\"adapted:x\"}", jsonb.toJson(holder));
        }
    }

    /** Same, for the elements of a raw {@code List<Object>} and the values of a {@code Map<String, Object>}. */
    @Test
    public void runtimeTypeAdapter_objectContainers() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            List<Object> list = List.of(new RuntimeAdapted("a"), new RuntimeAdapted("b"));
            assertEquals("[\"adapted:a\",\"adapted:b\"]", jsonb.toJson(list));
            Map<String, Object> map = Map.of("k", new RuntimeAdapted("c"));
            assertEquals("{\"k\":\"adapted:c\"}", jsonb.toJson(map));
        }
    }

    /** A runtime class without the annotation keeps its ordinary bean serialization. */
    @Test
    public void runtimeTypeWithoutAdapter_stillBean() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            RuntimeAdaptedHolder holder = new RuntimeAdaptedHolder();
            holder.value = new Inner();
            assertEquals("{\"value\":{}}", jsonb.toJson(holder));
        }
    }

    // -----------------------------------------------------------------------
    // Records with an enum component (issue 596)
    // -----------------------------------------------------------------------

    /** Records holding a nested record and an enum serialize without a class model failure. */
    @Test
    public void recordWithEnumComponent() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            ColoredPoint point = new ColoredPoint(new Point(1, 2), Color.BLUE);
            assertEquals("{\"c\":\"BLUE\",\"p\":{\"x\":1,\"y\":2}}", jsonb.toJson(point));
            Rectangle rectangle = new Rectangle(point, new ColoredPoint(new Point(3, 4), Color.RED));
            assertEquals("{\"lowerRight\":{\"c\":\"RED\",\"p\":{\"x\":3,\"y\":4}},"
                                 + "\"upperLeft\":{\"c\":\"BLUE\",\"p\":{\"x\":1,\"y\":2}}}",
                         jsonb.toJson(rectangle));
        }
    }

    // -----------------------------------------------------------------------
    // Supporting model types and adapters
    // -----------------------------------------------------------------------

    public record Point(int x, int y) { }

    public record ColoredPoint(Point p, Color c) { }

    public record Rectangle(ColoredPoint upperLeft, ColoredPoint lowerRight) { }

    // --- three-hop adapter cycle models ---

    public static final class Hop1 { }
    public static final class Hop2 { }
    public static final class Hop3 { }

    public static final class Hop1Holder {
        public Hop1 hop = new Hop1();
    }

    public static final class Hop1Adapter implements JsonbAdapter<Hop1, Hop2> {
        @Override
        public Hop2 adaptToJson(Hop1 o) { return new Hop2(); }
        @Override
        public Hop1 adaptFromJson(Hop2 o) { return new Hop1(); }
    }

    public static final class Hop2Adapter implements JsonbAdapter<Hop2, Hop3> {
        @Override
        public Hop3 adaptToJson(Hop2 o) { return new Hop3(); }
        @Override
        public Hop2 adaptFromJson(Hop3 o) { return new Hop2(); }
    }

    /** Closes the cycle: Hop3 back to Hop1. */
    public static final class Hop3Adapter implements JsonbAdapter<Hop3, Hop1> {
        @Override
        public Hop1 adaptToJson(Hop3 o) { return new Hop1(); }
        @Override
        public Hop3 adaptFromJson(Hop1 o) { return new Hop3(); }
    }

    /** Ends the chain: Hop3 to a String. */
    public static final class Hop3ToStringAdapter implements JsonbAdapter<Hop3, String> {
        @Override
        public String adaptToJson(Hop3 o) { return "end"; }
        @Override
        public Hop3 adaptFromJson(String o) { return new Hop3(); }
    }

    // --- runtime type adapter models ---

    public static final class RuntimeAdaptedHolder {
        public Object value;
    }

    @JsonbTypeAdapter(RuntimeAdaptedAdapter.class)
    public static final class RuntimeAdapted {
        public final String name;
        public RuntimeAdapted(String name) { this.name = name; }
    }

    public static final class RuntimeAdaptedAdapter implements JsonbAdapter<RuntimeAdapted, String> {
        @Override
        public String adaptToJson(RuntimeAdapted o) { return "adapted:" + o.name; }
        @Override
        public RuntimeAdapted adaptFromJson(String s) { return new RuntimeAdapted(s); }
    }

    public enum Color { RED, GREEN, BLUE }

    // --- adapter-to-Object models ---

    public static final class Foo {
        public final String value;
        public Foo(String value) { this.value = value; }
        public Foo() { this.value = null; }
    }

    public static final class FooHolder {
        public Foo foo;
        public FooHolder(Foo foo) { this.foo = foo; }
        public FooHolder() {}
    }

    /** Adapts {@code Foo} to {@code Object} by returning its {@code value} string. */
    public static final class FooToObjectAdapter implements JsonbAdapter<Foo, Object> {
        @Override
        public Object adaptToJson(Foo foo) {
            return foo.value;
        }
        @Override
        public Foo adaptFromJson(Object o) {
            return new Foo(o == null ? null : o.toString());
        }
    }

    // --- nillable-sibling models ---

    /** Nillable property declared before the plain one. */
    public static final class NillableFirstBean {
        @JsonbProperty(nillable = true)
        public Inner a;
        public Inner b;
    }

    /** Plain (non-nillable) property declared before the nillable one. */
    public static final class PlainFirstBean {
        public Inner a;
        @JsonbProperty(nillable = true)
        public Inner b;
    }

    /** Shared sibling property type. */
    public static final class Inner {
        public String data;
    }

    // --- mutual-adapter models ---

    public static final class A { public String name = "A"; }
    public static final class B { public String name = "B"; }

    public static final class AToBAdapter implements JsonbAdapter<A, B> {
        @Override
        public B adaptToJson(A a) { return new B(); }
        @Override
        public A adaptFromJson(B b) { return new A(); }
    }

    public static final class BToAAdapter implements JsonbAdapter<B, A> {
        @Override
        public A adaptToJson(B b) { return new A(); }
        @Override
        public B adaptFromJson(A a) { return new B(); }
    }
}
