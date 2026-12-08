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

package org.eclipse.yasson.serializers;

import java.lang.reflect.Type;
import java.util.List;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.adapter.JsonbAdapter;
import jakarta.json.bind.serializer.DeserializationContext;
import jakarta.json.bind.serializer.JsonbDeserializer;
import jakarta.json.bind.serializer.JsonbSerializer;
import jakarta.json.bind.serializer.SerializationContext;
import jakarta.json.stream.JsonGenerator;
import jakarta.json.stream.JsonParser;

import org.eclipse.yasson.TestTypeToken;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A serializer, deserializer or adapter registered in the {@link JsonbConfig} for a generic type with
 * unbounded wildcards, such as {@code Wrapper<?>}, or for the raw type {@code Wrapper}, is used for all
 * {@code Wrapper} values, also when the value is the root value
 * (<a href="https://github.com/eclipse-ee4j/yasson/issues/639">#639</a>).
 */
public class GenericTypeComponentTest {

    public static class Wrapper<T> {

        public T value;

        public Wrapper() {
        }

        public Wrapper(T value) {
            this.value = value;
        }
    }

    public static class WildcardSerializer implements JsonbSerializer<Wrapper<?>> {

        @Override
        public void serialize(Wrapper<?> obj, JsonGenerator generator, SerializationContext ctx) {
            generator.write("serializer:" + obj.value);
        }
    }

    @SuppressWarnings("rawtypes")
    public static class RawSerializer implements JsonbSerializer<Wrapper> {

        @Override
        public void serialize(Wrapper obj, JsonGenerator generator, SerializationContext ctx) {
            generator.write("serializer:" + obj.value);
        }
    }

    public static class NumberWrapperSerializer implements JsonbSerializer<Wrapper<Number>> {

        @Override
        public void serialize(Wrapper<Number> obj, JsonGenerator generator, SerializationContext ctx) {
            generator.write("serializer:" + obj.value);
        }
    }

    public static class WildcardDeserializer implements JsonbDeserializer<Wrapper<?>> {

        @Override
        public Wrapper<?> deserialize(JsonParser parser, DeserializationContext ctx, Type rtType) {
            return new Wrapper<>("deserializer:" + parser.getString());
        }
    }

    public static class WildcardAdapter implements JsonbAdapter<Wrapper<?>, String> {

        @Override
        public String adaptToJson(Wrapper<?> obj) {
            return "adapter:" + obj.value;
        }

        @Override
        public Wrapper<?> adaptFromJson(String obj) {
            return new Wrapper<>("adapter:" + obj);
        }
    }

    public static class Holder {

        public Wrapper<String> typed = new Wrapper<>("a");

        public Wrapper<?> wildcard = new Wrapper<>("b");

        @SuppressWarnings("rawtypes")
        public Wrapper raw = new Wrapper<>("c");
    }

    @Test
    public void wildcardSerializerIsUsedForRootValue() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withSerializers(new WildcardSerializer()))) {
            assertEquals("\"serializer:a\"", jsonb.toJson(new Wrapper<>("a")));
            assertEquals("\"serializer:a\"", jsonb.toJson(new Wrapper<>("a"), new TestTypeToken<Wrapper<String>>() { }.getType()));
            assertEquals("[\"serializer:a\"]", jsonb.toJson(List.of(new Wrapper<>("a"))));
        }
    }

    @Test
    public void wildcardSerializerIsUsedForProperties() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withSerializers(new WildcardSerializer()))) {
            assertEquals("{\"raw\":\"serializer:c\",\"typed\":\"serializer:a\",\"wildcard\":\"serializer:b\"}",
                         jsonb.toJson(new Holder()));
        }
    }

    @Test
    public void rawSerializerIsUsedForProperties() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withSerializers(new RawSerializer()))) {
            assertEquals("{\"raw\":\"serializer:c\",\"typed\":\"serializer:a\",\"wildcard\":\"serializer:b\"}",
                         jsonb.toJson(new Holder()));
        }
    }

    @Test
    public void serializerForOtherTypeArgumentIsNotUsed() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withSerializers(new NumberWrapperSerializer()))) {
            assertEquals("{\"value\":\"a\"}", jsonb.toJson(new Wrapper<>("a"), new TestTypeToken<Wrapper<String>>() { }.getType()));
        }
    }

    @Test
    public void wildcardDeserializerIsUsedForRootValue() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withDeserializers(new WildcardDeserializer()))) {
            assertEquals("deserializer:a", jsonb.fromJson("\"a\"", Wrapper.class).value);
            Wrapper<String> typed = jsonb.fromJson("\"a\"", new TestTypeToken<Wrapper<String>>() { }.getType());
            assertEquals("deserializer:a", typed.value);
        }
    }

    @Test
    public void wildcardAdapterIsUsedForRootValue() throws Exception {
        try (Jsonb jsonb = JsonbBuilder.create(new JsonbConfig().withAdapters(new WildcardAdapter()))) {
            assertEquals("\"adapter:a\"", jsonb.toJson(new Wrapper<>("a")));
            assertEquals("adapter:a", jsonb.fromJson("\"a\"", Wrapper.class).value);
        }
    }
}
