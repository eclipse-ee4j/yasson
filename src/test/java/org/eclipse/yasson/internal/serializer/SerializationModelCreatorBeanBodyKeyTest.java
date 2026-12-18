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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.annotation.JsonbProperty;

import org.eclipse.yasson.internal.JsonBinding;
import org.eclipse.yasson.internal.JsonbContext;
import org.eclipse.yasson.internal.ReflectionUtils;
import org.junit.jupiter.api.Test;

/**
 * The bean body cache must not grow with the number of routes to a bean. Every route to a
 * non-generic bean shares one body, while a generic bean reached with different type
 * arguments keeps separate bodies. Recursive types must serialize the same from any route.
 */
public class SerializationModelCreatorBeanBodyKeyTest {

    // -----------------------------------------------------------------------
    // Cache size: diamond and fully connected models
    // -----------------------------------------------------------------------

    /** A reaches D through B and through C. D must be built once. */
    @Test
    public void diamond_buildsSharedBeanOnce() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            DiamondA a = new DiamondA();
            a.b = new DiamondB();
            a.b.d = new DiamondD();
            a.b.d.x = "viaB";
            a.c = new DiamondC();
            a.c.d = new DiamondD();
            a.c.d.x = "viaC";

            assertEquals("{\"b\":{\"d\":{\"x\":\"viaB\"}},\"c\":{\"d\":{\"x\":\"viaC\"}}}", jsonb.toJson(a));
            assertEquals(4, beanBodies(jsonb).size(), "one body each for A, B, C and D: " + beanBodies(jsonb).keySet());
        }
    }

    /**
     * Diamonds stacked on top of each other: every level doubles the number of routes to the bottom bean,
     * so keying bodies by route needs 2^levels bodies for the last level, while keying by type needs one
     * body per class. Asserting the body count rather than the elapsed time keeps the test deterministic.
     */
    @Test
    public void stackedDiamonds_bodyCountGrowsLinearly() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            Object root = populate(S0.class);
            String json = jsonb.toJson(root);

            int leaves = json.split("\"end\"", -1).length - 1;
            assertEquals(1 << STACKED_LEVELS, leaves, "every route to the bottom bean is written: " + json);

            // three classes per level (top, left, right) and the bottom bean
            int expected = 3 * STACKED_LEVELS + 1;
            assertEquals(expected, beanBodies(jsonb).size(), "one body per class: " + beanBodies(jsonb).keySet());

            // serializing again must reuse the bodies instead of building new ones
            assertEquals(json, jsonb.toJson(root));
            assertEquals(expected, beanBodies(jsonb).size(), "second call must not add bodies");
        }
    }

    /** Every class has a field of every other class, so the number of routes grows factorially. */
    @Test
    public void fullyConnected_buildsOneBodyPerClass() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            C1 c1 = new C1();
            c1.c2 = new C2();
            c1.c2.c3 = new C3();
            c1.c2.c3.c4 = new C4();
            c1.c2.c3.c4.c5 = new C5();
            c1.c2.c3.c4.c5.c1 = c1;
            assertEquals("{\"c2\":{\"c3\":{\"c4\":{\"c5\":{}}}}}",
                         toJsonIgnoringCycle(jsonb, c1));
            int bodies = beanBodies(jsonb).size();
            assertTrue(bodies <= 5, "expected at most one body per class, got " + bodies + ": " + beanBodies(jsonb).keySet());
        }
    }

    // -----------------------------------------------------------------------
    // Recursive types serialize identically from any route
    // -----------------------------------------------------------------------

    /** Mutual recursion, entered at the parent first and then through the child. */
    @Test
    public void mutualRecursion_sameJsonFromEveryRoute() throws Exception {
        Department department = new Department();
        department.name = "dev";
        Employee employee = new Employee();
        employee.name = "ann";
        department.staff = List.of(employee);
        // employee.dept stays null: the type is recursive, the instances are not

        try (Jsonb jsonb = JsonbBuilder.create()) {
            String viaDepartment = jsonb.toJson(department);
            String viaEmployee = jsonb.toJson(employee);
            String viaDepartmentAgain = jsonb.toJson(department);
            assertEquals("{\"name\":\"dev\",\"staff\":[{\"name\":\"ann\"}]}", viaDepartment);
            assertEquals("{\"name\":\"ann\"}", viaEmployee);
            assertEquals(viaDepartment, viaDepartmentAgain);
        }
        try (Jsonb jsonb = JsonbBuilder.create()) {
            // entered through the child first, so the child body is built as a root
            assertEquals("{\"name\":\"ann\"}", jsonb.toJson(employee));
            assertEquals("{\"name\":\"dev\",\"staff\":[{\"name\":\"ann\"}]}", jsonb.toJson(department));
        }
    }

    /** Real depth through a recursive type: the back-reference must work at every level. */
    @Test
    public void mutualRecursion_populatedBackReferences() throws Exception {
        Department department = new Department();
        department.name = "dev";
        Employee employee = new Employee();
        employee.name = "ann";
        Department parent = new Department();
        parent.name = "corp";
        employee.dept = parent;
        department.staff = List.of(employee);

        try (Jsonb jsonb = JsonbBuilder.create()) {
            assertEquals("{\"name\":\"dev\",\"staff\":[{\"dept\":{\"name\":\"corp\"},\"name\":\"ann\"}]}",
                         jsonb.toJson(department));
        }
    }

    // -----------------------------------------------------------------------
    // Generic beans keep a separate body per type argument
    // -----------------------------------------------------------------------

    /**
     * Box&lt;T&gt; reached as Box&lt;String&gt; and as Box&lt;Integer&gt; needs two bodies. Both are resolved
     * types, so they are keyed by type and no path keys are needed.
     */
    @Test
    public void genericBean_separateBodyPerTypeArgument() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            Holder holder = new Holder();
            holder.strings = new Outer<>();
            holder.strings.box = new Box<>();
            holder.strings.box.value = "text";
            holder.numbers = new Outer<>();
            holder.numbers.box = new Box<>();
            holder.numbers.box.value = 5;

            String expected = "{\"numbers\":{\"box\":{\"value\":5}},\"strings\":{\"box\":{\"value\":\"text\"}}}";
            assertEquals(expected, jsonb.toJson(holder));
            assertEquals(2, typeKeys(jsonb, Outer.class), "one body per Outer argument: " + beanBodies(jsonb).keySet());
            assertEquals(2, typeKeys(jsonb, Box.class), "one body per Box argument: " + beanBodies(jsonb).keySet());
            assertEquals(0, pathKeys(jsonb, Outer.class), "Outer is self contained: " + beanBodies(jsonb).keySet());
            assertEquals(0, pathKeys(jsonb, Box.class), "Box is self contained: " + beanBodies(jsonb).keySet());

            // and again, now that the bodies exist
            assertEquals(expected, jsonb.toJson(holder));
            assertEquals(2, typeKeys(jsonb, Box.class), "second call must not add bodies");
        }
    }

    // -----------------------------------------------------------------------
    // Beans that are not self contained are keyed by their type path
    // -----------------------------------------------------------------------

    /**
     * A non-static inner class of a generic outer class resolves its members from the outer type's
     * arguments, and its own type is the same {@code GenOuter<T>.In} for every outer argument. Keying by
     * that type would let the first route decide the member types for all routes.
     */
    @Test
    public void innerClassOfGenericOuter_separateBodyPerOuterArgument() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            InnerHolder holder = new InnerHolder();
            holder.strings = new GenOuter<>();
            holder.strings.in = holder.strings.new In();
            holder.strings.in.inner = "text";
            holder.numbers = new GenOuter<>();
            holder.numbers.in = holder.numbers.new In();
            holder.numbers.in.inner = 5;

            String expected = "{\"numbers\":{\"in\":{\"inner\":5}},\"strings\":{\"in\":{\"inner\":\"text\"}}}";
            assertEquals(expected, jsonb.toJson(holder));
            assertEquals(2, pathKeys(jsonb, GenOuter.In.class), "one body per outer argument: " + beanBodies(jsonb).keySet());

            // and again, now that the bodies exist
            assertEquals(expected, jsonb.toJson(holder));
            assertEquals(2, pathKeys(jsonb, GenOuter.In.class), "second call must not add bodies");
        }
    }

    /** Routes with the same type path share one body, even if they go through different properties. */
    @Test
    public void innerClassOfGenericOuter_samePathSharesBody() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            TwinHolder holder = new TwinHolder();
            holder.first = new GenOuter<>();
            holder.first.in = holder.first.new In();
            holder.first.in.inner = "one";
            holder.second = new GenOuter<>();
            holder.second.in = holder.second.new In();
            holder.second.in.inner = "two";

            assertEquals("{\"first\":{\"in\":{\"inner\":\"one\"}},\"second\":{\"in\":{\"inner\":\"two\"}}}",
                         jsonb.toJson(holder));
            assertEquals(1, pathKeys(jsonb, GenOuter.In.class), "one body for the shared path: " + beanBodies(jsonb).keySet());
        }
    }

    /**
     * A wildcard argument is not resolved, so the bean body depends on the path that reached it.
     * Two fields with the same raw class and different wildcards must keep their own member types.
     */
    @Test
    public void wildcardArgument_separateBodyPerRoute() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            WildHolder holder = new WildHolder();
            WildPair<Integer, String> numeric = new WildPair<>();
            numeric.first = 1;
            numeric.second = "n";
            holder.numeric = numeric;
            WildPair<String, String> textual = new WildPair<>();
            textual.first = "t";
            textual.second = "m";
            holder.textual = textual;

            String expected = "{\"numeric\":{\"first\":1,\"second\":\"n\"},\"textual\":{\"first\":\"t\",\"second\":\"m\"}}";
            assertEquals(expected, jsonb.toJson(holder));
            assertEquals(expected, jsonb.toJson(holder));
            assertEquals(2, pathKeys(jsonb, WildPair.class), "one body per wildcard route: " + beanBodies(jsonb).keySet());
        }
    }

    // -----------------------------------------------------------------------
    // Property level nillability is unaffected by the shared body
    // -----------------------------------------------------------------------

    @Test
    public void sharedBody_keepsPerPropertyNillability() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            assertEquals("{\"nullable\":null}", jsonb.toJson(new Siblings()));
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private static String toJsonIgnoringCycle(Jsonb jsonb, C1 root) {
        // The model is cyclic by instance only at the last link, which is left null for serialization.
        C5 last = root.c2.c3.c4.c5;
        C1 back = last.c1;
        last.c1 = null;
        try {
            return jsonb.toJson(root);
        } finally {
            last.c1 = back;
        }
    }

    /** Counts the bodies keyed by a type whose raw class is the given bean class. */
    private static long typeKeys(Jsonb jsonb, Class<?> bean) throws Exception {
        return beanBodies(jsonb).keySet().stream()
                .filter(Type.class::isInstance)
                .map(key -> (Type) key)
                .filter(type -> ReflectionUtils.getRawType(type) == bean)
                .count();
    }

    /** Counts the bodies keyed by a type path that ends in the given bean class. */
    private static long pathKeys(Jsonb jsonb, Class<?> bean) throws Exception {
        return beanBodies(jsonb).keySet().stream()
                .filter(List.class::isInstance)
                .map(key -> (List<?>) key)
                .filter(path -> !path.isEmpty() && ReflectionUtils.getRawType((Type) path.get(path.size() - 1)) == bean)
                .count();
    }

    @SuppressWarnings("unchecked")
    private static Map<Object, ?> beanBodies(Jsonb jsonb) throws Exception {
        Field contextField = JsonBinding.class.getDeclaredField("jsonbContext");
        contextField.setAccessible(true);
        JsonbContext context = (JsonbContext) contextField.get(jsonb);
        Field bodiesField = SerializationModelCreator.class.getDeclaredField("beanBodies");
        bodiesField.setAccessible(true);
        return (Map<Object, ?>) bodiesField.get(context.getSerializationModelCreator());
    }

    /** Creates an instance of the bean with every public field populated, strings with {@code "end"}. */
    private static Object populate(Class<?> type) throws Exception {
        Object instance = type.getDeclaredConstructor().newInstance();
        for (Field field : type.getFields()) {
            field.set(instance, field.getType() == String.class ? "end" : populate(field.getType()));
        }
        return instance;
    }

    // --- stacked diamonds: Sn -> (Ln, Rn) -> S(n+1), ending in SEnd ---

    private static final int STACKED_LEVELS = 6;

    public static class S0 { public L0 l; public R0 r; }
    public static class L0 { public S1 next; }
    public static class R0 { public S1 next; }

    public static class S1 { public L1 l; public R1 r; }
    public static class L1 { public S2 next; }
    public static class R1 { public S2 next; }

    public static class S2 { public L2 l; public R2 r; }
    public static class L2 { public S3 next; }
    public static class R2 { public S3 next; }

    public static class S3 { public L3 l; public R3 r; }
    public static class L3 { public S4 next; }
    public static class R3 { public S4 next; }

    public static class S4 { public L4 l; public R4 r; }
    public static class L4 { public S5 next; }
    public static class R4 { public S5 next; }

    public static class S5 { public L5 l; public R5 r; }
    public static class L5 { public SEnd next; }
    public static class R5 { public SEnd next; }

    public static class SEnd { public String x; }

    // --- diamond ---

    public static class DiamondA {
        public DiamondB b;
        public DiamondC c;
    }

    public static class DiamondB {
        public DiamondD d;
    }

    public static class DiamondC {
        public DiamondD d;
    }

    public static class DiamondD {
        public String x;
    }

    // --- fully connected: each class has a field of every other class ---

    public static class C1 {
        public C2 c2;
        public C3 c3;
        public C4 c4;
        public C5 c5;
    }

    public static class C2 {
        public C1 c1;
        public C3 c3;
        public C4 c4;
        public C5 c5;
    }

    public static class C3 {
        public C1 c1;
        public C2 c2;
        public C4 c4;
        public C5 c5;
    }

    public static class C4 {
        public C1 c1;
        public C2 c2;
        public C3 c3;
        public C5 c5;
    }

    public static class C5 {
        public C1 c1;
        public C2 c2;
        public C3 c3;
        public C4 c4;
    }

    // --- mutual recursion ---

    public static class Department {
        public String name;
        public List<Employee> staff;
    }

    public static class Employee {
        public String name;
        public Department dept;
    }

    // --- not self contained: inner class of a generic outer, wildcard arguments ---

    public static class GenOuter<T> {
        public In in;

        public class In {
            public T inner;
        }
    }

    public static class InnerHolder {
        public GenOuter<String> strings;
        public GenOuter<Integer> numbers;
    }

    public static class TwinHolder {
        public GenOuter<String> first;
        public GenOuter<String> second;
    }

    public static class WildPair<A, B> {
        public A first;
        public B second;
    }

    public static class WildHolder {
        public WildPair<? extends Number, String> numeric;
        public WildPair<? extends CharSequence, String> textual;
    }


    // --- generics ---

    public static class Box<T> {
        public T value;
    }

    public static class Outer<T> {
        public Box<T> box;
    }

    public static class Holder {
        public Outer<String> strings;
        public Outer<Integer> numbers;
    }

    // --- nillability ---

    public static class Siblings {
        @JsonbProperty(nillable = true)
        public DiamondD nullable;
        public DiamondD plain;
    }
}
