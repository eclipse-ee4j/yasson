/*
 * Copyright (c) 2019, 2022 IBM and/or its affiliates. All rights reserved.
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

import java.util.Map;

import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.serializer.JsonbSerializer;

/**
 * Configuration builder providing custom properties for configuring Yasson beyond the standard
 * {@link jakarta.json.bind.JsonbConfig} options defined by the Jakarta JSON Binding specification.
 *
 * <p>Since {@code YassonConfig} extends {@link JsonbConfig}, standard JSON Binding configuration methods
 * can be combined with Yasson-specific methods using a fluent builder pattern.</p>
 *
 * <p>Example usage:</p>
 * {@snippet lang = "java" :
 * JsonbConfig config = new YassonConfig()
 *         .withFailOnUnknownProperties(true) // YassonConfig
 *         .withZeroTimeParseDefaulting(true) // YassonConfig
 *         .withFormatting(true);             // JsonbConfig; methods return JsonbConfig, so call them last
 *
 * try (Jsonb jsonb = JsonbBuilder.create(config)) {
 *     String json = jsonb.toJson(myObject);
 *     MyObject obj = jsonb.fromJson(json, MyObject.class);
 * }
 * }
 *
 * @see jakarta.json.bind.JsonbConfig
 * @see JsonBindingProvider
 * @see YassonJsonb
 */
public class YassonConfig extends JsonbConfig {

    /**
     * Configuration property to specify whether deserialization should fail when encountering
     * JSON properties that do not map to fields or setters in the target class.
     *
     * @see #withFailOnUnknownProperties(boolean)
     */
    public static final String FAIL_ON_UNKNOWN_PROPERTIES = "jsonb.fail-on-unknown-properties";

    /**
     * Configuration property for specifying interface-to-implementation class mappings during deserialization.
     *
     * @see #withUserTypeMapping(java.util.Map)
     */
    public static final String USER_TYPE_MAPPING = "jsonb.user-type-mapping";
    
    /**
     * Configuration property to default the time portion to zero when parsing date strings without time components.
     *
     * @see #withZeroTimeParseDefaulting(boolean)
     */
    public static final String ZERO_TIME_PARSE_DEFAULTING = "jsonb.zero-time-defaulting";

    /**
     * Configuration property to specify a custom serializer for {@code null} or empty {@code Optional} root objects.
     *
     * @see #withNullRootSerializer(jakarta.json.bind.serializer.JsonbSerializer)
     */
    public static final String NULL_ROOT_SERIALIZER = "yasson.null-root-serializer";

    /**
     * Configuration property to specify classes whose metamodels should be eagerly parsed and cached upon initialization.
     *
     * @see #withEagerParsing(Class...)
     */
    public static final String EAGER_PARSE_CLASSES = "yasson.eager-parse-classes";

    /**
     * Configuration property to force maps containing {@code null} keys to be serialized as JSON arrays of entry objects.
     *
     * @see #withForceMapArraySerializerForNullKeys(boolean)
     */
    public static final String FORCE_MAP_ARRAY_SERIALIZER_FOR_NULL_KEYS = "yasson.force-map-array-serializer-for-null-keys";

    /**
     * Configuration property to treat dates formatted with {@link jakarta.json.bind.annotation.JsonbDateFormat#TIME_IN_MILLIS}
     * as JSON string values instead of numeric values.
     *
     * @see #withTimeInMillisAsAString(boolean)
     */
    public static final String DATE_TIME_IN_MILLIS_AS_A_STRING = "yasson.time-in-millis-as-a-string";

    /**
     * Configuration property and system property name to limit the maximum character length of a JSON number.
     *
     * @see #withMaxBigNumberLength(int)
     */
    public static final String MAX_BIG_NUMBER_LENGTH = "yasson.max-big-number-length";

    /**
     * Configuration property and system property name to limit the maximum absolute scale of a {@link java.math.BigDecimal}.
     *
     * @see #withMaxBigNumberScale(int)
     */
    public static final String MAX_BIG_NUMBER_SCALE = "yasson.max-big-number-scale";

    /**
     * Creates a new {@code YassonConfig} with default settings.
     */
    public YassonConfig() {
    }

    /**
     * Specifies behaviour on deserialization when the JSON document contains properties
     * which do not exist in the target Java class.
     *
     * <p>When set to {@code true}, a {@link jakarta.json.bind.JsonbException} is thrown if an unknown
     * property is encountered during deserialization. When set to {@code false} (default), unknown
     * properties are ignored.</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * public class Person {
     *     public String name;
     * }
     *
     * JsonbConfig config = new YassonConfig()
     *         .withFailOnUnknownProperties(true);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     // Throws JsonbException because "extraProperty" does not exist in Person
     *     Person p = jsonb.fromJson("{\"name\":\"Alice\",\"extraProperty\":\"value\"}", Person.class);
     * }
     * }
     *
     * @param failOnUnknownProperties whether or not to fail if unknown properties are encountered during deserialization
     * @return this {@code YassonConfig} instance
     */
    public YassonConfig withFailOnUnknownProperties(boolean failOnUnknownProperties) {
        setProperty(FAIL_ON_UNKNOWN_PROPERTIES, failOnUnknownProperties);
        return this;
    }
    
    /**
     * Registers a global mapping of interface types to concrete implementation classes to instantiate
     * during deserialization.
     *
     * <p>When deserializing a property whose declared type is an interface, Yasson will consult this mapping
     * to instantiate the corresponding concrete class.</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * public interface Animal {
     *     String getName();
     * }
     *
     * public class Dog implements Animal {
     *     private String name;
     *     public String getName() { return name; }
     *     public void setName(String name) { this.name = name; }
     * }
     *
     * public class PetOwner {
     *     public Animal pet;
     * }
     *
     * Map<Class<?>, Class<?>> mappings = Map.of(Animal.class, Dog.class);
     * JsonbConfig config = new YassonConfig()
     *         .withUserTypeMapping(mappings);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     PetOwner owner = jsonb.fromJson("{\"pet\":{\"name\":\"Buddy\"}}", PetOwner.class);
     *     // owner.pet is an instance of Dog
     * }
     * }
     *
     * @param mapping a map of interface classes to their concrete implementation classes
     * @return this {@code YassonConfig} instance
     * @see ImplementationClass
     */
    public YassonConfig withUserTypeMapping(Map<Class<?>, Class<?>> mapping) {
        setProperty(USER_TYPE_MAPPING, mapping);
        return this;
    }
    
    /**
     * Configures date parsing to default missing time components (hour, minute, second) to zero.
     *
     * <p>When enabled, date-only patterns like {@code yyyy.MM.dd} or {@code yyyy-MM-dd} can be parsed into
     * types that require a time component, such as {@link java.time.Instant}, {@link java.time.ZonedDateTime},
     * {@link java.util.Date}, or {@link java.util.Calendar}. If the pattern does not specify a time zone,
     * the UTC time zone is used (e.g. {@code 2026.01.01} becomes {@code 2026-01-01T00:00:00Z}).</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * public class Event {
     *     @JsonbDateFormat("yyyy-MM-dd")
     *     public Instant date;
     * }
     *
     * JsonbConfig config = new YassonConfig()
     *         .withZeroTimeParseDefaulting(true);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     Event event = jsonb.fromJson("{\"date\":\"2026-06-15\"}", Event.class);
     *     // event.date is Instant corresponding to 2026-06-15T00:00:00Z
     * }
     * }
     *
     * @param defaultZeroHour whether or not to default missing time components to zero when parsing dates
     * @return this {@code YassonConfig} instance
     */
    public YassonConfig withZeroTimeParseDefaulting(boolean defaultZeroHour) {
        setProperty(ZERO_TIME_PARSE_DEFAULTING, defaultZeroHour);
        return this;
    }
    
    /**
     * Specifies a custom serializer to use when the root object provided to
     * {@link jakarta.json.bind.Jsonb#toJson(Object)} is {@code null} or an empty {@link java.util.Optional}.
     *
     * <p>By default, serializing a {@code null} root object produces the JSON literal {@code null}.
     * This method allows customizing the output written to the generator when a {@code null} root
     * or empty {@link java.util.Optional} is passed directly to {@link jakarta.json.bind.Jsonb#toJson(Object)}.</p>
     *
     * <p>Example usage with an Object and {@link java.util.Optional}:</p>
     * {@snippet lang = "java" :
     * public class Person {
     *     public String name;
     * }
     *
     * // Custom serializer writing a fallback object when root is null or Optional.empty()
     * JsonbSerializer<Person> nullPersonSerializer = (person, generator, ctx) -> {
     *     generator.writeStartObject();
     *     generator.write("name", "UNKNOWN");
     *     generator.writeEnd();
     * };
     *
     * JsonbConfig config = new YassonConfig()
     *         .withNullRootSerializer(nullPersonSerializer);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     // 1. Serializing a null Object reference:
     *     Person nullPerson = null;
     *     String jsonFromNull = jsonb.toJson(nullPerson);
     *     // Output: {"name":"UNKNOWN"}
     *
     *     // 2. Serializing an empty Optional:
     *     Optional<Person> emptyPerson = Optional.empty();
     *     String jsonFromEmpty = jsonb.toJson(emptyPerson);
     *     // Output: {"name":"UNKNOWN"}
     * }
     * }
     *
     * @param nullSerializer the {@link JsonbSerializer} instance to use for serializing {@code null} root values
     * @return this {@code YassonConfig} instance
     */
    public YassonConfig withNullRootSerializer(JsonbSerializer<?> nullSerializer) {
        setProperty(NULL_ROOT_SERIALIZER, nullSerializer);
        return this;
    }
    
    /**
     * Specifies a list of classes to eagerly parse and initialize upon creation of the
     * {@link jakarta.json.bind.Jsonb} instance.
     *
     * <p>By default, Yasson builds internal class models and metadata lazily upon the first serialization
     * or deserialization of each class. Eager parsing warms up the metadata model during initialization
     * to eliminate first-request latency.</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * JsonbConfig config = new YassonConfig()
     *         .withEagerParsing(Order.class, Customer.class, Product.class);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     // Metamodels for Order, Customer, and Product are already initialized and cached
     * }
     * }
     *
     * @param classes classes whose metamodels should be eagerly parsed when the {@link jakarta.json.bind.Jsonb} instance is built
     * @return this {@code YassonConfig} instance
     */
    public YassonConfig withEagerParsing(Class<?>... classes) {
        setProperty(EAGER_PARSE_CLASSES, classes);
        return this;
    }

    /**
     * Configures Yasson to serialize maps containing {@code null} keys as a JSON array of entry objects
     * rather than failing or omitting the entry.
     *
     * <p>Standard JSON object keys must be non-null strings. Setting this property to {@code true} enables
     * serializing maps with {@code null} keys into the format {@code [{"key": null, "value": ...}, ...]}.</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * JsonbConfig config = new YassonConfig()
     *         .withForceMapArraySerializerForNullKeys(true);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     Map<String, String> map = new HashMap<>();
     *     map.put(null, "defaultValue");
     *     map.put("key1", "value1");
     *
     *     String json = jsonb.toJson(map);
     *     // Output: [{"key":null,"value":"defaultValue"},{"key":"key1","value":"value1"}]
     * }
     * }
     *
     * @param value {@code true} to serialize maps containing {@code null} keys as an array of entries;
     *              {@code false} for default map serialization behavior
     * @return this {@code YassonConfig} instance
     */
    public YassonConfig withForceMapArraySerializerForNullKeys(boolean value) {
        setProperty(FORCE_MAP_ARRAY_SERIALIZER_FOR_NULL_KEYS, value);
        return this;
    }

    /**
     * Configures whether dates formatted with {@link jakarta.json.bind.annotation.JsonbDateFormat#TIME_IN_MILLIS}
     * should be serialized and deserialized as JSON strings rather than JSON numbers.
     *
     * <p>By default, {@link jakarta.json.bind.annotation.JsonbDateFormat#TIME_IN_MILLIS} treats timestamps
     * as numbers (e.g. {@code 1425423600000}). Setting this property to {@code true} forces Yasson to handle
     * them as quoted strings (e.g. {@code "1425423600000"}).</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * public class TimestampRecord {
     *     @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS)
     *     public Instant timestamp;
     * }
     *
     * JsonbConfig config = new YassonConfig()
     *         .withTimeInMillisAsAString(true);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     TimestampRecord record = new TimestampRecord();
     *     record.timestamp = Instant.ofEpochMilli(1425423600000L);
     *
     *     String json = jsonb.toJson(record); // {"timestamp":"1425423600000"}
     *     TimestampRecord parsed = jsonb.fromJson(json, TimestampRecord.class);
     * }
     * }
     *
     * @param value {@code true} to treat dates formatted by {@link jakarta.json.bind.annotation.JsonbDateFormat#TIME_IN_MILLIS}
     *              as a JSON string; {@code false} to treat them as a JSON number (default: {@code false})
     * @return this {@code YassonConfig} instance
     * @since 3.0.0
     */
    public YassonConfig withTimeInMillisAsAString(boolean value) {
        setProperty(DATE_TIME_IN_MILLIS_AS_A_STRING, value);
        return this;
    }

    /**
     * Limits the maximum number of characters of a JSON number (bare or quoted) that may be deserialized into a
     * {@link java.math.BigDecimal} or {@link java.math.BigInteger}.
     *
     * <p>This includes values deserialized into {@link Number} or {@link Object} targets,
     * which are represented as {@link java.math.BigDecimal}.</p>
     *
     * <p>A number exceeding the limit causes a {@link jakarta.json.bind.JsonbException} to be thrown.</p>
     *
     * <p>This limit can also be configured using the system property {@value #MAX_BIG_NUMBER_LENGTH},
     * which takes precedence over configuration on {@code YassonConfig}.</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * JsonbConfig config = new YassonConfig()
     *         .withMaxBigNumberLength(500);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     // Throws JsonbException if a JSON number literal exceeds 500 characters
     *     BigDecimal value = jsonb.fromJson("12345...", BigDecimal.class);
     * }
     * }
     *
     * @param maxLength maximum number of characters allowed for a JSON number (default is {@code 1100})
     * @return this {@code YassonConfig} instance
     * @since 3.1.0
     */
    public YassonConfig withMaxBigNumberLength(int maxLength) {
        setProperty(MAX_BIG_NUMBER_LENGTH, maxLength);
        return this;
    }

    /**
     * Limits the maximum absolute value of the scale of a {@link java.math.BigDecimal} created while deserializing
     * a JSON number.
     *
     * <p>A large scale is typically the result of a large exponent such as {@code 1E+999999999}, which
     * is cheap to parse but expensive to later convert, for example with {@link java.math.BigDecimal#toBigInteger()}
     * or {@link java.math.BigDecimal#toPlainString()}.</p>
     *
     * <p>Applies to {@link java.math.BigDecimal}, {@link Number} and {@link Object} targets.
     * It does not apply to {@link java.math.BigInteger} targets, which cannot have a scale.</p>
     *
     * <p>A number exceeding the scale limit causes a {@link jakarta.json.bind.JsonbException} to be thrown.</p>
     *
     * <p>This limit can also be configured using the system property {@value #MAX_BIG_NUMBER_SCALE},
     * which takes precedence over configuration on {@code YassonConfig}.</p>
     *
     * <p>Example usage:</p>
     * {@snippet lang = "java" :
     * JsonbConfig config = new YassonConfig()
     *         .withMaxBigNumberScale(1000);
     *
     * try (Jsonb jsonb = JsonbBuilder.create(config)) {
     *     // Throws JsonbException if exponent produces a scale exceeding 1000
     *     BigDecimal value = jsonb.fromJson("1E+999999", BigDecimal.class);
     * }
     * }
     *
     * @param maxScale maximum absolute value of the scale allowed (default is {@code 100000})
     * @return this {@code YassonConfig} instance
     * @since 3.1.0
     */
    public YassonConfig withMaxBigNumberScale(int maxScale) {
        setProperty(MAX_BIG_NUMBER_SCALE, maxScale);
        return this;
    }

}
