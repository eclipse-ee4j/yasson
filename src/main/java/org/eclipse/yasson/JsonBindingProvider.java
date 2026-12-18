/*
 * Copyright (c) 2015, 2020 Oracle and/or its affiliates. All rights reserved.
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

import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.spi.JsonbProvider;

import org.eclipse.yasson.internal.JsonBindingBuilder;

/**
 * Eclipse Yasson implementation of the Jakarta JSON Binding (JSON-B) {@link JsonbProvider} SPI.
 *
 * <p>This provider is responsible for creating {@link JsonbBuilder} instances backed by
 * Yasson's runtime implementation.</p>
 *
 * <p><b>Service Discovery:</b></p>
 * <p>In most environments, this class is not instantiated directly by application code. Instead,
 * it is discovered automatically at runtime via the {@link java.util.ServiceLoader} mechanism using
 * the {@code META-INF/services/jakarta.json.bind.spi.JsonbProvider} service configuration file on the
 * classpath, or through the Java Platform Module System (JPMS) provider declaration in {@code module-info.java}.</p>
 *
 * <p>When multiple providers exist in the same runtime environment, Yasson can be explicitly
 * selected by specifying its provider class name:</p>
 * {@snippet lang = "java" :
 * JsonbProvider provider = JsonbProvider.provider("org.eclipse.yasson.JsonBindingProvider");
 * Jsonb jsonb = provider.create().build();
 * }
 *
 * <p><b>Standard Usage:</b></p>
 * <p>Applications typically use the standard Jakarta JSON Binding API entry points to create
 * {@link jakarta.json.bind.Jsonb} instances:</p>
 * {@snippet lang = "java" :
 * // Create a default Jsonb instance using Yasson (when discovered as the provider)
 * try (Jsonb jsonb = JsonbBuilder.create()) {
 *     String json = jsonb.toJson(myObject);
 *     MyObject obj = jsonb.fromJson(json, MyObject.class);
 * }
 *
 * // Create a Jsonb instance with custom Yasson configuration
 * JsonbConfig config = new YassonConfig()
 *         .withFailOnUnknownProperties(true);
 * try (Jsonb jsonb = JsonbBuilder.create(config)) {
 *     // ...
 * }
 * }
 *
 * @see JsonbProvider
 * @see JsonbBuilder
 * @see jakarta.json.bind.Jsonb
 * @see YassonConfig
 * @see YassonJsonb
 */
public class JsonBindingProvider extends JsonbProvider {

    /**
     * Creates a new {@code JsonBindingProvider}.
     */
    public JsonBindingProvider() {
    }

    /**
     * Creates a new {@link JsonbBuilder} instance configured with Yasson's JSON Binding implementation.
     *
     * @return a new {@link JsonbBuilder} instance
     */
    @Override
    public JsonbBuilder create() {
        return new JsonBindingBuilder();
    }
}
