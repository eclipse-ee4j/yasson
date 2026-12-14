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

import java.lang.reflect.Type;

import jakarta.json.JsonStructure;
import jakarta.json.bind.JsonbException;
import jakarta.json.stream.JsonGenerator;
import jakarta.json.stream.JsonParser;

/**
 * Yasson specific extension of {@link jakarta.json.bind.Jsonb} that adds methods operating directly on
 * {@link JsonGenerator}, {@link JsonParser} and {@link JsonStructure} types.
 *
 * <p>The standard {@link jakarta.json.bind.Jsonb} API works on top of {@link java.lang.String},
 * {@link java.io.InputStream} / {@link java.io.OutputStream} or {@link java.io.Reader} / {@link java.io.Writer}
 * and the underlying {@link jakarta.json.spi.JsonProvider} creates the generator / parser instances internally
 * at runtime.
 *
 * <p>This interface instead accepts generators and parsers that are already instantiated by the caller. This is
 * useful when:
 * <ul>
 *     <li>Jakarta JSON binding is only a part of a larger JSON processing stream, for example when a single Java object
 *     is bound in the middle of a document that is otherwise written or read by hand.</li>
 *     <li>The generator or parser has to be configured in a way that is not possible through
 *     {@link jakarta.json.bind.JsonbConfig} (a custom {@link jakarta.json.spi.JsonProvider},
 *     pretty printing options, a specific input source, etc.).</li>
 *     <li>Multiple objects are written to or read from the same stream, and the stream must stay open between calls.</li>
 *     <li>An in-memory JSON Processing tree ({@link JsonStructure}) is already available or is desired, so the textual
 *     form can be skipped entirely.</li>
 * </ul>
 *
 * <p>Generators and parsers passed to this interface must be fully initialized by the caller. Yasson does not apply
 * any further configuration to them (for example {@link jakarta.json.bind.JsonbConfig#withFormatting(Boolean)}
 * is not applied to a user supplied {@link JsonGenerator}), and it does not close them.
 *
 * <h2>Obtaining an instance</h2>
 *
 * <p>Instances are created by the same {@link jakarta.json.bind.JsonbBuilder} that creates any other
 * {@link jakarta.json.bind.Jsonb}. When Yasson is the JSON binding provider on the classpath the returned instance can
 * be cast to {@code YassonJsonb}:
 * 
 * {@snippet lang = "java" :
 * try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create()) {
 *     // use the Yasson specific methods
 * }
 * }
 *
 * <p>When several JSON binding providers are present, {@link JsonBindingProvider} can be selected explicitly, and
 * Yasson specific options can be supplied through {@link YassonConfig}:
 * 
 * {@snippet lang = "java" :
 * JsonbProvider provider = JsonbProvider.provider("org.eclipse.yasson.JsonBindingProvider");
 * try (YassonJsonb jsonb = (YassonJsonb) provider.create().withConfig(new YassonConfig()).build()) {
 *     // use the Yasson specific methods
 * }
 * }
 *
 * <h2>Examples</h2>
 *
 * <p>Serializing an object into a {@link JsonGenerator} that is shared with hand written JSON processing output:
 * 
 * {@snippet lang = "java" :
 * StringWriter writer = new StringWriter();
 * try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create();
 *         JsonGenerator generator = Json.createGenerator(writer)) {
 *     generator.writeStartObject();
 *     generator.write("id", 1);
 *     generator.writeKey("person");
 *     jsonb.toJson(new Person("John", 30), generator);   // generator remains open
 *     generator.writeEnd();
 * }
 * // {"id":1,"person":{"age":30,"name":"John"}}
 * }
 *
 * <p>Reading an object from a {@link JsonParser} positioned at the start of the document:
 * 
 * {@snippet lang = "java" :
 * try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create();
 *         JsonParser parser = Json.createParser(new StringReader("{\"name\":\"John\",\"age\":30}"))) {
 *     Person person = jsonb.fromJson(parser, Person.class);
 * }
 * }
 *
 * <p>Converting between Java objects and a {@link JsonStructure} without going through a {@link java.lang.String}:
 * 
 * {@snippet lang = "java" :
 * try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create()) {
 *     JsonStructure structure = jsonb.toJsonStructure(new Person("John", 30));
 *     JsonObject object = structure.asJsonObject();
 *
 *     Person copy = jsonb.fromJsonStructure(object, Person.class);
 * }
 * }
 *
 * <p>Using the {@link Type} overloads for generic types, where {@link Class} alone cannot carry the type arguments:
 * 
 * {@snippet lang = "java" :
 * Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
 *
 * try (YassonJsonb jsonb = (YassonJsonb) JsonbBuilder.create()) {
 *     JsonStructure structure = jsonb.toJsonStructure(persons, listOfPersons);
 *     List<Person> result = jsonb.fromJsonStructure(structure, listOfPersons);
 * }
 * }
 *
 * @see jakarta.json.bind.Jsonb
 * @see YassonConfig
 * @see JsonBindingProvider
 */
public interface YassonJsonb extends jakarta.json.bind.Jsonb {

    /**
     * Reads in a JSON data with a specified {@link JsonParser} and return the
     * resulting content tree. Provided json parser must be fully initialized,
     * no further configurations will be applied.
     *
     * <p>The parser is not closed by this method; closing it remains the responsibility of the caller.
     * 
     * {@snippet lang = "java" :
     * try (JsonParser parser = Json.createParser(new StringReader("{\"name\":\"John\",\"age\":30}"))) {
     *     Person person = jsonb.fromJson(parser, Person.class);
     * }
     * }
     *
     * @param jsonParser The json parser instance to be used to read JSON data.
     * @param type       Type of the content tree's root object.
     * @param <T>        Type of the content tree's root object.
     * @return the newly created root object of the java content tree
     * @throws JsonbException       If any unexpected error(s) occur(s) during deserialization.
     */
    <T> T fromJson(JsonParser jsonParser, Class<T> type) throws JsonbException;

    /**
     * Reads in a JSON data with a specified {@link JsonParser} and return the
     * resulting content tree. Provided json parser must be fully initialized,
     * no further configurations will be applied.
     *
     * <p>Use this variant when the root type is generic or is only known at runtime.
     * 
     * {@snippet lang = "java" :
     * Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
     * try (JsonParser parser = Json.createParser(new StringReader("[{\"name\":\"John\"},{\"name\":\"Jane\"}]"))) {
     *     List<Person> persons = jsonb.fromJson(parser, listOfPersons);
     * }
     * }
     *
     * @param jsonParser  The json parser instance to be used to read JSON data.
     * @param runtimeType Runtime type of the content tree's root object.
     * @param <T>         Type of the content tree's root object.
     * @return the newly created root object of the java content tree
     * @throws JsonbException       If any unexpected error(s) occur(s) during deserialization.
     */
    <T> T fromJson(JsonParser jsonParser, Type runtimeType) throws JsonbException;

    /**
     * Reads a {@link JsonStructure} and and converts it into
     * resulting java content tree.
     *
     * <p>This avoids serializing the structure into text and parsing it again.
     * 
     * {@snippet lang = "java" :
     * JsonObject json = Json.createObjectBuilder()
     *         .add("name", "John")
     *         .add("age", 30)
     *         .build();
     * Person person = jsonb.fromJsonStructure(json, Person.class);
     * }
     *
     * @param jsonStructure {@link JsonStructure} to be used as a source for conversion.
     * @param type          Type of the content tree's root object.
     * @param <T>           Type of the content tree's root object.
     * @return the newly created root object of the java content tree
     * @throws JsonbException       If any unexpected error(s) occur(s) during conversion.
     */
    <T> T fromJsonStructure(JsonStructure jsonStructure, Class<T> type) throws JsonbException;

    /**
     * Reads a {@link JsonStructure} and and converts it into
     * resulting java content tree.
     *
     * <p>Use this variant when the root type is generic or is only known at runtime.
     * 
     * {@snippet lang = "java" :
     * Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
     * JsonArray json = Json.createArrayBuilder()
     *         .add(Json.createObjectBuilder().add("name", "John"))
     *         .add(Json.createObjectBuilder().add("name", "Jane"))
     *         .build();
     * List<Person> persons = jsonb.fromJsonStructure(json, listOfPersons);
     * }
     *
     * @param jsonStructure {@link JsonStructure} to be used as a source for conversion.
     * @param runtimeType   Runtime type of the content tree's root object.
     * @param <T>           Type of the content tree's root object.
     * @return the newly created root object of the java content tree
     * @throws JsonbException       If any unexpected error(s) occur(s) during deserialization.
     */
    <T> T fromJsonStructure(JsonStructure jsonStructure, Type runtimeType) throws JsonbException;

    /**
     * Writes the object content tree with a specified {@link JsonGenerator}.
     * Provided json generator must be fully initialized, no further configurations are applied.
     *
     * <p>Because the generator is not closed, several objects can be written to it, or the output
     * can be mixed with values written directly through the generator.
     * 
     * {@snippet lang = "java" :
     * try (JsonGenerator generator = Json.createGenerator(outputStream)) {
     *     generator.writeStartArray();
     *     jsonb.toJson(new Person("John", 30), generator);
     *     jsonb.toJson(new Person("Jane", 28), generator);
     *     generator.writeEnd();
     * }
     * }
     *
     * @param object        The object content tree to be serialized.
     * @param jsonGenerator The json generator to write JSON data. The generator is not closed
     *                      on a completion for further interaction.
     * @throws JsonbException       If any unexpected problem occurs during the
     *                              serialization.
     * @since JSON Binding 1.0
     */
    void toJson(Object object, JsonGenerator jsonGenerator) throws JsonbException;

    /**
     * Writes the object content tree with a specified {@link JsonGenerator}.
     * Provided json generator must be fully initialized, no further configurations are applied.
     *
     * <p>Use this variant when the root type is generic, or when the object should be serialized
     * as a supertype or interface of its actual class.
     * 
     * {@snippet lang = "java" :
     * Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
     * try (JsonGenerator generator = Json.createGenerator(writer)) {
     *     jsonb.toJson(persons, listOfPersons, generator);
     * }
     * }
     *
     * @param object        The object content tree to be serialized.
     * @param runtimeType   Runtime type of the content tree's root object.
     * @param jsonGenerator The json generator to write JSON data. The generator is not closed
     *                      on a completion for further interaction.
     * @throws JsonbException       If any unexpected problem occurs during the
     *                              serialization.
     * @since JSON Binding 1.0
     */
    void toJson(Object object, Type runtimeType, JsonGenerator jsonGenerator) throws JsonbException;

    /**
     * Serializes the object content tree to a {@link jakarta.json.JsonStructure}.
     *
     * <p>The result is a {@link jakarta.json.JsonObject} or {@link jakarta.json.JsonArray}
     * depending on the serialized object.
     * 
     * {@snippet lang = "java" :
     * JsonStructure structure = jsonb.toJsonStructure(new Person("John", 30));
     * String name = structure.asJsonObject().getString("name");
     * }
     *
     * @param object The object content tree to be serialized.
     * @return The {@link JsonStructure} serialized from java content tree.
     * @throws JsonbException       If any unexpected problem occurs during the
     *                              serialization.
     * @since JSON Binding 1.0
     */
    JsonStructure toJsonStructure(Object object) throws JsonbException;

    /**
     * Serializes the object content tree to a {@link jakarta.json.JsonStructure}.
     *
     * <p>Use this variant when the root type is generic, or when the object should be serialized
     * as a supertype or interface of its actual class.
     * 
     * {@snippet lang = "java" :
     * Type listOfPersons = new ArrayList<Person>() { }.getClass().getGenericSuperclass();
     * JsonArray array = jsonb.toJsonStructure(persons, listOfPersons).asJsonArray();
     * }
     *
     * @param object      The object content tree to be serialized.
     * @param runtimeType Runtime type of the content tree's root object.
     * @return The {@link JsonStructure} serialized from java content tree.
     * @throws JsonbException       If any unexpected problem occurs during the
     *                              serialization.
     * @since JSON Binding 1.0
     */
    JsonStructure toJsonStructure(Object object, Type runtimeType) throws JsonbException;
}
