/*
 * Copyright (c) 2016, 2022 Oracle and/or its affiliates. All rights reserved.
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

package org.eclipse.yasson.internal;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.util.LinkedList;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.adapter.JsonbAdapter;
import jakarta.json.bind.annotation.JsonbTypeSerializer;
import jakarta.json.bind.serializer.JsonbDeserializer;
import jakarta.json.bind.serializer.JsonbSerializer;

import org.eclipse.yasson.internal.components.AbstractComponentBinding;
import org.eclipse.yasson.internal.components.AdapterBinding;
import org.eclipse.yasson.internal.components.ComponentBindings;
import org.eclipse.yasson.internal.components.DeserializerBinding;
import org.eclipse.yasson.internal.components.SerializerBinding;
import org.eclipse.yasson.internal.model.customization.ComponentBoundCustomization;

/**
 * Searches for a registered components or Serializer for a given type.
 */
public class ComponentMatcher {

    private final JsonbContext jsonbContext;

    /**
     * Flag for searching for generic serializers and adapters in runtime.
     */
    private volatile boolean genericComponents;

    private final ConcurrentMap<Type, ComponentBindings> userComponents;

    /**
     * Create component matcher.
     *
     * @param context mandatory
     */
    ComponentMatcher(JsonbContext context) {
        Objects.requireNonNull(context);
        this.jsonbContext = context;
        userComponents = new ConcurrentHashMap<>();
        init();
    }

    /**
     * Called during context creation, introspecting user components provided with JsonbConfig.
     */
    void init() {
        final JsonbSerializer<?>[] serializers = (JsonbSerializer<?>[]) jsonbContext.getConfig()
                .getProperty(JsonbConfig.SERIALIZERS).orElseGet(() -> new JsonbSerializer<?>[] {});
        for (JsonbSerializer<?> serializer : serializers) {
            SerializerBinding<?> serializerBinding = introspectSerializerBinding(serializer.getClass(), serializer);
            addSerializer(serializerBinding.getBindingType(), serializerBinding);
        }
        final JsonbDeserializer<?>[] deserializers = (JsonbDeserializer<?>[]) jsonbContext.getConfig()
                .getProperty(JsonbConfig.DESERIALIZERS).orElseGet(() -> new JsonbDeserializer<?>[] {});
        for (JsonbDeserializer<?> deserializer : deserializers) {
            DeserializerBinding<?> deserializerBinding = introspectDeserializerBinding(deserializer.getClass(), deserializer);
            addDeserializer(deserializerBinding.getBindingType(), deserializerBinding);
        }

        final JsonbAdapter<?, ?>[] adapters = (JsonbAdapter<?, ?>[]) jsonbContext.getConfig().getProperty(JsonbConfig.ADAPTERS)
                .orElseGet(() -> new JsonbAdapter<?, ?>[] {});
        for (JsonbAdapter<?, ?> adapter : adapters) {
            AdapterBinding adapterBinding = introspectAdapterBinding(adapter.getClass(), adapter);
            addAdapter(adapterBinding.getBindingType(), adapterBinding);
        }
    }

    private ComponentBindings getBindingInfo(Type type) {
        return userComponents
                .compute(type, (type1, bindingInfo) -> bindingInfo != null ? bindingInfo : new ComponentBindings(type1));
    }

    private void addSerializer(Type bindingType, SerializerBinding<?> serializer) {
        userComponents.computeIfPresent(bindingType, (type, bindings) -> {
            if (bindings.getSerializer() != null) {
                return bindings;
            }
            registerGeneric(bindingType);
            return new ComponentBindings(bindingType, serializer, bindings.getDeserializer(), bindings.getAdapterInfo());
        });
    }

    private void addDeserializer(Type bindingType, DeserializerBinding<?> deserializer) {
        userComponents.computeIfPresent(bindingType, (type, bindings) -> {
            if (bindings.getDeserializer() != null) {
                return bindings;
            }
            registerGeneric(bindingType);
            return new ComponentBindings(bindingType, bindings.getSerializer(), deserializer, bindings.getAdapterInfo());
        });
    }

    private void addAdapter(Type bindingType, AdapterBinding adapter) {
        userComponents.computeIfPresent(bindingType, (type, bindings) -> {
            if (bindings.getAdapterInfo() != null) {
                return bindings;
            }
            registerGeneric(bindingType);
            return new ComponentBindings(bindingType, bindings.getSerializer(), bindings.getDeserializer(), adapter);
        });
    }

    /**
     * If type is not parametrized runtime component resolution doesn't has to happen.
     *
     * @param bindingType component binding type
     */
    private void registerGeneric(Type bindingType) {
        if (bindingType instanceof ParameterizedType && !genericComponents) {
            genericComponents = true;
        }
    }

    /**
     * Lookup serializer binding for a given property runtime type.
     *
     * @param propertyRuntimeType runtime type of a property
     * @param customization       with component info
     * @return serializer optional
     */
    public Optional<SerializerBinding<?>> getSerializerBinding(Type propertyRuntimeType,
                                                               ComponentBoundCustomization customization) {

        if (customization == null || customization.getSerializerBinding() == null) {
            return searchComponentBinding(propertyRuntimeType, ComponentBindings::getSerializer, this::getAnnotationBasedSerializer);
        }
        final SerializerBinding<?> binding = customization.getSerializerBinding();

        // If the binding type exactly matches the runtime type, use it (optimization)
        if (binding.getBindingType().equals(propertyRuntimeType)) {
            return Optional.of(binding);
        }

        // Special handling for Object type: search for more specific serializers based on runtime type
        // This allows annotation-based or config-based serializers on concrete types to be found
        // when the property is declared as Object but has a specific runtime type
        if (Object.class.equals(binding.getBindingType())) {
            final Optional<SerializerBinding<?>> moreSpecific = searchComponentBinding(propertyRuntimeType,
                ComponentBindings::getSerializer, this::getAnnotationBasedSerializer);
            if (moreSpecific.isPresent()) {
                return moreSpecific;
            }
        }

        // Use the customization binding (user explicitly configured it for this property)
        return Optional.of(binding);
    }

    /**
     * Lookup deserializer binding for a given property runtime type.
     *
     * @param propertyRuntimeType runtime type of a property
     * @param customization       customization with component info
     * @return serializer optional
     */
    public Optional<DeserializerBinding<?>> getDeserializerBinding(Type propertyRuntimeType,
                                                                   ComponentBoundCustomization customization) {
        if (customization == null || customization.getDeserializerBinding() == null) {
            return searchComponentBinding(propertyRuntimeType, ComponentBindings::getDeserializer);
        }
        return Optional.of(customization.getDeserializerBinding());
    }

    /**
     * Get components from property model (if declared by annotation and runtime type matches),
     * or return components searched by runtime type.
     *
     * @param propertyRuntimeType runtime type not null
     * @param customization       customization with component info
     * @return components info if present
     */
    public Optional<AdapterBinding> getSerializeAdapterBinding(Type propertyRuntimeType,
                                                               ComponentBoundCustomization customization) {
        if (customization == null || customization.getSerializeAdapterBinding() == null) {
            return searchComponentBinding(propertyRuntimeType, ComponentBindings::getAdapterInfo);
        }
        // Check if the customization's adapter binding matches the runtime type
        AdapterBinding binding = customization.getSerializeAdapterBinding();
        if (matches(propertyRuntimeType, binding.getBindingType())) {
            return Optional.of(binding);
        }
        // The annotation-based adapter doesn't match the runtime type,
        // fall through to search for a better match based on runtime type
        return searchComponentBinding(propertyRuntimeType, ComponentBindings::getAdapterInfo);
    }

    /**
     * Get components from property model (if declared by annotation and runtime type matches),
     * or return components searched by runtime type.
     *
     * @param propertyRuntimeType runtime type not null
     * @param customization       customization with component info
     * @return components info if present
     */
    public Optional<AdapterBinding> getDeserializeAdapterBinding(Type propertyRuntimeType,
                                                                 ComponentBoundCustomization customization) {
        if (customization == null || customization.getDeserializeAdapterBinding() == null) {
            return searchComponentBinding(propertyRuntimeType, ComponentBindings::getAdapterInfo);
        }
        return Optional.of(customization.getDeserializeAdapterBinding());
    }

    /**
     * Search for a component binding for the given runtime type.
     *
     * @param runtimeType         The runtime type to find a component for
     * @param supplier            Function to extract the desired component from ComponentBindings
     * @param annotationDiscovery Optional function for runtime annotation discovery (null if not applicable)
     * @param <T>                 The type of component binding to search for
     * @return Optional containing the component binding if found
     */
    private <T extends AbstractComponentBinding> Optional<T> searchComponentBinding(
            Type runtimeType,
            Function<ComponentBindings, T> supplier,
            Function<Class<?>, Optional<T>> annotationDiscovery) {
        // First check if there is an exact match
        ComponentBindings binding = userComponents.get(runtimeType);
        if (binding != null) {
            Optional<T> match = getMatchingBinding(runtimeType, binding, supplier);
            if (match.isPresent()) {
               return match;
            }
        }
        
        Optional<Class<?>> runtimeClass = ReflectionUtils.getOptionalRawType(runtimeType);
        if (runtimeClass.isPresent()) {
            // A component bound to the raw class also applies to a parameterized type of that class
            if (runtimeType instanceof ParameterizedType) {
                ComponentBindings rawBinding = userComponents.get(runtimeClass.get());
                if (rawBinding != null) {
                    Optional<T> match = getMatchingBinding(runtimeType, rawBinding, supplier);
                    if (match.isPresent()) {
                        return match;
                    }
                }
            }

            // Check for annotation-based component on the runtime type itself
            // Currently only used for @JsonbTypeSerializer during serialization
            if (annotationDiscovery != null) {
                Optional<T> annotationBased = annotationDiscovery.apply(runtimeClass.get());
                if (annotationBased.isPresent()) {
                    return annotationBased;
                }
            }

            // Check if any interfaces have a match
            for (Class<?> ifc : runtimeClass.get().getInterfaces()) {
                ComponentBindings ifcBinding = userComponents.get(ifc);
                if (ifcBinding != null) {
                  Optional<T> match = getMatchingBinding(ifc, ifcBinding, supplier);
                  if (match.isPresent()) {
                      return match;
                  }
                }
            }
            
            // check if the superclass has a match
            Class<?> superClass = runtimeClass.get().getSuperclass();
            if (superClass != null && superClass != Object.class) {
                Optional<T> superBinding = searchComponentBinding(superClass, supplier, annotationDiscovery);
                if (superBinding.isPresent()) {
                    return superBinding;
                }
            }
        }
        
        return Optional.empty();
    }

    // Convenience overload for components without annotation discovery (deserializers, adapters)
    private <T extends AbstractComponentBinding> Optional<T> searchComponentBinding(
            final Type runtimeType,
            final Function<ComponentBindings, T> supplier) {
        return searchComponentBinding(runtimeType, supplier, null);
    }

    /**
     * Discovers and caches a serializer defined by @JsonbTypeSerializer annotation on a runtime type.
     *
     * <p>This method performs <strong>runtime</strong> annotation discovery during serialization,
     * which is distinct from the build-time annotation introspection performed by AnnotationIntrospector.
     * It is invoked when serializing a property where the runtime type is more specific than the
     * declared type (e.g., a property declared as {@code Object} containing an instance of a class
     * annotated with @JsonbTypeSerializer).</p>
     *
     * <p>Note: Only @JsonbTypeSerializer is checked, not @JsonbTypeAdapter or @JsonbTypeDeserializer,
     * because:</p>
     * <ul>
     *   <li>Serializers are unidirectional (serialization only), so runtime discovery is complete</li>
     *   <li>Deserializers don't apply - we lack runtime type information during deserialization</li>
     *   <li>Adapters are bidirectional - discovering them only at runtime during serialization
     *       would be incomplete since they couldn't be discovered during deserialization</li>
     * </ul>
     *
     * @param clazz The runtime class to check for @JsonbTypeSerializer annotation
     * @return SerializerBinding if annotation is present and successfully introspected, empty otherwise
     */
    private Optional<SerializerBinding<?>> getAnnotationBasedSerializer(final Class<?> clazz) {
        // Check if the class has a @JsonbTypeSerializer annotation
        final JsonbTypeSerializer annotation = clazz.getAnnotation(JsonbTypeSerializer.class);
        if (annotation == null) {
            return Optional.empty();
        }

        // Thread-safe get-or-create using compute
       final SerializerBinding<?> binding = userComponents.compute(clazz, (type, bindings) -> {
            // If already cached, return as-is
            if (bindings != null && bindings.getSerializer() != null) {
                return bindings;
            }

            // Create new serializer binding
            final Class<? extends JsonbSerializer> serializerClass = annotation.value();
            final JsonbSerializer<?> serializer = jsonbContext.getComponentInstanceCreator().getOrCreateComponent(serializerClass);
            final SerializerBinding<?> newBinding = new SerializerBinding<>(clazz, serializer);

            // Create or update ComponentBindings
            if (bindings == null) {
                return new ComponentBindings(clazz, newBinding, null, null);
            }
            return new ComponentBindings(clazz, newBinding, bindings.getDeserializer(), bindings.getAdapterInfo());
        }).getSerializer();

        return Optional.ofNullable(binding);
    }

    private <T> Optional<T> getMatchingBinding(Type runtimeType, ComponentBindings binding, Function<ComponentBindings, T> supplier) {
        final T component = supplier.apply(binding);
        if (component != null && matches(runtimeType, binding.getBindingType())) {
            return Optional.of(component);
        }
        return Optional.empty();
    }

    private boolean matches(Type runtimeType, Type componentBindingType) {
        if (componentBindingType.equals(runtimeType)) {
            return true;
        }

        if (componentBindingType instanceof Class
                && (runtimeType instanceof Class || runtimeType instanceof ParameterizedType)) {
            return ((Class<?>) componentBindingType).isAssignableFrom(ReflectionUtils.getRawType(runtimeType));
        }

        //don't try to runtime generic scan if not needed
        if (!genericComponents) {
            return false;
        }

        return runtimeType instanceof ParameterizedType && componentBindingType instanceof ParameterizedType
                && ReflectionUtils.getRawType(componentBindingType).isAssignableFrom(ReflectionUtils.getRawType(runtimeType))
                && matchTypeArguments((ParameterizedType) runtimeType, (ParameterizedType) componentBindingType);
    }

    /**
     * If runtimeType to adapt is a ParametrizedType, check all type args to match against components args.
     */
    private boolean matchTypeArguments(ParameterizedType requiredType, ParameterizedType componentBound) {
        final Type[] requiredTypeArguments = requiredType.getActualTypeArguments();
        final Type[] adapterBoundTypeArguments = componentBound.getActualTypeArguments();
        if (requiredTypeArguments.length != adapterBoundTypeArguments.length) {
            return false;
        }
        for (int i = 0; i < requiredTypeArguments.length; i++) {
            Type adapterTypeArgument = adapterBoundTypeArguments[i];
            if (!requiredTypeArguments[i].equals(adapterTypeArgument)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Introspect components generic information and put resolved types into metadata wrapper.
     *
     * @param adapterClass class of an components
     * @param instance     components instance
     * @return introspected info with resolved typevar types.
     */
    AdapterBinding introspectAdapterBinding(Class<? extends JsonbAdapter> adapterClass, JsonbAdapter instance) {
        final ParameterizedType adapterRuntimeType = ReflectionUtils.findParameterizedType(adapterClass, JsonbAdapter.class);
        final Type[] adapterTypeArguments = adapterRuntimeType.getActualTypeArguments();
        Type adaptFromType = bindingType(resolveTypeArg(adapterTypeArguments[0], adapterClass));
        Type adaptToType = resolveTypeArg(adapterTypeArguments[1], adapterClass);
        final ComponentBindings componentBindings = getBindingInfo(adaptFromType);
        if (componentBindings.getAdapterInfo() != null && componentBindings.getAdapterInfo().getAdapter().getClass()
                .equals(adapterClass)) {
            return componentBindings.getAdapterInfo();
        }
        JsonbAdapter newAdapter = instance != null
                ? instance
                : jsonbContext.getComponentInstanceCreator().getOrCreateComponent(adapterClass);
        return new AdapterBinding(adaptFromType, adaptToType, newAdapter);
    }

    /**
     * If an instance of deserializerClass is present in context and is bound for same type, return that instance.
     * Otherwise create new instance and set it to context.
     *
     * @param deserializerClass class of deserializer
     * @param instance          instance to use if not cached already
     * @return wrapper used in property models
     */
    @SuppressWarnings("unchecked")
    DeserializerBinding introspectDeserializerBinding(Class<? extends JsonbDeserializer> deserializerClass,
                                                      JsonbDeserializer instance) {
        final ParameterizedType deserializerRuntimeType = ReflectionUtils
                .findParameterizedType(deserializerClass, JsonbDeserializer.class);
        Type deserializerBindingType = bindingType(resolveTypeArg(deserializerRuntimeType.getActualTypeArguments()[0],
                                                                  deserializerClass));
        final ComponentBindings componentBindings = getBindingInfo(deserializerBindingType);
        if (componentBindings.getDeserializer() != null && componentBindings.getDeserializer().getJsonbDeserializer().getClass()
                .equals(deserializerClass)) {
            return componentBindings.getDeserializer();
        } else {
            JsonbDeserializer deserializer = instance != null ? instance : jsonbContext.getComponentInstanceCreator()
                    .getOrCreateComponent(deserializerClass);
            return new DeserializerBinding(deserializerBindingType, deserializer);
        }
    }

    /**
     * If an instance of serializerClass is present in context and is bound for same type, return that instance.
     * Otherwise create new instance and set it to context.
     *
     * @param serializerClass class of deserializer
     * @param instance        instance to use if not cached
     * @return wrapper used in property models
     */
    @SuppressWarnings("unchecked")
    SerializerBinding introspectSerializerBinding(Class<? extends JsonbSerializer> serializerClass, JsonbSerializer instance) {
        final ParameterizedType serializerRuntimeType = ReflectionUtils
                .findParameterizedType(serializerClass, JsonbSerializer.class);
        Type serBindingType = bindingType(resolveTypeArg(serializerRuntimeType.getActualTypeArguments()[0], serializerClass));
        final ComponentBindings componentBindings = getBindingInfo(serBindingType);
        if (componentBindings.getSerializer() != null
                && componentBindings.getSerializer().getJsonbSerializer().getClass().equals(serializerClass)) {
            return componentBindings.getSerializer();
        } else {
            JsonbSerializer serializer = instance != null ? instance : jsonbContext.getComponentInstanceCreator()
                    .getOrCreateComponent(serializerClass);
            return new SerializerBinding(serBindingType, serializer);
        }

    }

    /**
     * Get the type a component is bound to. A component for a parameterized type with only unbounded wildcards,
     * such as {@code Foo<?>}, is bound to the raw class {@code Foo}, because it applies to all instances of {@code Foo}.
     *
     * @param type resolved type argument of the component
     * @return type the component is bound to
     */
    private static Type bindingType(Type type) {
        if (!(type instanceof ParameterizedType)) {
            return type;
        }
        ParameterizedType parameterizedType = (ParameterizedType) type;
        for (Type typeArgument : parameterizedType.getActualTypeArguments()) {
            if (!(typeArgument instanceof WildcardType wildcard)) {
                return type;
            }
            Type[] upperBounds = wildcard.getUpperBounds();
            if (wildcard.getLowerBounds().length > 0
                    || upperBounds.length == 0
                    || !Object.class.equals(upperBounds[0])) {
                return type;
            }
        }
        return parameterizedType.getRawType();
    }

    private Type resolveTypeArg(Type adapterTypeArg, Type adapterType) {
        if (adapterTypeArg instanceof ParameterizedType) {
            return ReflectionUtils.resolveTypeArguments((ParameterizedType) adapterTypeArg, adapterType);
        } else if (adapterTypeArg instanceof TypeVariable) {
            LinkedList<Type> chain = new LinkedList<>();
            chain.add(adapterType);
            return ReflectionUtils.resolveItemVariableType(chain, (TypeVariable<?>) adapterTypeArg, true);
        } else {
            return adapterTypeArg;
        }
    }

}
