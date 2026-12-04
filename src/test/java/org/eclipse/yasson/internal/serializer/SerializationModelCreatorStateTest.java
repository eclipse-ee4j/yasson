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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import jakarta.json.bind.adapter.JsonbAdapter;
import jakarta.json.bind.annotation.JsonbProperty;
import jakarta.json.bind.config.PropertyVisibilityStrategy;

import org.eclipse.yasson.internal.JsonBindingBuilder;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/**
 * Regression tests for edge cases in the serialization model builder that
 * involve JDK types in {@code Object}-typed containers, adapters whose
 * {@code toType} is {@code Object}, per-property nillability customisation
 * sharing a type with a sibling property, and mutually-referencing adapters.
 */
public class SerializationModelCreatorStateTest {

    // -----------------------------------------------------------------------
    // Shared helper: a PropertyVisibilityStrategy that exposes every field,
    // including private ones in JDK classes.
    // -----------------------------------------------------------------------

    private static final PropertyVisibilityStrategy ALL_FIELDS = new PropertyVisibilityStrategy() {
        @Override
        public boolean isVisible(Field field) {
            return true;
        }

        @Override
        public boolean isVisible(Method method) {
            return false;
        }
    };

    // -----------------------------------------------------------------------
    // JDK types at runtime inside Object-typed containers
    // (requires a visibility strategy that exposes all private fields)
    // -----------------------------------------------------------------------

    /**
     * Serializing a {@code List<Object>} whose runtime element is an {@code Enum}
     * with a visibility strategy that exposes all private fields must not throw
     * {@code Exception}. The enum constant must appear as its
     * name string.
     */
    @Test
    public void listOfObjectHoldingEnum_withAllFieldsVisible() throws Exception {
        try (Jsonb jsonb = new JsonBindingBuilder()
                .withConfig(new JsonbConfig().withPropertyVisibilityStrategy(ALL_FIELDS))
                .build()) {
            List<Object> list = List.of(Color.RED);
            String json = assertDoesNotThrow(
                    () -> jsonb.toJson(list),
                    "Serializing List<Object> containing an enum must not throw Exception");
            assertEquals("[\"RED\"]", json);
        }
    }

    /**
     * Serializing a {@code Map<String, Object>} whose runtime value is an enum
     * with a visibility strategy that exposes all private fields must not throw
     * {@code Exception}.
     */
    @Test
    public void mapStringObjectHoldingEnum_withAllFieldsVisible() throws Exception {
        try (Jsonb jsonb = new JsonBindingBuilder()
                .withConfig(new JsonbConfig().withPropertyVisibilityStrategy(ALL_FIELDS))
                .build()) {
            Map<String, Object> map = Map.of("color", Color.RED);
            String json = assertDoesNotThrow(
                    () -> jsonb.toJson(map),
                    "Serializing Map<String,Object> containing an enum value must not throw Exception");
            assertEquals("{\"color\":\"RED\"}", json);
        }
    }

    /**
     * Serializing a {@code Map<Object, String>} whose runtime key is an enum
     * with a visibility strategy that exposes all private fields must not throw
     * {@code Exception}.
     */
    @Test
    public void mapObjectKeyHoldingEnum_withAllFieldsVisible() throws Exception {
        try (Jsonb jsonb = new JsonBindingBuilder()
                .withConfig(new JsonbConfig().withPropertyVisibilityStrategy(ALL_FIELDS))
                .build()) {
            Map<Object, String> map = Map.of(Color.RED, "value");
            String json = assertDoesNotThrow(
                    () -> jsonb.toJson(map),
                    "Serializing Map<Object,String> with an enum key must not throw Exception");
            assertEquals("{\"RED\":\"value\"}", json);
        }
    }

    /**
     * Serializing an {@code Object[]} whose runtime element is a {@link Path}
     * with a visibility strategy that exposes all private fields must not throw
     * {@code Exception}.
     */
    @Test
    public void objectArrayHoldingPath_withAllFieldsVisible() throws Exception {
        try (Jsonb jsonb = new JsonBindingBuilder()
                .withConfig(new JsonbConfig().withPropertyVisibilityStrategy(ALL_FIELDS))
                .build()) {
            Object[] array = {Paths.get("/tmp/test.txt")};
            String json = assertDoesNotThrow(
                    () -> jsonb.toJson(array),
                    "Serializing Object[] containing a Path element must not throw Exception");
            assertNotNull(json);
        }
    }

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

    // -----------------------------------------------------------------------
    // Supporting model types and adapters
    // -----------------------------------------------------------------------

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
