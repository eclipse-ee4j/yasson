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

package org.eclipse.yasson.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbException;

import org.eclipse.yasson.FieldAccessStrategy;
import org.eclipse.yasson.YassonConfig;
import org.junit.jupiter.api.Test;

/**
 * Verifies the guidance given when Yasson cannot reflectively access classes of a named module which exports a
 * package but does not open it to Yasson. The module is the fixture in {@code src/test/jpms}, which the
 * surefire configuration in the pom adds to the module graph.
 */
public class JpmsAccessTest {

    private static final String MODULE_NAME = "yasson.test.closed";
    private static final String PACKAGE = "closed.model";
    private static final String OPENS_GUIDANCE = "opens " + PACKAGE + " to org.eclipse.yasson";
    private static final String ADD_OPENS_GUIDANCE = "--add-opens " + MODULE_NAME + "/" + PACKAGE + "=org.eclipse.yasson";
    private static final String ADD_EXPORTS_GUIDANCE = "--add-exports " + MODULE_NAME + "/" + PACKAGE + "=org.eclipse.yasson";

    @Test
    public void publicClassWithPublicMembersIsAccessible() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            assertEquals("{\"name\":\"x\"}", jsonb.toJson(newInstance("PublicPojo")));
            assertEquals("y", ((String) getField(jsonb.fromJson("{\"name\":\"y\"}", loadClass("PublicPojo")), "name")));
        }
    }

    @Test
    public void privateField() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(new YassonConfig().withPropertyVisibilityStrategy(new FieldAccessStrategy()))) {
            JsonbException e = assertThrows(JsonbException.class, () -> jsonb.toJson(newInstance("PrivateFieldPojo")));
            assertMessageContains(e, "member name", PACKAGE + ".PrivateFieldPojo", "(module " + MODULE_NAME,
                                  OPENS_GUIDANCE, ADD_OPENS_GUIDANCE, "ALL-UNNAMED", "@JsonbTransient");
        }
    }

    @Test
    public void protectedConstructor() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            JsonbException e = assertThrows(JsonbException.class,
                                            () -> jsonb.fromJson("{\"name\":\"x\"}", loadClass("ProtectedCtorPojo")));
            assertMessageContains(e, "protected default constructor", PACKAGE + ".ProtectedCtorPojo",
                                  OPENS_GUIDANCE, ADD_OPENS_GUIDANCE);
        }
    }

    @Test
    public void packagePrivateConstructor() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            JsonbException e = assertThrows(JsonbException.class,
                                            () -> jsonb.fromJson("{\"name\":\"x\"}", loadClass("PackageCtorPojo")));
            assertMessageContains(e, "constructor", PACKAGE + ".PackageCtorPojo", "(module " + MODULE_NAME,
                                  OPENS_GUIDANCE, ADD_EXPORTS_GUIDANCE);
            assertTrue(e.getCause() instanceof IllegalAccessException, String.valueOf(e.getCause()));
        }
    }

    @Test
    public void packagePrivateCreator() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            JsonbException e = assertThrows(JsonbException.class,
                                            () -> jsonb.fromJson("{\"name\":\"x\"}", loadClass("PackageCreatorPojo")));
            assertMessageContains(e, "creator constructor", PACKAGE + ".PackageCreatorPojo",
                                  OPENS_GUIDANCE, ADD_EXPORTS_GUIDANCE);
            assertTrue(e.getCause() instanceof IllegalAccessException, String.valueOf(e.getCause()));
        }
    }

    @Test
    public void packagePrivateClassPublicField() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            JsonbException e = assertThrows(JsonbException.class, () -> jsonb.toJson(factory("packagePrivate")));
            assertMessageContains(e, "member name", PACKAGE + ".PackagePrivatePojo", "(module " + MODULE_NAME,
                                  OPENS_GUIDANCE, ADD_OPENS_GUIDANCE);
        }
    }

    @Test
    public void packagePrivateClassPublicGetter() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            JsonbException e = assertThrows(JsonbException.class, () -> jsonb.toJson(factory("packagePrivateGetter")));
            assertMessageContains(e, "getter 'getName'", PACKAGE + ".PackagePrivateGetterPojo", "(module " + MODULE_NAME,
                                  OPENS_GUIDANCE, ADD_EXPORTS_GUIDANCE);
            assertTrue(e.getCause() instanceof IllegalAccessException, String.valueOf(e.getCause()));
        }
    }

    @Test
    public void anonymousClass() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create()) {
            JsonbException e = assertThrows(JsonbException.class, () -> jsonb.toJson(factory("anonymous")));
            assertMessageContains(e, "member extra", PACKAGE + ".Factory$1", "(module " + MODULE_NAME,
                                  OPENS_GUIDANCE, ADD_OPENS_GUIDANCE);
        }
    }

    private static Class<?> loadClass(String simpleName) throws ClassNotFoundException {
        return Class.forName(PACKAGE + "." + simpleName);
    }

    private static Object newInstance(String simpleName) throws Exception {
        return loadClass(simpleName).getDeclaredConstructor().newInstance();
    }

    private static Object factory(String method) throws Exception {
        return loadClass("Factory").getMethod(method).invoke(null);
    }

    private static Object getField(Object instance, String name) throws Exception {
        return instance.getClass().getField(name).get(instance);
    }

    private static void assertMessageContains(JsonbException e, String... expected) {
        String message = e.getMessage();
        for (String fragment : expected) {
            assertTrue(message.contains(fragment),
                       "Expected message to contain [" + fragment + "] but was: " + message);
        }
    }
}
