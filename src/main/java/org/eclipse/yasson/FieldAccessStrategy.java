/*
 * Copyright (c) 2017, 2020 Oracle and/or its affiliates. All rights reserved.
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

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import jakarta.json.bind.config.PropertyVisibilityStrategy;

/**
 * <p>Strategy that can be used to force always using fields instead of getters setters for getting / setting value.</p>
 * 
 * <p>Suggested approach is to use default visibility strategy, which will use public getters / setters, or field
 * if it is public.</p>
 *
 * <p>Please consider, that forcing accessing fields will in most cases (when field is not public)
 * result in calling {@link Field#setAccessible(boolean)} to break into clients code.
 *
 * <p>If the client code is loaded as a JPMS (Java Platform Module System) named module, the package containing the
 * class must be opened to Yasson, otherwise a {@link jakarta.json.bind.JsonbException} is thrown when the
 * class is first processed. Either add {@code opens <package> to org.eclipse.yasson;} to the client
 * {@code module-info.java}, or run with {@code --add-opens <module>/<package>=org.eclipse.yasson}
 * ({@code ALL-UNNAMED} when Yasson is on the classpath).
 * 
 * <p>JDK and third-party types should not be opened; use an adapter, a serializer or
 * {@link jakarta.json.bind.annotation.JsonbTransient} for those instead.</p>
 *
 * <p>Example usage:</p>
 * {@snippet lang = "java" :
 * public class Person {
 *     private String name;
 *     private int age;
 *
 *     // No getters or setters are required, fields are accessed directly.
 * }
 *
 * JsonbConfig config = new JsonbConfig()
 *         .withPropertyVisibilityStrategy(new FieldAccessStrategy());
 * try (Jsonb jsonb = JsonbBuilder.create(config)) {
 *     Person person = new Person();
 *     // ... set fields
 *     String json = jsonb.toJson(person);              // {"age":30,"name":"Alice"}
 *     Person parsed = jsonb.fromJson(json, Person.class);
 * }
 * }
 */
public class FieldAccessStrategy implements PropertyVisibilityStrategy {

    /**
     * Creates a new {@code FieldAccessStrategy}.
     */
    public FieldAccessStrategy() {
    }

    @Override
    public boolean isVisible(Field field) {
        return true;
    }

    @Override
    public boolean isVisible(Method method) {
        return false;
    }
}
