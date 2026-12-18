/*
 * Copyright (c) 2017, 2024 Oracle and/or its affiliates. All rights reserved.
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

/**
 * Eclipse Yasson — a standalone implementation of Jakarta JSON Binding (JSON-B).
 *
 * <p>Eclipse Yasson provides a lightweight framework for serializing Java objects to JSON documents
 * and deserializing JSON documents into Java objects according to the Jakarta JSON Binding specification.</p>
 *
 * <h2>Basic Usage</h2>
 *
 * <p>To use Yasson, obtain a {@link jakarta.json.bind.Jsonb} instance using {@link jakarta.json.bind.JsonbBuilder}.
 * In most environments, Yasson is automatically discovered as the {@link jakarta.json.bind.spi.JsonbProvider}
 * via {@link java.util.ServiceLoader}.</p>
 *
 * {@snippet lang = "java" :
 * // A simple Java bean to serialize and deserialize
 * public class User {
 *     private String name;
 *     private int age;
 *
 *     public User() {}
 *
 *     public User(String name, int age) {
 *         this.name = name;
 *         this.age = age;
 *     }
 *
 *     public String getName() { return name; }
 *     public void setName(String name) { this.name = name; }
 *     public int getAge() { return age; }
 *     public void setAge(int age) { this.age = age; }
 * }
 *
 * // Serialization and deserialization
 * try (Jsonb jsonb = JsonbBuilder.create()) {
 *     User user = new User("Alice", 30);
 *
 *     // Serialize Java object to JSON
 *     String json = jsonb.toJson(user);
 *     // {"age":30,"name":"Alice"}
 *
 *     // Deserialize JSON to Java object
 *     User result = jsonb.fromJson(json, User.class);
 * }
 * }
 *
 * <h2>Configuration</h2>
 *
 * <p>Behavior can be customized using the standard {@link jakarta.json.bind.JsonbConfig} or Yasson's
 * extended {@link org.eclipse.yasson.YassonConfig}:</p>
 *
 * {@snippet lang = "java" :
 * JsonbConfig config = new YassonConfig()
 *         .withFailOnUnknownProperties(true)  // From YassonConfig
 *         .withFormatting(true);              // From JsonbConfig; methods return JsonbConfig, so call them last
 *
 * try (Jsonb jsonb = JsonbBuilder.create(config)) {
 *     String formattedJson = jsonb.toJson(user);
 * }
 * }
 *
 * <h2>Yasson Extensions</h2>
 *
 * <p>Yasson provides additional capabilities beyond the standard Jakarta JSON Binding specification:</p>
 * <ul>
 *     <li>{@link org.eclipse.yasson.YassonJsonb} — provides direct integration with {@link jakarta.json.stream.JsonGenerator},
 *         {@link jakarta.json.stream.JsonParser}, and {@link jakarta.json.JsonStructure}.</li>
 *     <li>{@link org.eclipse.yasson.YassonConfig} — offers extended configuration properties such as failing on unknown properties,
 *         interface-to-implementation mapping, zero-time parse defaulting, and big number limits.</li>
 *     <li>{@link org.eclipse.yasson.FieldAccessStrategy} — accesses fields directly without requiring getters and setters.</li>
 *     <li>{@link org.eclipse.yasson.spi.JsonbComponentInstanceCreator} — SPI for integrating with Dependency Injection
 *         frameworks (like CDI or Spring) to instantiate adapters and serializers.</li>
 * </ul>
 *
 * <h2>Logging</h2>
 *
 * <p>Yasson uses {@link java.util.logging} (JUL) and has no dependency on any other logging framework.
 * Loggers are named after the class that creates them, so every Yasson logger is a descendant of the
 * {@code org.eclipse.yasson} logger. Configuring that logger controls all Yasson log output.</p>
 *
 * @see jakarta.json.bind.Jsonb
 * @see jakarta.json.bind.JsonbBuilder
 * @see jakarta.json.bind.JsonbConfig
 * @see org.eclipse.yasson.YassonConfig
 * @see org.eclipse.yasson.YassonJsonb
 * @see org.eclipse.yasson.JsonBindingProvider
 */
module org.eclipse.yasson {
    requires jakarta.json;
    requires jakarta.json.bind;

    requires java.logging;

    requires static java.xml;
    requires static java.naming;
    requires static java.sql;
    requires static java.desktop;
    requires static jakarta.cdi;

    exports org.eclipse.yasson;
    exports org.eclipse.yasson.spi;

    provides jakarta.json.bind.spi.JsonbProvider 
        with org.eclipse.yasson.JsonBindingProvider;
    
    uses org.eclipse.yasson.spi.JsonbComponentInstanceCreator;
}
