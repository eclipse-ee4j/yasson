/*
 * Copyright (c) 2019, 2020 Oracle and/or its affiliates. All rights reserved.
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

package org.eclipse.yasson;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.json.bind.JsonbException;

import org.eclipse.yasson.internal.JsonbConfigProperties;

import org.junit.jupiter.api.Test;

/**
 * Tests that the names of configuration fields in {@link YassonConfig} do not change.
 */
public class YassonConfigTest {

    @SuppressWarnings("deprecation")
    @Test
    public void testFailOnUnknownPropertiesUnchanged() {
        assertEquals("jsonb.fail-on-unknown-properties", YassonConfig.FAIL_ON_UNKNOWN_PROPERTIES);
        assertEquals("jsonb.fail-on-unknown-properties", YassonProperties.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    @SuppressWarnings("deprecation")
    @Test
    public void testUserTypeMappingUnchanged() {
        assertEquals("jsonb.user-type-mapping", YassonConfig.USER_TYPE_MAPPING);
        assertEquals("jsonb.user-type-mapping", YassonProperties.USER_TYPE_MAPPING);
    }

    @SuppressWarnings("deprecation")
    @Test
    public void testZeroTimeDefaultingUnchanged() {
        assertEquals("jsonb.zero-time-defaulting", YassonConfig.ZERO_TIME_PARSE_DEFAULTING);
        assertEquals("jsonb.zero-time-defaulting", YassonProperties.ZERO_TIME_PARSE_DEFAULTING);
    }

    @SuppressWarnings("deprecation")
    @Test
    public void testNullRootSerializerUnchanged() {
        assertEquals("yasson.null-root-serializer", YassonConfig.NULL_ROOT_SERIALIZER);
        assertEquals("yasson.null-root-serializer", YassonProperties.NULL_ROOT_SERIALIZER);
    }
    
    @Test
    public void testEagerInitClassesUnchanged() {
        assertEquals("yasson.eager-parse-classes", YassonConfig.EAGER_PARSE_CLASSES);
    }

    @Test
    public void testMaxBigNumberLength() {
        String name = YassonConfig.MAX_BIG_NUMBER_LENGTH;
        assertEquals("yasson.max-big-number-length", name);

        // default
        assertEquals(1100, new JsonbConfigProperties(new YassonConfig()).getMaxBigNumberLength());

        // YassonConfig, including the minimum allowed value
        assertEquals(55, new JsonbConfigProperties(new YassonConfig().withMaxBigNumberLength(55)).getMaxBigNumberLength());
        assertEquals(1, new JsonbConfigProperties(new YassonConfig().withMaxBigNumberLength(1)).getMaxBigNumberLength());

        // below minimum via YassonConfig
        JsonbException e = assertThrows(JsonbException.class,
                                        () -> new JsonbConfigProperties(new YassonConfig().withMaxBigNumberLength(0)));
        assertTrue(e.getMessage().contains(name), e.getMessage());

        try {
            // system property, takes precedence over YassonConfig
            System.setProperty(name, "42");
            assertEquals(42, new JsonbConfigProperties(new YassonConfig()).getMaxBigNumberLength());
            assertEquals(42, new JsonbConfigProperties(new YassonConfig().withMaxBigNumberLength(55)).getMaxBigNumberLength());

            // below minimum via system property
            System.setProperty(name, "0");
            e = assertThrows(JsonbException.class, () -> new JsonbConfigProperties(new YassonConfig()));
            assertTrue(e.getMessage().contains(name), e.getMessage());
        } finally {
            System.clearProperty(name);
        }
    }

    @Test
    public void testMaxBigNumberScale() {
        String name = YassonConfig.MAX_BIG_NUMBER_SCALE;
        assertEquals("yasson.max-big-number-scale", name);

        // default
        assertEquals(100000, new JsonbConfigProperties(new YassonConfig()).getMaxBigNumberScale());

        // YassonConfig, including the minimum allowed value
        assertEquals(55, new JsonbConfigProperties(new YassonConfig().withMaxBigNumberScale(55)).getMaxBigNumberScale());
        assertEquals(0, new JsonbConfigProperties(new YassonConfig().withMaxBigNumberScale(0)).getMaxBigNumberScale());

        // below minimum via YassonConfig
        JsonbException e = assertThrows(JsonbException.class,
                                        () -> new JsonbConfigProperties(new YassonConfig().withMaxBigNumberScale(-1)));
        assertTrue(e.getMessage().contains(name), e.getMessage());

        try {
            // system property, takes precedence over YassonConfig
            System.setProperty(name, "42");
            assertEquals(42, new JsonbConfigProperties(new YassonConfig()).getMaxBigNumberScale());
            assertEquals(42, new JsonbConfigProperties(new YassonConfig().withMaxBigNumberScale(55)).getMaxBigNumberScale());

            // below minimum via system property
            System.setProperty(name, "-1");
            e = assertThrows(JsonbException.class, () -> new JsonbConfigProperties(new YassonConfig()));
            assertTrue(e.getMessage().contains(name), e.getMessage());
        } finally {
            System.clearProperty(name);
        }
    }

}
