/*
 * Copyright (c) 2016, 2020 Oracle and/or its affiliates. All rights reserved.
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

package org.eclipse.yasson.spi;

import java.io.Closeable;

/**
 * Service Provider Interface (SPI) for creating and managing instances of JSON binding component classes such as
 * {@link jakarta.json.bind.adapter.JsonbAdapter}, {@link jakarta.json.bind.serializer.JsonbSerializer},
 * and {@link jakarta.json.bind.serializer.JsonbDeserializer}.
 *
 * <p>When JSON binding annotations (such as {@link jakarta.json.bind.annotation.JsonbTypeAdapter},
 * {@link jakarta.json.bind.annotation.JsonbTypeSerializer}, or {@link jakarta.json.bind.annotation.JsonbTypeDeserializer})
 * specify a component by its class, Yasson delegates component instantiation to an implementation of this interface.
 * This SPI allows integration with Dependency Injection (DI) containers (such as CDI, Spring, or Guice) to support
 * constructor injection, field injection, and lifecycle callbacks within custom JSON binding adapters and serializers.</p>
 *
 * <p><b>Service Discovery and Priority:</b></p>
 * <p>Yasson discovers implementations of this interface using {@link java.util.ServiceLoader}. If multiple
 * service providers are found on the classpath or module path, the provider with the highest priority
 * (as returned by {@link #getPriority()}) is selected.</p>
 *
 * <p>If no custom {@code JsonbComponentInstanceCreator} service provider is registered, Yasson uses its default resolution strategy:</p>
 * <ol>
 *     <li>If a CDI container or {@code BeanManager} is available in the runtime environment (via CDI SPI or JNDI lookup),
 *         CDI is used to instantiate components and inject their dependencies.</li>
 *     <li>Otherwise, components are created reflectively using their public no-argument default constructor.</li>
 * </ol>
 *
 * <p><b>Lifecycle Management:</b></p>
 * <p>Because this interface extends {@link Closeable}, Yasson automatically invokes {@link #close()} when the
 * enclosing {@link jakarta.json.bind.Jsonb} instance is closed. Implementations can override {@link #close()}
 * to clean up cached instances, release CreationalContexts, or dispose of DI-managed beans.</p>
 *
 * <p><b>Example Implementation:</b></p>
 * 
 * {@snippet lang = "java" :
 * public class CustomComponentInstanceCreator implements JsonbComponentInstanceCreator {
 *
 *     private final Map<Class<?>, Object> componentCache = new ConcurrentHashMap<>();
 *
 *     @Override
 *     @SuppressWarnings("unchecked")
 *     public <T> T getOrCreateComponent(Class<T> componentClass) {
 *         return (T) componentCache.computeIfAbsent(componentClass, clazz -> {
 *             try {
 *                 // Create instance or resolve from a DI container (e.g., Spring ApplicationContext)
 *                 return clazz.getDeclaredConstructor().newInstance();
 *             } catch (Exception e) {
 *                 throw new JsonbException("Failed to instantiate component: " + clazz.getName(), e);
 *             }
 *         });
 *     }
 *
 *     @Override
 *     public int getPriority() {
 *         return 100; // Takes precedence over default priority (0)
 *     }
 *
 *     @Override
 *     public void close() throws IOException {
 *         componentCache.clear();
 *     }
 * }
 * }
 *
 * <p><b>Service Registration:</b></p>
 * <p>To register a custom provider, declare it as a service provider using either:</p>
 * <ul>
 *     <li>A provider-configuration file at {@code META-INF/services/org.eclipse.yasson.spi.JsonbComponentInstanceCreator}
 *         containing the fully qualified class name of the implementation.</li>
 *     <li>A {@code provides} directive in {@code module-info.java} for modular applications:
 *         <pre>{@code
 * provides org.eclipse.yasson.spi.JsonbComponentInstanceCreator
 *     with com.example.CustomComponentInstanceCreator;
 *         }</pre>
 *     </li>
 * </ul>
 *
 * @see jakarta.json.bind.adapter.JsonbAdapter
 * @see jakarta.json.bind.serializer.JsonbSerializer
 * @see jakarta.json.bind.serializer.JsonbDeserializer
 * @see java.util.ServiceLoader
 */
public interface JsonbComponentInstanceCreator extends Closeable {

    /**
     * Default component priority ({@value #DEFAULT_PRIORITY}).
     */
    int DEFAULT_PRIORITY = 0;

    /**
     * Returns an instance of the requested JSON binding component class.
     *
     * <p>Depending on the implementation, this method may return a newly created instance,
     * a shared/cached instance, or a managed bean resolved from a dependency injection container.</p>
     *
     * @param <T>            the JSON binding component type
     * @param componentClass the class of the component to create or retrieve; must not be {@code null}
     * @return an instance of the component class
     * @throws jakarta.json.bind.JsonbException if an error occurs while creating or obtaining the component instance
     */
    <T> T getOrCreateComponent(Class<T> componentClass);

    /**
     * Returns the priority of this component instance creator.
     *
     * <p>When multiple {@code JsonbComponentInstanceCreator} implementations are discovered via
     * {@link java.util.ServiceLoader}, the implementation with the highest priority value is selected.</p>
     *
     * @return the priority of this component instance creator; defaults to {@link #DEFAULT_PRIORITY}
     */
    default int getPriority() {
        return DEFAULT_PRIORITY;
    }
}
