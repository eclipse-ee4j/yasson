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

package org.eclipse.yasson.documented;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonStructure;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import jakarta.json.bind.adapter.JsonbAdapter;
import jakarta.json.bind.annotation.JsonbDateFormat;
import jakarta.json.bind.annotation.JsonbSubtype;
import jakarta.json.bind.annotation.JsonbTypeAdapter;
import jakarta.json.bind.annotation.JsonbTypeInfo;
import jakarta.json.bind.serializer.JsonbSerializer;
import jakarta.json.bind.spi.JsonbProvider;
import jakarta.json.stream.JsonGenerator;
import jakarta.json.stream.JsonParser;

import org.eclipse.yasson.FieldAccessStrategy;
import org.eclipse.yasson.ImplementationClass;
import org.eclipse.yasson.JsonBindingProvider;
import org.eclipse.yasson.YassonConfig;
import org.eclipse.yasson.YassonJsonb;
import org.eclipse.yasson.documented.JavadocExamplesTest.ImplementationClassDocs.TypedAnimal;
import org.eclipse.yasson.documented.JavadocExamplesTest.ImplementationClassDocs.TypedDog;
import org.eclipse.yasson.spi.JsonbComponentInstanceCreator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests proving that every {@code {@snippet}} in the user facing javadoc behaves as documented.
 * <p>
 * Each test mirrors one snippet. Where a snippet uses a placeholder (e.g. {@code myObject}, {@code ... set fields}),
 * the deviation is listed in the test comment.
 */
public class JavadocExamplesTest {

    private static final String PROVIDER_NAME = "org.eclipse.yasson.JsonBindingProvider";

    /**
     * Bean shared by the snippets that use {@code myObject}/{@code User}.
     */
    public static class User {
        private String name;
        private int age;

        public User() {
        }

        public User(String name, int age) {
            this.name = name;
            this.age = age;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getAge() {
            return age;
        }

        public void setAge(int age) {
            this.age = age;
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // module-info.java
    // ------------------------------------------------------------------------------------------------------------

    @Nested
    public class ModuleInfo {

        @Test
        public void basicUsage_javadocExample() throws Exception {
            // Mirrors the {@snippet} in module-info "Basic Usage"
            try (Jsonb jsonb = JsonbBuilder.create()) {
                User user = new User("Alice", 30);

                String json = jsonb.toJson(user);
                assertEquals("{\"age\":30,\"name\":\"Alice\"}", json);

                User result = jsonb.fromJson(json, User.class);
                assertEquals("Alice", result.getName());
                assertEquals(30, result.getAge());
            }
        }

        @Test
        public void configuration_javadocExample() throws Exception {
            // Mirrors the {@snippet} in module-info "Configuration"
            // Deviation: the snippet's undefined variable "user" is a User instance.
            User user = new User("Alice", 30);
            JsonbConfig config = new YassonConfig()
                    .withFailOnUnknownProperties(true)  // From YassonConfig
                    .withFormatting(true);              // From JsonbConfig

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                String formattedJson = jsonb.toJson(user);
                assertTrue(formattedJson.contains("\n"), formattedJson);
                assertTrue(formattedJson.contains("  \"age\""), formattedJson);

                assertThrows(JsonbException.class,
                             () -> jsonb.fromJson("{\"name\":\"Alice\",\"unknown\":1}", User.class));
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // JsonBindingProvider
    // ------------------------------------------------------------------------------------------------------------

    @Nested
    public class JsonBindingProviderDocs {

        @Test
        public void explicitProvider_javadocExample() throws Exception {
            // Mirrors the first {@snippet} in JsonBindingProvider
            JsonbProvider provider = JsonbProvider.provider(PROVIDER_NAME);
            assertInstanceOf(JsonBindingProvider.class, provider);

            try (Jsonb jsonb = provider.create().build()) {
                assertInstanceOf(YassonJsonb.class, jsonb);
                assertEquals("{\"age\":30,\"name\":\"Alice\"}", jsonb.toJson(new User("Alice", 30)));
            }
        }

        @Test
        public void standardUsage_javadocExample() throws Exception {
            // Mirrors the second {@snippet} in JsonBindingProvider
            // Deviation: myObject is a User, MyObject is User.
            User myObject = new User("Alice", 30);
            try (Jsonb jsonb = JsonbBuilder.create()) {
                String json = jsonb.toJson(myObject);
                User obj = jsonb.fromJson(json, User.class);
                assertEquals(myObject.getName(), obj.getName());
                assertEquals(myObject.getAge(), obj.getAge());
            }

            JsonbConfig config = new YassonConfig()
                    .withFailOnUnknownProperties(true);
            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                assertThrows(JsonbException.class,
                             () -> jsonb.fromJson("{\"name\":\"Alice\",\"unknown\":1}", User.class));
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // YassonConfig
    // ------------------------------------------------------------------------------------------------------------

    @Nested
    public class YassonConfigDocs {

        public static class Person {
            public String name;
        }

        public interface Animal {
            String getName();
        }

        public static class Dog implements Animal {
            private String name;

            public String getName() {
                return name;
            }

            public void setName(String name) {
                this.name = name;
            }
        }

        public static class PetOwner {
            public Animal pet;
        }

        public static class Event {
            @JsonbDateFormat("yyyy-MM-dd")
            public Instant date;
        }

        public static class TimestampRecord {
            @JsonbDateFormat(JsonbDateFormat.TIME_IN_MILLIS)
            public Instant timestamp;
        }

        public static class Order {
            public Customer customer;
            public List<Product> products = new ArrayList<>();
        }

        public static class Customer {
            public String name;
        }

        public static class Product {
            public String sku;
        }

        @Test
        public void classExample_javadocExample() throws Exception {
            // Mirrors the class level {@snippet} in YassonConfig
            // Deviation: myObject is a User.
            User myObject = new User("Alice", 30);
            JsonbConfig config = new YassonConfig()
                    .withFailOnUnknownProperties(true)
                    .withZeroTimeParseDefaulting(true)
                    .withFormatting(true); // JsonbConfig methods return JsonbConfig, so call them last

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                String json = jsonb.toJson(myObject);
                assertTrue(json.contains("\n"), json);
                User obj = jsonb.fromJson(json, User.class);
                assertEquals("Alice", obj.getName());
                assertEquals(30, obj.getAge());
            }
        }

        @Test
        public void withFailOnUnknownProperties_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withFailOnUnknownProperties
            JsonbConfig config = new YassonConfig()
                    .withFailOnUnknownProperties(true);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                assertThrows(JsonbException.class, () -> jsonb.fromJson(
                        "{\"name\":\"Alice\",\"extraProperty\":\"value\"}", Person.class));
            }

            // Negative control: false is the default and ignores unknown properties
            try (Jsonb jsonb = JsonbBuilder.create()) {
                Person p = jsonb.fromJson("{\"name\":\"Alice\",\"extraProperty\":\"value\"}", Person.class);
                assertEquals("Alice", p.name);
            }
        }

        @Test
        public void withUserTypeMapping_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withUserTypeMapping
            Map<Class<?>, Class<?>> mappings = Map.of(Animal.class, Dog.class);
            JsonbConfig config = new YassonConfig()
                    .withUserTypeMapping(mappings);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                PetOwner owner = jsonb.fromJson("{\"pet\":{\"name\":\"Buddy\"}}", PetOwner.class);
                assertInstanceOf(Dog.class, owner.pet);
                assertEquals("Buddy", owner.pet.getName());
            }
        }

        @Test
        public void withZeroTimeParseDefaulting_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withZeroTimeParseDefaulting
            JsonbConfig config = new YassonConfig()
                    .withZeroTimeParseDefaulting(true);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                Event event = jsonb.fromJson("{\"date\":\"2026-06-15\"}", Event.class);
                assertEquals(Instant.parse("2026-06-15T00:00:00Z"), event.date);
            }

            // Negative control: without the option a date-only pattern can not be parsed into an Instant
            try (Jsonb jsonb = JsonbBuilder.create()) {
                assertThrows(JsonbException.class, () -> jsonb.fromJson("{\"date\":\"2026-06-15\"}", Event.class));
            }
        }

        @Test
        public void withNullRootSerializer_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withNullRootSerializer
            JsonbSerializer<Person> nullPersonSerializer = (person, generator, ctx) -> {
                generator.writeStartObject();
                generator.write("name", "UNKNOWN");
                generator.writeEnd();
            };

            JsonbConfig config = new YassonConfig()
                    .withNullRootSerializer(nullPersonSerializer);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                // 1. Serializing a null Object reference:
                Person nullPerson = null;
                String jsonFromNull = jsonb.toJson(nullPerson);
                assertEquals("{\"name\":\"UNKNOWN\"}", jsonFromNull);

                // 2. Serializing an empty Optional:
                Optional<Person> emptyPerson = Optional.empty();
                String jsonFromEmpty = jsonb.toJson(emptyPerson);
                assertEquals("{\"name\":\"UNKNOWN\"}", jsonFromEmpty);
            }
        }

        @Test
        public void withEagerParsing_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withEagerParsing
            // Deviation: whether the metamodels are cached is not observable through the public API,
            // the test verifies that the configuration is accepted and the classes round trip.
            JsonbConfig config = new YassonConfig()
                    .withEagerParsing(Order.class, Customer.class, Product.class);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                Order order = new Order();
                order.customer = new Customer();
                order.customer.name = "Alice";
                Product product = new Product();
                product.sku = "A-1";
                order.products.add(product);

                Order parsed = jsonb.fromJson(jsonb.toJson(order), Order.class);
                assertEquals("Alice", parsed.customer.name);
                assertEquals("A-1", parsed.products.get(0).sku);
            }
        }

        /**
         * FIXME the documentation (and other assertions) for the FORCE_MAP_ARRAY_SERIALIZER_FOR_NULL_KEYS show that:
         * Map.of(null, "abc") -> [{"key": null, "value": "abc"}]
         * Map.of("abc", "123") -> [{"abc": "123"}]
         * 
         * We do not have documentation or existing tests to verify the following situation"
         * Map.of(null, "abc", "abc", "123"): should it be: 
         * - [{"key": null, "value": "abc"}, {"key": "abc", "value": "123"}] or
         * - [{"key": null, "value": "abc"}, {"abc", "123"}]
         * 
         * Currently this test fails with an exception which is the wrong thing to do!
         * 
         * jakarta.json.bind.JsonbException: Internal error: Illegal method during JSON generation, not valid in current context IN_FIELD
         * at org.eclipse.yasson@3.1.0-SNAPSHOT/org.eclipse.yasson.internal.SerializationContextImpl.marshall(SerializationContextImpl.java:137)
         * Suppressed: jakarta.json.stream.JsonGenerationException: Generating incomplete JSON
         * Caused by: jakarta.json.stream.JsonGenerationException: Illegal method during JSON generation, not valid in current context IN_FIELD
         * at org.eclipse.parsson@1.1.9/org.eclipse.parsson.JsonGeneratorImpl.writeKey(JsonGeneratorImpl.java:459)
         * 
         * Because the MapSerializer currently attempts to generate the following JSON string
         * [{"key": null, "value":"defaultValue"}, {"key": "key1": "value": "value1"}]
         * 
         * 
         * @throws Exception
         */
        @Test
        @Disabled("This passes if you have a map with ONLY a null key, but if the map has any other keys it fails.")
        public void withForceMapArraySerializerForNullKeys_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withForceMapArraySerializerForNullKeys
            JsonbConfig config = new YassonConfig()
                    .withForceMapArraySerializerForNullKeys(true);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                Map<String, String> map = new HashMap<>();
                map.put(null, "defaultValue");
                map.put("key1", "value1");

                String json = jsonb.toJson(map);
                assertEquals("[{\"key\":null,\"value\":\"defaultValue\"},{\"key\":\"key1\",\"value\":\"value1\"}]", json);
            }
        }

        @Test
        public void withTimeInMillisAsAString_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withTimeInMillisAsAString
            JsonbConfig config = new YassonConfig()
                    .withTimeInMillisAsAString(true);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                TimestampRecord record = new TimestampRecord();
                record.timestamp = Instant.ofEpochMilli(1425423600000L);

                String json = jsonb.toJson(record);
                assertEquals("{\"timestamp\":\"1425423600000\"}", json);
                TimestampRecord parsed = jsonb.fromJson(json, TimestampRecord.class);
                assertEquals(Instant.ofEpochMilli(1425423600000L), parsed.timestamp);
            }

            // Negative control: by default the timestamp is a JSON number
            try (Jsonb jsonb = JsonbBuilder.create()) {
                TimestampRecord record = new TimestampRecord();
                record.timestamp = Instant.ofEpochMilli(1425423600000L);
                assertEquals("{\"timestamp\":1425423600000}", jsonb.toJson(record));
            }
        }

        @Test
        public void withMaxBigNumberLength_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withMaxBigNumberLength
            // Deviation: the placeholder "12345..." is replaced with generated digits.
            assumeTrue(System.getProperty(YassonConfig.MAX_BIG_NUMBER_LENGTH) == null,
                       "System property takes precedence over the configuration");
            JsonbConfig config = new YassonConfig()
                    .withMaxBigNumberLength(500);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                BigDecimal value = jsonb.fromJson("1".repeat(500), BigDecimal.class);
                assertEquals(new BigDecimal("1".repeat(500)), value);

                assertThrows(JsonbException.class, () -> jsonb.fromJson("1".repeat(501), BigDecimal.class));
            }
        }

        @Test
        public void withMaxBigNumberScale_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonConfig#withMaxBigNumberScale
            assumeTrue(System.getProperty(YassonConfig.MAX_BIG_NUMBER_SCALE) == null,
                       "System property takes precedence over the configuration");
            JsonbConfig config = new YassonConfig()
                    .withMaxBigNumberScale(1000);

            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                assertThrows(JsonbException.class, () -> jsonb.fromJson("1E+999999", BigDecimal.class));

                BigDecimal value = jsonb.fromJson("1E+1000", BigDecimal.class);
                assertEquals(new BigDecimal("1E+1000"), value);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // YassonJsonb
    // ------------------------------------------------------------------------------------------------------------

    @Nested
    public class YassonJsonbDocs {

        public static class Person {
            private String name;
            private int age;

            public Person() {
            }

            public Person(String name, int age) {
                this.name = name;
                this.age = age;
            }

            public String getName() {
                return name;
            }

            public void setName(String name) {
                this.name = name;
            }

            public int getAge() {
                return age;
            }

            public void setAge(int age) {
                this.age = age;
            }
        }

        private final List<Person> persons = List.of(new Person("John", 30), new Person("Jane", 28));
        private YassonJsonb jsonb;

        @BeforeEach
        public void createJsonb() {
            jsonb = (YassonJsonb) JsonbBuilder.create();
        }

        @AfterEach
        public void closeJsonb() throws Exception {
            jsonb.close();
        }

        private Type listOfPersons() {
            return new ArrayList<Person>() { }.getClass().getGenericSuperclass();
        }

        private void assertPerson(String name, int age, Person person) {
            assertEquals(name, person.getName());
            assertEquals(age, person.getAge());
        }

        // ---- class level snippets

        @Test
        public void obtainingInstance_cast_javadocExample() throws Exception {
            // Mirrors the first {@snippet} in YassonJsonb
            try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create()) {
                assertEquals("{\"age\":30,\"name\":\"John\"}", jsonb.toJson(new Person("John", 30)));
            }
        }

        @Test
        public void obtainingInstance_provider_javadocExample() throws Exception {
            // Mirrors the second {@snippet} in YassonJsonb
            JsonbProvider provider = JsonbProvider.provider(PROVIDER_NAME);
            try (YassonJsonb jsonb = (YassonJsonb) provider.create().withConfig(new YassonConfig()).build()) {
                assertEquals("{\"age\":30,\"name\":\"John\"}", jsonb.toJson(new Person("John", 30)));
            }

            // The Yasson specific configuration is honoured
            YassonConfig strict = new YassonConfig().withFailOnUnknownProperties(true);
            try (YassonJsonb jsonb = (YassonJsonb) provider.create().withConfig(strict).build()) {
                assertThrows(JsonbException.class, () -> jsonb.fromJson("{\"unknown\":1}", Person.class));
            }
        }

        @Test
        public void sharedGenerator_javadocExample() throws Exception {
            // Mirrors the "shared JsonGenerator" {@snippet} in YassonJsonb
            StringWriter writer = new StringWriter();
            try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create();
                    JsonGenerator generator = Json.createGenerator(writer)) {
                generator.writeStartObject();
                generator.write("id", 1);
                generator.writeKey("person");
                jsonb.toJson(new Person("John", 30), generator);   // generator remains open
                generator.writeEnd();
            }
            assertEquals("{\"id\":1,\"person\":{\"age\":30,\"name\":\"John\"}}", writer.toString());
        }

        @Test
        public void parserRead_javadocExample() throws Exception {
            // Mirrors the "JsonParser" {@snippet} in YassonJsonb
            try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create();
                    JsonParser parser = Json.createParser(new StringReader("{\"name\":\"John\",\"age\":30}"))) {
                Person person = jsonb.fromJson(parser, Person.class);
                assertPerson("John", 30, person);
            }
        }

        @Test
        public void jsonStructureRoundTrip_javadocExample() throws Exception {
            // Mirrors the "JsonStructure" {@snippet} in YassonJsonb
            try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create()) {
                JsonStructure structure = jsonb.toJsonStructure(new Person("John", 30));
                JsonObject object = structure.asJsonObject();
                assertEquals("John", object.getString("name"));

                Person copy = jsonb.fromJsonStructure(object, Person.class);
                assertPerson("John", 30, copy);
            }
        }

        @Test
        public void typeOverloads_javadocExample() throws Exception {
            // Mirrors the "Type overloads" {@snippet} in YassonJsonb
            Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();

            try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create()) {
                JsonStructure structure = jsonb.toJsonStructure(persons, listOfPersons);
                List<Person> result = jsonb.fromJsonStructure(structure, listOfPersons);
                assertEquals(2, result.size());
                assertPerson("John", 30, result.get(0));
                assertPerson("Jane", 28, result.get(1));
            }
        }

        // ---- method level snippets

        @Test
        public void fromJsonParserClass_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonJsonb#fromJson(JsonParser, Class)
            try (JsonParser parser = Json.createParser(new StringReader("{\"name\":\"John\",\"age\":30}"))) {
                Person person = jsonb.fromJson(parser, Person.class);
                assertPerson("John", 30, person);
            }
        }

        @Test
        public void fromJsonParserType_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonJsonb#fromJson(JsonParser, Type)
            Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
            try (JsonParser parser = Json.createParser(new StringReader("[{\"name\":\"John\"},{\"name\":\"Jane\"}]"))) {
                List<Person> persons = jsonb.fromJson(parser, listOfPersons);
                assertEquals(2, persons.size());
                assertEquals("John", persons.get(0).getName());
                assertEquals("Jane", persons.get(1).getName());
            }
        }

        @Test
        public void fromJsonStructureClass_javadocExample() {
            // Mirrors the {@snippet} in YassonJsonb#fromJsonStructure(JsonStructure, Class)
            JsonObject json = Json.createObjectBuilder()
                    .add("name", "John")
                    .add("age", 30)
                    .build();
            Person person = jsonb.fromJsonStructure(json, Person.class);
            assertPerson("John", 30, person);
        }

        @Test
        public void fromJsonStructureType_javadocExample() {
            // Mirrors the {@snippet} in YassonJsonb#fromJsonStructure(JsonStructure, Type)
            Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
            JsonArray json = Json.createArrayBuilder()
                    .add(Json.createObjectBuilder().add("name", "John"))
                    .add(Json.createObjectBuilder().add("name", "Jane"))
                    .build();
            List<Person> persons = jsonb.fromJsonStructure(json, listOfPersons);
            assertEquals(2, persons.size());
            assertPerson("John", 0, persons.get(0));
            assertPerson("Jane", 0, persons.get(1));
        }

        @Test
        public void toJsonGenerator_javadocExample() throws Exception {
            // Mirrors the {@snippet} in YassonJsonb#toJson(Object, JsonGenerator)
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (JsonGenerator generator = Json.createGenerator(outputStream)) {
                generator.writeStartArray();
                jsonb.toJson(new Person("John", 30), generator);
                jsonb.toJson(new Person("Jane", 28), generator);
                generator.writeEnd();
            }
            assertEquals("[{\"age\":30,\"name\":\"John\"},{\"age\":28,\"name\":\"Jane\"}]",
                         outputStream.toString(StandardCharsets.UTF_8));
        }

        @Test
        public void toJsonTypeGenerator_javadocExample() {
            // Mirrors the {@snippet} in YassonJsonb#toJson(Object, Type, JsonGenerator)
            StringWriter writer = new StringWriter();
            Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
            try (JsonGenerator generator = Json.createGenerator(writer)) {
                jsonb.toJson(persons, listOfPersons, generator);
            }
            assertEquals("[{\"age\":30,\"name\":\"John\"},{\"age\":28,\"name\":\"Jane\"}]", writer.toString());
        }

        @Test
        public void toJsonStructure_javadocExample() {
            // Mirrors the {@snippet} in YassonJsonb#toJsonStructure(Object)
            JsonStructure structure = jsonb.toJsonStructure(new Person("John", 30));
            String name = structure.asJsonObject().getString("name");
            assertEquals("John", name);
        }

        @Test
        public void toJsonStructureType_javadocExample() {
            // Mirrors the {@snippet} in YassonJsonb#toJsonStructure(Object, Type)
            Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
            JsonArray array = jsonb.toJsonStructure(persons, listOfPersons).asJsonArray();
            assertEquals(2, array.size());
            assertEquals("John", array.getJsonObject(0).getString("name"));
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // FieldAccessStrategy
    // ------------------------------------------------------------------------------------------------------------

    @Nested
    public class FieldAccessStrategyDocs {

        public static class Person {
            private String name;
            private int age;

            // No getters or setters are required, fields are accessed directly.
        }

        @Test
        public void fieldAccess_javadocExample() throws Exception {
            // Mirrors the {@snippet} in FieldAccessStrategy
            // Deviation: "... set fields" is replaced by direct assignment (same top level class) and by fromJson.
            JsonbConfig config = new JsonbConfig()
                    .withPropertyVisibilityStrategy(new FieldAccessStrategy());
            try (Jsonb jsonb = JsonbBuilder.create(config)) {
                Person person = new Person();
                person.name = "Alice";
                person.age = 30;
                String json = jsonb.toJson(person);              // {"age":30,"name":"Alice"}
                assertEquals("{\"age\":30,\"name\":\"Alice\"}", json);

                Person parsed = jsonb.fromJson(json, Person.class);
                assertEquals("Alice", parsed.name);
                assertEquals(30, parsed.age);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // ImplementationClass
    // ------------------------------------------------------------------------------------------------------------

    @Nested
    public class ImplementationClassDocs {

        public interface Animal {
            String getName();
        }

        public static class Dog implements Animal {
            private String name;

            public String getName() {
                return name;
            }

            public void setName(String name) {
                this.name = name;
            }
        }

        public static class Owner {
            // Without the annotation Yasson could not instantiate Animal.
            @ImplementationClass(Dog.class)
            private Animal pet;

            public Animal getPet() {
                return pet;
            }

            public void setPet(Animal pet) {
                this.pet = pet;
            }
        }

        @JsonbTypeInfo({
                @JsonbSubtype(alias = "dog", type = TypedDog.class)
        })
        public interface TypedAnimal {
            String getName();
        }

        public static class TypedDog implements TypedAnimal {
            private String name;

            public String getName() {
                return name;
            }

            public void setName(String name) {
                this.name = name;
            }
        }

        public static class TypedOwner {
            // No @ImplementationClass needed, the implementation is chosen from the JSON.
            private TypedAnimal pet;

            public TypedAnimal getPet() {
                return pet;
            }

            public void setPet(TypedAnimal pet) {
                this.pet = pet;
            }
        }

        @Test
        public void implementationClass_javadocExample() throws Exception {
            // Mirrors the first {@snippet} in ImplementationClass
            try (Jsonb jsonb = JsonbBuilder.create()) {
                Owner owner = jsonb.fromJson("{\"pet\":{\"name\":\"Rex\"}}", Owner.class);
                assertInstanceOf(Dog.class, owner.getPet());
                assertEquals("Rex", owner.getPet().getName());
            }
        }

        @Test
        public void jsonbTypeInfo_javadocExample() throws Exception {
            // Mirrors the second {@snippet} in ImplementationClass
            // Deviation: the interface/class names carry a "Typed" prefix to coexist with the first snippet's types,
            // and the "... other implementations" placeholder is dropped.
            try (Jsonb jsonb = JsonbBuilder.create()) {
                TypedOwner owner = jsonb.fromJson("{\"pet\":{\"@type\":\"dog\",\"name\":\"Rex\"}}", TypedOwner.class);
                assertInstanceOf(TypedDog.class, owner.getPet());
                assertEquals("Rex", owner.getPet().getName());

                String json = jsonb.toJson(owner);
                assertEquals("{\"pet\":{\"@type\":\"dog\",\"name\":\"Rex\"}}", json);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // JsonbComponentInstanceCreator
    // ------------------------------------------------------------------------------------------------------------

    /**
     * Tests for the {@code {@snippet}} and "Service Registration" section of {@link JsonbComponentInstanceCreator}.
     *
     * <h2>Why the discovery test uses a child-first class loader</h2>
     * The tests run with their classes patched into the named module {@code org.eclipse.yasson}. For a provider in a
     * named module, {@link java.util.ServiceLoader} only honours a {@code provides} directive in
     * {@code module-info.java}; a {@code META-INF/services} file naming that class is ignored. The
     * {@code customCreator_discovery_javadocExample} test must exercise the {@code META-INF/services} registration
     * documented in the javadoc, so it:
     * <ol>
     *     <li>writes a {@code META-INF/services} file into a temporary directory,</li>
     *     <li>copies the compiled {@code CustomComponentInstanceCreator} class file into the same directory, and</li>
     *     <li>loads it through {@link ChildFirstLoader}, which defines that one class itself instead of delegating to
     *     its parent. The copy then lives in the unnamed module of that loader and is discovered through the
     *     services file via the thread context class loader.</li>
     * </ol>
     * Side effects of this approach:
     * <ul>
     *     <li>Two copies of {@code CustomComponentInstanceCreator} exist at runtime (the test's and the loaded one).
     *     The copy is not a nest member of the test class, so a {@code private} field it uses would fail with an
     *     {@link IllegalAccessError}. That is why {@code CREATED} is {@code public static}; it is shared because the
     *     copy still resolves the test class through the parent loader.</li>
     *     <li>The thread context class loader is replaced for the duration of the test and restored in a
     *     {@code finally} block, so no global state leaks into other tests.</li>
     * </ul>
     *
     * <h2>Alternative: a separate fixture module</h2>
     * The same discovery could be tested with real {@code provides} semantics by moving
     * {@code CustomComponentInstanceCreator} into a fixture module compiled apart from the regular test sources, like
     * the {@code yasson.test.closed} module in {@code src/test/jpms} that {@code JpmsAccessTest} uses, and declaring
     * {@code provides org.eclipse.yasson.spi.JsonbComponentInstanceCreator with ...} there. It was not done because
     * the {@code default-test} surefire execution adds {@code yasson.test.closed} to every test JVM with
     * {@code --add-modules}. The provider has priority {@code 100}, so every {@code Jsonb} instance in every test
     * would use it instead of the default CDI/reflection creator, which would likely change the behaviour of unrelated
     * tests (for example those in {@code org.eclipse.yasson.internal.cdi}; this was not verified). Doing it safely
     * would need its own module and a
     * dedicated surefire execution that is excluded from {@code default-test}, which is a lot of build configuration
     * for a single test.
     */
    @Nested
    public class JsonbComponentInstanceCreatorDocs {

        public static final AtomicInteger CREATED = new AtomicInteger();
        private static final String CREATOR_NAME = CustomComponentInstanceCreator.class.getName();

        /**
         * Copied from the {@code {@snippet}}. The counter was added to observe usage in the discovery test.
         */
        public static class CustomComponentInstanceCreator implements JsonbComponentInstanceCreator {

            private final Map<Class<?>, Object> componentCache = new ConcurrentHashMap<>();

            @Override
            @SuppressWarnings("unchecked")
            public <T> T getOrCreateComponent(Class<T> componentClass) {
                return (T) componentCache.computeIfAbsent(componentClass, clazz -> {
                    try {
                        CREATED.incrementAndGet();
                        // Create instance or resolve from a DI container (e.g., Spring ApplicationContext)
                        return clazz.getDeclaredConstructor().newInstance();
                    } catch (Exception e) {
                        throw new JsonbException("Failed to instantiate component: " + clazz.getName(), e);
                    }
                });
            }

            @Override
            public int getPriority() {
                return 100; // Takes precedence over default priority (0)
            }

            @Override
            public void close() throws IOException {
                componentCache.clear();
            }
        }

        public static class Component {
        }

        public static class NoDefaultConstructorComponent {
            public NoDefaultConstructorComponent(String ignored) {
            }
        }

        public static class UpperCaseAdapter implements JsonbAdapter<String, String> {
            @Override
            public String adaptToJson(String obj) {
                return obj.toUpperCase();
            }

            @Override
            public String adaptFromJson(String obj) {
                return obj.toLowerCase();
            }
        }

        public static class AdaptedBean {
            @JsonbTypeAdapter(UpperCaseAdapter.class)
            public String value;
        }

        /**
         * Loads the creator class itself instead of delegating to the parent, so that the copy lives in the unnamed
         * module. The test classes are patched into the named module {@code org.eclipse.yasson}, and
         * {@link java.util.ServiceLoader} only finds providers of a named module through {@code provides}.
         */
        private static final class ChildFirstLoader extends URLClassLoader {

            ChildFirstLoader(URL[] urls, ClassLoader parent) {
                super(urls, parent);
            }

            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (!CREATOR_NAME.equals(name)) {
                    return super.loadClass(name, resolve);
                }
                synchronized (getClassLoadingLock(name)) {
                    Class<?> loaded = findLoadedClass(name);
                    return loaded != null ? loaded : findClass(name);
                }
            }
        }

        @AfterEach
        public void resetCounter() {
            CREATED.set(0);
        }

        @Test
        public void customCreator_contract_javadocExample() throws Exception {
            // Mirrors the {@snippet} in JsonbComponentInstanceCreator, tested directly
            try (CustomComponentInstanceCreator creator = new CustomComponentInstanceCreator()) {
                Component first = creator.getOrCreateComponent(Component.class);
                assertSame(first, creator.getOrCreateComponent(Component.class));

                assertEquals(100, creator.getPriority());
                assertTrue(creator.getPriority() > JsonbComponentInstanceCreator.DEFAULT_PRIORITY);

                creator.close();
                assertNotSame(first, creator.getOrCreateComponent(Component.class));

                JsonbException exception = assertThrows(JsonbException.class,
                        () -> creator.getOrCreateComponent(NoDefaultConstructorComponent.class));
                assertEquals("Failed to instantiate component: " + NoDefaultConstructorComponent.class.getName(),
                             exception.getMessage());
            }
        }

        @Test
        public void customCreator_discovery_javadocExample(@TempDir Path tempDir) throws Exception {
            // Mirrors "Service Registration": a META-INF/services file named after the SPI lists the implementation
            assertEquals("org.eclipse.yasson.spi.JsonbComponentInstanceCreator",
                         JsonbComponentInstanceCreator.class.getName());
            Path services = tempDir.resolve("META-INF/services/org.eclipse.yasson.spi.JsonbComponentInstanceCreator");
            Files.createDirectories(services.getParent());
            Files.writeString(services, CREATOR_NAME);
            String classFile = CREATOR_NAME.replace('.', '/') + ".class";
            Path copy = tempDir.resolve(classFile);
            Files.createDirectories(copy.getParent());
            try (InputStream in = CustomComponentInstanceCreator.class.getClassLoader().getResourceAsStream(classFile)) {
                Files.copy(in, copy);
            }

            ClassLoader original = Thread.currentThread().getContextClassLoader();
            try (URLClassLoader loader = new ChildFirstLoader(new URL[] {tempDir.toUri().toURL()}, original)) {
                Thread.currentThread().setContextClassLoader(loader);
                try (Jsonb jsonb = JsonbBuilder.create()) {
                    AdaptedBean bean = new AdaptedBean();
                    bean.value = "abc";
                    assertEquals("{\"value\":\"ABC\"}", jsonb.toJson(bean));
                    assertTrue(CREATED.get() > 0, "The custom JsonbComponentInstanceCreator was not used");
                }
            } finally {
                Thread.currentThread().setContextClassLoader(original);
            }
        }
    }
}
