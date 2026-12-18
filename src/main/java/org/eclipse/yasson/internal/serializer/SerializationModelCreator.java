/*
 * Copyright (c) 2021, 2023 Oracle and/or its affiliates. All rights reserved.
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

package org.eclipse.yasson.internal.serializer;

import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.json.bind.JsonbException;
import jakarta.json.bind.annotation.JsonbTypeAdapter;

import org.eclipse.yasson.internal.ComponentMatcher;
import org.eclipse.yasson.internal.JsonbContext;
import org.eclipse.yasson.internal.ReflectionUtils;
import org.eclipse.yasson.internal.components.AdapterBinding;
import org.eclipse.yasson.internal.components.SerializerBinding;
import org.eclipse.yasson.internal.model.ClassModel;
import org.eclipse.yasson.internal.model.PropertyModel;
import org.eclipse.yasson.internal.model.customization.ClassCustomization;
import org.eclipse.yasson.internal.model.customization.ComponentBoundCustomization;
import org.eclipse.yasson.internal.model.customization.Customization;
import org.eclipse.yasson.internal.model.customization.TypeInheritanceConfiguration;
import org.eclipse.yasson.internal.properties.MessageKeys;
import org.eclipse.yasson.internal.properties.Messages;
import org.eclipse.yasson.internal.serializer.types.ObjectTypeSerializer;
import org.eclipse.yasson.internal.serializer.types.TypeSerializers;

/**
 * Builds serializer chains for one {@link JsonbContext}. A chain describes how to write a value,
 * including how to write its property name and what to do when the value is null.
 *
 * <p>There are three ways into resolution:
 * <ul>
 * <li>{@link #serializerChain(Type, boolean, boolean)} starts with the caller's type and its class customization.</li>
 * <li>{@link #memberSerializer} resolves a property, element, or map key against its enclosing generic types.
 * A declared member such as {@code Object payload} can defer the choice of serializer.</li>
 * <li>{@link #serializerChainRuntime} completes that deferred choice when the value's class is known.</li>
 * </ul>
 *
 * <p>Start at {@link #resolve} when changing precedence. Start at {@link #structural} when adding a
 * container or bean shape. A serializer that captures a property's null policy belongs to that use
 * of the type: two properties of the same Java type can require different JSON for a null value.
 */
public class SerializationModelCreator {

    /** Complete root chains for calls with root semantics and adapter lookup enabled. */
    private final Map<Type, ModelSerializer> roots = new ConcurrentHashMap<>();

    /** Bean bodies keyed by bean type or by a snapshot of their type path. See {@link #bodyKey}. */
    private final Map<Object, ModelSerializer> beanBodies = new ConcurrentHashMap<>();

    private enum Entry { WHOLE, MEMBER }
    private enum Shape { COLLECTION, MAP, ARRAY, GENERIC_ARRAY, OPTIONAL, BEAN }

    private final JsonbContext jsonbContext;

    /**
     * Creates the resolver and its caches for the supplied binding context.
     *
     * @param jsonbContext jsonb context
     */
    public SerializationModelCreator(JsonbContext jsonbContext) {
        this.jsonbContext = jsonbContext;
    }

    /**
     * Handles null values before delegating non-null values through {@link KeyWriter}.
     *
     * @param modelSerializer serializer to be wrapped
     * @param customization   component customization
     * @param jsonbContext    jsonb context
     * @return wrapped serializer
     */
    public static ModelSerializer wrapInCommonSet(ModelSerializer modelSerializer,
                                                  Customization customization,
                                                  JsonbContext jsonbContext) {
        KeyWriter serializer = new KeyWriter(modelSerializer);
        return new NullSerializer(serializer, customization, jsonbContext);
    }

    /**
     * Resolves a type starting with fresh ancestry. A complete root request can reuse the same
     * serializer on subsequent calls within this binding context.
     *
     * @param type               type to be serialized
     * @param rootValue          whether it is a root value
     * @param resolveRootAdapter whether an adapter may handle this type on the first resolution step
     * @return type model serializer
     */
    public ModelSerializer serializerChain(Type type, boolean rootValue, boolean resolveRootAdapter) {
        if (rootValue && resolveRootAdapter) {
            ModelSerializer existing = roots.get(type);
            if (existing != null) {
                return existing;
            }
            ModelSerializer built = wholeType(type, true, true, List.of());
            existing = roots.putIfAbsent(type, built);
            return existing == null ? built : existing;
        }
        return wholeType(type, rootValue, resolveRootAdapter, List.of());
    }

    private ModelSerializer wholeType(Type type, boolean rootValue, boolean allowAdapter, List<Type> adapters) {
        ClassCustomization customization = classCustomization(ReflectionUtils.getRawType(type));
        LinkedList<Type> chain = new LinkedList<>();
        chain.add(type);
        return resolve(Entry.WHOLE, chain, type, customization, rootValue, false, allowAdapter, adapters);
    }

    /**
     * Resolves a value encountered by {@link ObjectTypeSerializer}. If the last declared type
     * is parameterized and has the same raw class as the value, its type arguments guide
     * member resolution. An adapter targeting {@code Object} can reach this method with
     * empty ancestry. In that case the runtime type supplies the starting point.
     *
     * @param chain                 build-local copy of the declared ancestry, possibly empty
     * @param type                  type to be serialized
     * @param propertyCustomization component customization
     * @param rootValue             whether it is a root value
     * @param isKey                 whether it is a key
     * @return type model serializer
     */
    public ModelSerializer serializerChainRuntime(LinkedList<Type> chain,
                                                  Type type,
                                                  Customization propertyCustomization,
                                                  boolean rootValue,
                                                  boolean isKey) {
        if (chain.contains(type)) {
            return new CyclicReferenceSerializer(type);
        }
        Class<?> rawType = ReflectionUtils.getRawType(type);
        Customization customization = runtimeTypeCustomization(rawType, propertyCustomization);
        if (!chain.isEmpty() && ReflectionUtils.getRawType(chain.getLast()).equals(rawType)) {
            return resolve(Entry.WHOLE, chain, chain.getLast(), customization, rootValue, isKey, true, List.of());
        }
        return serializerChain(chain, type, customization, rootValue, isKey, true);
    }

    /**
     * Return the customization to create the serializer of a type only known at runtime with.
     * The given customization is the one of the declared type, for example {@link Object} for the elements of a raw
     * collection, so an adapter bound to the class of the runtime type with {@code @JsonbTypeAdapter} is taken from
     * the customization of that class when the given customization binds neither a serializer nor an adapter.
     * A serializer bound to the class with {@code @JsonbTypeSerializer} is already found by
     * {@link ComponentMatcher#getSerializerBinding}.
     *
     * @param runtimeType   runtime type of the value
     * @param customization customization of the declared type
     * @return customization to use
     */
    private Customization runtimeTypeCustomization(Class<?> runtimeType, Customization customization) {
        ComponentBoundCustomization declared = (ComponentBoundCustomization) customization;
        if (declared != null
                && (declared.getSerializerBinding() != null || declared.getSerializeAdapterBinding() != null)) {
            return customization;
        }
        if (!runtimeType.isAnnotationPresent(JsonbTypeAdapter.class)) {
            return customization;
        }
        ClassCustomization classCustomization = classCustomization(runtimeType);
        return classCustomization.getSerializeAdapterBinding() != null ? classCustomization : customization;
    }

    private ModelSerializer serializerChain(LinkedList<Type> chain,
                                            Type type,
                                            Customization propertyCustomization,
                                            boolean rootValue,
                                            boolean isKey,
                                            boolean resolveRootAdapter) {
        if (chain.contains(type)) {
            return new CyclicReferenceSerializer(type);
        }
        try {
            chain.add(type);
            return resolve(Entry.WHOLE, chain, type, propertyCustomization, rootValue, isKey, resolveRootAdapter, List.of());
        } finally {
            chain.removeLast();
        }
    }

    private ClassCustomization classCustomization(Class<?> raw) {
        return jsonbContext.getMappingContext().getClassCustomization(raw);
    }

    /**
     * Selects the first applicable handler: user serializer, permitted adapter, built-in serializer,
     * then structural serialization. {@link ComponentMatcher} chooses among bindings within a category.
     * An {@code Object} member can use the dynamic built-in to discover its runtime class. Whole-type
     * resolution skips that built-in for {@code Object} so dispatch can terminate.
     *
     * @param entry whether the type is being resolved as a whole value or as a declared member
     * @param chain generic and recursive type ancestry for this build
     * @param type type to resolve, including any available type arguments
     * @param customization settings applicable at this use of the type
     * @param root whether root-value restrictions such as strict I-JSON apply
     * @param key whether the result writes a map key
     * @param allowAdapter whether adapter selection is enabled at this step
     * @param adapters source types already expanded in the current sequence of declared adapter targets
     * @return serializer for this use of the type
     */
    private ModelSerializer resolve(Entry entry, LinkedList<Type> chain, Type type, Customization customization,
                                    boolean root, boolean key, boolean allowAdapter, List<Type> adapters) {
        Class<?> raw = ReflectionUtils.getRawType(type);
        ComponentBoundCustomization bindings = (ComponentBoundCustomization) customization;
        Optional<ModelSerializer> user = userSerializer(type, bindings);
        if (user.isPresent()) {
            return user.get();
        }
        if (allowAdapter) {
            Optional<AdapterBinding> binding = adapterBinding(type, bindings);
            if (binding.isPresent()) {
                return adapted(entry, type, customization, root, adapters, binding.get());
            }
        }
        if (entry == Entry.MEMBER || raw != Object.class) {
            ModelSerializer builtin = TypeSerializers.getTypeSerializer(chain, raw, customization, jsonbContext, key);
            if (builtin != null) {
                if (root && jsonbContext.getConfigProperties().isStrictIJson()) {
                    throw new JsonbException(Messages.getMessage(MessageKeys.IJSON_ENABLED_SINGLE_VALUE));
                }
                return !key && builtin instanceof ObjectTypeSerializer
                        ? new NullSerializer(builtin, customization, jsonbContext)
                        : builtin;
            }
        }
        if (entry == Entry.MEMBER) {
            if (Modifier.isFinal(raw.getModifiers()) || Collection.class.isAssignableFrom(raw) || Map.class.isAssignableFrom(raw)) {
                if (chain.contains(type)) {
                    return key
                            ? new CyclicReferenceSerializer(type)
                            : new NullSerializer(new CyclicReferenceSerializer(type), customization, jsonbContext);
                }
                chain.add(type);
                try {
                    return structural(chain, type, raw, customization, key);
                } finally {
                    chain.removeLast();
                }
            }
            return dynamicMember(chain, type, raw, customization, key);
        }
        return structural(chain, type, raw, customization, key);
    }

    /**
     * Builds the delegate for an adapter's declared target. A built-in target supplies its delegate
     * directly. For other targets, follow the conversion with fresh generic ancestry and carry the
     * adapter source types forward. Revisiting a source in that sequence (for example,
     * {@code A -> B -> C -> A}) raises {@link JsonbException}. A same-type conversion disables
     * adapter lookup for the target step so the converted value can use its ordinary representation.
     *
     * <p>A target declared as {@code Object} delegates to runtime dispatch. The declared-target path
     * only describes conversions followed while building the chain.
     *
     * <p>FIXME: cycles that pass through an {@code Object} target are not detected here, because the
     * next adapter is only chosen from the runtime class at write time. If the adapter returns the same
     * instance, {@link RecursionChecker} throws {@link JsonbException}. If it returns a new instance
     * each time (for example {@code A -> Object} returning a new {@code A}, or {@code A -> B} followed
     * by {@code B -> Object} returning a new {@code A}), nothing stops the recursion and serialization
     * fails with {@link StackOverflowError}.
     */
    private ModelSerializer adapted(Entry entry, Type type, Customization customization, boolean root,
                                    List<Type> adapters, AdapterBinding binding) {
        Type target = binding.getToType();
        ModelSerializer delegate = TypeSerializers.getTypeSerializer(ReflectionUtils.getRawType(target), customization, jsonbContext);
        if (delegate == null) {
            if (adapters.contains(type)) {
                throw new JsonbException(Messages.getMessage(MessageKeys.CYCLIC_ADAPTER, adapters, type));
            }
            List<Type> next = new ArrayList<>(adapters);
            next.add(type);
            delegate = wholeType(target, root, !type.equals(target), next);
        }
        ModelSerializer adapted = new AdapterSerializer(binding, delegate);
        return new NullSerializer(entry == Entry.WHOLE ? new RecursionChecker(adapted) : adapted, customization, jsonbContext);
    }

    private static Shape shape(Type type, Class<?> raw) {
        if (Collection.class.isAssignableFrom(raw)) {
            return Shape.COLLECTION;
        }
        if (Map.class.isAssignableFrom(raw)) {
            return Shape.MAP;
        }
        if (type instanceof GenericArrayType) {
            return Shape.GENERIC_ARRAY;
        }
        if (raw.isArray()) {
            return Shape.ARRAY;
        }
        if (raw == Optional.class) {
            return Shape.OPTIONAL;
        }
        return Shape.BEAN;
    }

    private ModelSerializer structural(LinkedList<Type> chain, Type type, Class<?> raw, Customization customization, boolean key) {
        return switch (shape(type, raw)) {
        case COLLECTION -> createCollectionSerializer(chain, type, customization);
        case MAP -> createMapSerializer(chain, type, customization);
        case ARRAY -> createArraySerializer(chain, raw, customization);
        case GENERIC_ARRAY -> createGenericArraySerializer(chain, type, customization);
        case OPTIONAL -> createOptionalSerializer(chain, type, customization, key);
        case BEAN -> new NullSerializer(beanBody(chain, type, raw), customization, jsonbContext);
        };
    }

    /**
     * Obtains the serializer for the contents of a bean. {@link #structural} applies the enclosing
     * property's null handling after this lookup.
     *
     * <p>
     * Build before publishing: resolving the bean's members can re-enter this cache for a
     * different key. Concurrent builders may do duplicate work. The first completed body
     * published for the key is the one all callers reuse.
     * </p>
     */
    private ModelSerializer beanBody(LinkedList<Type> chain, Type type, Class<?> raw) {
        Object key = bodyKey(chain, type, raw);
        ModelSerializer existing = beanBodies.get(key);
        if (existing != null) {
            return existing;
        }
        ClassModel model = jsonbContext.getMappingContext().getOrCreateClassModel(raw);
        ModelSerializer built = createObjectSerializer(chain, model);
        existing = beanBodies.putIfAbsent(key, built);
        return existing == null ? built : existing;
    }

    /**
     * Returns the cache key for a bean body. A bean whose type has no unbound type variables,
     * and which cannot see an enclosing class's type variables, resolves its members from its
     * own type, so it is keyed by that type and built once. Any other bean is keyed by a
     * snapshot of the type path, because resolving its members depends on the ancestors.
     *
     * <p>Entries are never evicted. The number of keys is bounded by the distinct types and
     * type paths reachable from the types serialized with this context.
     */
    private static Object bodyKey(LinkedList<Type> chain, Type type, Class<?> raw) {
        boolean selfContained = ReflectionUtils.isResolvedType(type)
                && (raw.getEnclosingClass() == null || Modifier.isStatic(raw.getModifiers()));
        return selfContained ? type : List.copyOf(chain);
    }

    private ModelSerializer createObjectSerializer(LinkedList<Type> chain, ClassModel classModel) {
        LinkedHashMap<String, ModelSerializer> propertySerializers = new LinkedHashMap<>();
        TypeInheritanceConfiguration typeInheritanceConfiguration = classModel.getClassCustomization().getPolymorphismConfig();
        if (typeInheritanceConfiguration != null) {
            addPolymorphismProperty(typeInheritanceConfiguration, propertySerializers, classModel);
        }
        for (PropertyModel model : classModel.getSortedProperties()) {
            if (model.isReadable()) {
                String name = model.getWriteName();
                ModelSerializer memberModel = memberSerializer(chain,
                                                               model.getPropertySerializationType(),
                                                               model.getCustomization(),
                                                               false);
                propertySerializers.put(name, new ValueGetterSerializer(model.getGetValueHandle(), memberModel));
            }
        }
        ModelSerializer objectSerializer = new ObjectSerializer(propertySerializers);
        RecursionChecker recursionChecker = new RecursionChecker(objectSerializer);
        KeyWriter keyWriter = new KeyWriter(recursionChecker);
        return new NullVisibilitySwitcher(false, keyWriter);
    }

    private void addPolymorphismProperty(TypeInheritanceConfiguration typeInheritanceConfiguration,
                                         LinkedHashMap<String, ModelSerializer> propertySerializers,
                                         ClassModel classModel) {
        Class<?> rawType = classModel.getType();
        String alias = typeInheritanceConfiguration.getAliases().get(rawType);
        ModelSerializer serializer = createPolymorphismPropertySerializer(typeInheritanceConfiguration, alias);
        if ((!typeInheritanceConfiguration.isInherited() || alias != null) && typeInheritanceConfiguration.getParentConfig() != null) {
            addParentPolymorphismProperty(typeInheritanceConfiguration.getParentConfig(), propertySerializers, classModel);
        }
        if (serializer != null) {
            propertySerializers.put(typeInheritanceConfiguration.getFieldName(), serializer);
        }
        for (PropertyModel propertyModel : classModel.getSortedProperties()) {
            if (propertySerializers.containsKey(propertyModel.getWriteName())) {
                throw new JsonbException(Messages.getMessage(MessageKeys.TYPE_INFO_KEY_CLASH,
                        typeInheritanceConfiguration.getFieldName(),
                        propertyModel.getWriteName(),
                        classModel.getType().getName()));
            }
        }
    }

    private void addParentPolymorphismProperty(TypeInheritanceConfiguration typeInheritanceConfiguration,
                                               LinkedHashMap<String, ModelSerializer> propertySerializers,
                                               ClassModel classModel) {
        Class<?> rawType = classModel.getType();
        TypeInheritanceConfiguration current = typeInheritanceConfiguration;
        LinkedHashMap<String, ModelSerializer> toBeAdded = new LinkedHashMap<>();
        while (current != null) {
            TypeInheritanceConfiguration local = current;
            String alias = local.getAliases().entrySet().stream()
                    .filter(entry -> entry.getKey().isAssignableFrom(rawType))
                    .map(Map.Entry::getValue)
                    .findFirst()
                    .orElse(null);
            if (alias != null) {
                ModelSerializer serializer = createPolymorphismPropertySerializer(local, alias);
                toBeAdded.put(current.getFieldName(), serializer);
                current = current.getParentConfig();
            }
        }
        ListIterator<Map.Entry<String, ModelSerializer>> iterator = new ArrayList<>(toBeAdded.entrySet())
                .listIterator(toBeAdded.size());
        while (iterator.hasPrevious()) {
            Map.Entry<String, ModelSerializer> entry = iterator.previous();
            propertySerializers.put(entry.getKey(), entry.getValue());
        }
    }

    private ModelSerializer createPolymorphismPropertySerializer(TypeInheritanceConfiguration configuration, String alias) {
        if (alias != null) {
            return (value, generator, context) -> generator.write(configuration.getFieldName(), alias);
        }
        return null;
    }

    private ModelSerializer createCollectionSerializer(LinkedList<Type> chain,
                                                       Type type,
                                                       Customization customization) {
        Type colType = type instanceof ParameterizedType
                ? ((ParameterizedType) type).getActualTypeArguments()[0]
                : Object.class;
        Type resolvedKey = ReflectionUtils.resolveType(chain, colType);
        Class<?> rawClass = ReflectionUtils.getRawType(resolvedKey);
        ClassCustomization memberCustomization = classCustomization(rawClass);
        ModelSerializer typeSerializer = memberSerializer(chain, colType, memberCustomization, false);
        CollectionSerializer collectionSerializer = new CollectionSerializer(typeSerializer);
        KeyWriter keyWriter = new KeyWriter(collectionSerializer);
        NullVisibilitySwitcher nullVisibilitySwitcher = new NullVisibilitySwitcher(true, keyWriter);
        return new NullSerializer(nullVisibilitySwitcher, customization, jsonbContext);
    }

    private ModelSerializer createMapSerializer(LinkedList<Type> chain, Type type, Customization propertyCustomization) {
        Type keyType = type instanceof ParameterizedType
                ? ((ParameterizedType) type).getActualTypeArguments()[0]
                : Object.class;
        Type valueType = type instanceof ParameterizedType
                ? ((ParameterizedType) type).getActualTypeArguments()[1]
                : Object.class;
        Type resolvedKey = ReflectionUtils.resolveType(chain, keyType);
        Class<?> rawClass = ReflectionUtils.getRawType(resolvedKey);
        ModelSerializer keySerializer = memberSerializer(chain, keyType, ClassCustomization.empty(), true);
        Type resolvedValue = ReflectionUtils.resolveType(chain, valueType);
        ClassCustomization memberCustomization = classCustomization(ReflectionUtils.getRawType(resolvedValue));
        ModelSerializer valueSerializer = memberSerializer(chain, valueType, memberCustomization, false);
        MapSerializer mapSerializer = MapSerializer.create(rawClass, keySerializer, valueSerializer, jsonbContext);
        KeyWriter keyWriter = new KeyWriter(mapSerializer);
        NullVisibilitySwitcher nullVisibilitySwitcher = new NullVisibilitySwitcher(true, keyWriter);
        return new NullSerializer(nullVisibilitySwitcher, propertyCustomization, jsonbContext);
    }

    private ModelSerializer createArraySerializer(LinkedList<Type> chain,
                                                  Class<?> raw,
                                                  Customization propertyCustomization) {
        Class<?> arrayComponent = raw.getComponentType();
        ClassCustomization memberCustomization = classCustomization(arrayComponent);
        ModelSerializer modelSerializer = memberSerializer(chain, arrayComponent, memberCustomization, false);
        ModelSerializer arraySerializer = ArraySerializer.create(raw, jsonbContext, modelSerializer);
        KeyWriter keyWriter = new KeyWriter(arraySerializer);
        NullVisibilitySwitcher nullVisibilitySwitcher = new NullVisibilitySwitcher(true, keyWriter);
        return new NullSerializer(nullVisibilitySwitcher, propertyCustomization, jsonbContext);
    }

    private ModelSerializer createGenericArraySerializer(LinkedList<Type> chain,
                                                         Type type,
                                                         Customization propertyCustomization) {
        Class<?> raw = ReflectionUtils.getRawType(type);
        Class<?> component = ReflectionUtils.getRawType(((GenericArrayType) type).getGenericComponentType());
        ClassCustomization memberCustomization = classCustomization(component);
        ModelSerializer modelSerializer = memberSerializer(chain, component, memberCustomization, false);
        ModelSerializer arraySerializer = ArraySerializer.create(raw, jsonbContext, modelSerializer);
        KeyWriter keyWriter = new KeyWriter(arraySerializer);
        NullVisibilitySwitcher nullVisibilitySwitcher = new NullVisibilitySwitcher(true, keyWriter);
        return new NullSerializer(nullVisibilitySwitcher, propertyCustomization, jsonbContext);
    }

    private ModelSerializer createOptionalSerializer(LinkedList<Type> chain,
                                                     Type type,
                                                     Customization propertyCustomization,
                                                     boolean isKey) {
        Type optType = type instanceof ParameterizedType
                ? ((ParameterizedType) type).getActualTypeArguments()[0]
                : Object.class;
        Type resolvedOptType = ReflectionUtils.resolveType(chain, optType);
        ClassCustomization memberCustomization = classCustomization(ReflectionUtils.getRawType(resolvedOptType));
        ModelSerializer modelSerializer = memberSerializer(chain, optType, memberCustomization, isKey);
        return new OptionalSerializer(modelSerializer);
    }

    private ModelSerializer memberSerializer(LinkedList<Type> chain,
                                             Type type,
                                             Customization customization,
                                             boolean key) {
        Type resolved = ReflectionUtils.resolveType(chain, type);
        return resolve(Entry.MEMBER, chain, resolved, customization, false, key, true, List.of());
    }

    /**
     * Builds a runtime dispatcher scoped to this member's customization and key/value position.
     * A concrete declared class seeds the dispatcher with its own serializer. Other runtime
     * classes are resolved on first use. Keep a snapshot of ancestry for that later call:
     * the current build will unwind before a value is written.
     */
    private ModelSerializer dynamicMember(LinkedList<Type> chain, Type type, Class<?> raw, Customization customization, boolean key) {
        ModelSerializer specific = Modifier.isAbstract(raw.getModifiers()) ? null
                : serializerChain(chain, type, customization, false, key, true);
        LinkedList<Type> ancestry = new LinkedList<>(chain);
        if (!(type instanceof Class<?>)) {
            ancestry.add(type);
        }
        ObjectTypeSerializer dynamic = (ObjectTypeSerializer) TypeSerializers.getTypeSerializer(
                ancestry, Object.class, customization, jsonbContext, key);
        if (specific != null) {
            dynamic.addSpecificSerializer(raw, specific);
        }
        return key ? dynamic : new NullSerializer(dynamic, customization, jsonbContext);
    }

    private Optional<ModelSerializer> userSerializer(Type type, ComponentBoundCustomization classCustomization) {
        final ComponentMatcher componentMatcher = jsonbContext.getComponentMatcher();
        return componentMatcher.getSerializerBinding(type, classCustomization)
                .map(SerializerBinding::getJsonbSerializer)
                .map(UserDefinedSerializer::new)
                .map(RecursionChecker::new)
                .map(serializer -> SerializationModelCreator.wrapInCommonSet(serializer,
                                                                             (Customization) classCustomization,
                                                                             jsonbContext));
    }

    private Optional<AdapterBinding> adapterBinding(Type type, ComponentBoundCustomization classCustomization) {
        return jsonbContext.getComponentMatcher().getSerializeAdapterBinding(type, classCustomization);
    }

}
