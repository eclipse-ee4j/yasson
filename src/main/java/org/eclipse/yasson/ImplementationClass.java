/*
 * Copyright (c) 2017, 2020 Oracle and/or its affiliates. All rights reserved.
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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Specifies the concrete class that Yasson should instantiate when deserializing a
 * field or property whose declared type is an interface.
 *
 * <p>JSON-B cannot instantiate an interface on its own. Annotating a field, getter or setter
 * with {@code @ImplementationClass} tells Yasson which implementation to create instead.
 * The annotation only affects deserialization; serialization is unchanged.</p>
 *
 * <p>The implementation class is resolved in the following order:</p>
 * <ol>
 *     <li>The {@code @ImplementationClass} annotation on the field or property.</li>
 *     <li>The mapping supplied through
 *     {@link YassonConfig#withUserTypeMapping(java.util.Map)}, which applies to every use of
 *     the interface.</li>
 * </ol>
 *
 * <p>The annotation is only considered when the declared type of the member is an interface.
 * The implementation class must be assignable to that interface; otherwise a
 * {@link jakarta.json.bind.JsonbException} is thrown during deserialization.</p>
 *
 * <p>Example usage:</p>
 * {@snippet lang = "java" :
 * public interface Animal {
 *     String getName();
 * }
 *
 * public class Dog implements Animal {
 *     private String name;
 *
 *     public String getName() { return name; }
 *     public void setName(String name) { this.name = name; }
 * }
 *
 * public class Owner {
 *     // Without the annotation Yasson could not instantiate Animal.
 *     @ImplementationClass(Dog.class)
 *     private Animal pet;
 *
 *     public Animal getPet() { return pet; }
 *     public void setPet(Animal pet) { this.pet = pet; }
 * }
 *
 * try (Jsonb jsonb = JsonbBuilder.create()) {
 *     Owner owner = jsonb.fromJson("{\"pet\":{\"name\":\"Rex\"}}", Owner.class);
 *     // owner.getPet() is an instance of Dog
 * }
 * }
 *
 * <p><strong>Prefer {@link jakarta.json.bind.annotation.JsonbTypeInfo} for fully-functional polymorphism.</strong>
 * {@code @ImplementationClass} always selects one fixed class for a given member, so it cannot
 * represent several implementations of the same interface. The standard Jakarta JSON Binding way to handle
 * polymorphic types is to annotate the interface with
 * {@link jakarta.json.bind.annotation.JsonbTypeInfo} and list the permitted implementations with
 * {@link jakarta.json.bind.annotation.JsonbSubtype}. A type discriminator (by default the
 * {@code @type} key) is written during serialization and used to choose the implementation during
 * deserialization, so the round trip is symmetrical and no per-member annotation is needed.</p>
 *
 * <p>The same {@code Animal} and {@code Dog} types using {@code @JsonbTypeInfo}:</p>
 * {@snippet lang = "java" :
 * @JsonbTypeInfo({
 *     @JsonbSubtype(alias = "dog", type = Dog.class)
 *     ... other implmentations of Animal
 * })
 * public interface Animal {
 *     String getName();
 * }
 *
 * public class Dog implements Animal {
 *     private String name;
 *
 *     public String getName() { return name; }
 *     public void setName(String name) { this.name = name; }
 * }
 *
 * public class Owner {
 *     // No @ImplementationClass needed, the implementation is chosen from the JSON.
 *     private Animal pet;
 *
 *     public Animal getPet() { return pet; }
 *     public void setPet(Animal pet) { this.pet = pet; }
 * }
 *
 * try (Jsonb jsonb = JsonbBuilder.create()) {
 *     Owner owner = jsonb.fromJson("{\"pet\":{\"@type\":\"dog\",\"name\":\"Rex\"}}", Owner.class);
 *     // owner.getPet() is an instance of Dog
 *
 *     String json = jsonb.toJson(owner);
 *     // {"pet":{"@type":"dog","name":"Rex"}}
 * }
 * }
 *
 * @see jakarta.json.bind.annotation.JsonbTypeInfo
 * @see jakarta.json.bind.annotation.JsonbSubtype
 * @see YassonConfig#withUserTypeMapping(java.util.Map)
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD})
public @interface ImplementationClass {

    /**
     * Class, which will be used as implementation for annotated member.
     * It must implement the declared interface type of the annotated member
     * and be instantiable by Yasson (for example, have an accessible no-argument constructor).
     *
     * @return Implementation class to instantiate during deserialization.
     */
    Class<?> value();
}
