/*
 * Copyright (c) 2017, 2022 Oracle and/or its affiliates. All rights reserved.
 * Copyright (c) 2019, 2020 Payara Foundation and/or its affiliates. All rights reserved.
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

import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;

import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;
import jakarta.json.bind.annotation.JsonbDateFormat;
import jakarta.json.bind.config.BinaryDataStrategy;
import jakarta.json.bind.config.PropertyNamingStrategy;
import jakarta.json.bind.config.PropertyOrderStrategy;
import jakarta.json.bind.config.PropertyVisibilityStrategy;
import jakarta.json.bind.serializer.JsonbSerializer;

import org.eclipse.yasson.YassonConfig;
import org.eclipse.yasson.internal.model.PropertyModel;
import org.eclipse.yasson.internal.model.ReverseTreeMap;
import org.eclipse.yasson.internal.model.customization.PropertyOrdering;
import org.eclipse.yasson.internal.model.customization.StrategiesProvider;
import org.eclipse.yasson.internal.model.customization.VisibilityStrategiesProvider;
import org.eclipse.yasson.internal.properties.MessageKeys;
import org.eclipse.yasson.internal.properties.Messages;

/**
 * Resolved properties from JSONB config.
 *
 * <p>Properties that come from Jakarta JSON Binding Config must be set directly on the
 * {@link JsonbConfig} element.
 *
 * <p>Properties that come from Yasson Config are resolved using the following order of precedence:
 * <ol>
 *   <li>Use property if set as a system property</li>
 *   <li>Use property if set on {@link JsonbConfig} element</li>
 *   <li>Use default property value if one is defined</li>
 * </ol>
 */
@SuppressWarnings("rawtypes")
public class JsonbConfigProperties {

    private static final Map<String, Class<? extends Map>> PROPERTY_ORDER_STRATEGY_MAPS =
            Map.of(PropertyOrderStrategy.LEXICOGRAPHICAL, TreeMap.class,
                   PropertyOrderStrategy.REVERSE, ReverseTreeMap.class,
                   PropertyOrderStrategy.ANY, HashMap.class);

    private static final Consumer<Object> NO_VALIDATION = x -> {};

    private final JsonbConfig jsonbConfig;

    // --- Jsonb config properties ---
    private final String binaryDataStrategy;
    private final JsonbDateFormatter dateFormatter;
    private final Class<?> defaultMapImplType;
    private final Locale locale;
    private final boolean nullable;
    private final PropertyNamingStrategy propertyNamingStrategy;
    private final PropertyOrdering propertyOrdering;
    private final PropertyVisibilityStrategy propertyVisibilityStrategy;
    private final boolean requiredCreatorParameters;
    private final boolean strictIJson;

    // --- Yasson config properties ---
    private final boolean dateInMillisecondsAsString;
    private final Set<Class<?>> eagerInitClasses;
    private final boolean failOnUnknownProperties;
    private final boolean forceMapArraySerializerForNullKeys;
    private final int maxBigNumberLength;
    private final int maxBigNumberScale;
    private final JsonbSerializer<Object> nullSerializer;
    private final Map<Class<?>, Class<?>> userTypeMapping;
    private final boolean zeroTimeDefaulting;

    /**
     * Creates new resolved JSONB config.
     *
     * @param jsonbConfig jsonb config
     */
    public JsonbConfigProperties(JsonbConfig jsonbConfig) {
        // prerequisite properties
        this.jsonbConfig = jsonbConfig;
        this.locale = initConfigLocale(); // must be initialized before dateFormatter
        this.strictIJson = initStrictJson(); // must be initialized before binaryDataStrategy
        this.zeroTimeDefaulting = initZeroTimeDefaultingForJavaTime(); // must be initialized before dateFormatter

        // Jsonb config properties
        this.binaryDataStrategy = initBinaryDataStrategy(this.strictIJson);
        this.dateFormatter = initDateFormatter(this.locale, this.zeroTimeDefaulting);
        this.defaultMapImplType = initDefaultMapImplType();
        this.nullable = initConfigNullable();
        this.propertyNamingStrategy = initPropertyNamingStrategy();
        this.propertyOrdering = new PropertyOrdering(initOrderStrategy());
        this.propertyVisibilityStrategy = initPropertyVisibilityStrategy();
        this.requiredCreatorParameters = initRequiredCreatorParameters();

        // Yasson config properties
        this.dateInMillisecondsAsString = initDateInMillisecondsAsString();
        this.eagerInitClasses = initEagerInitClasses();
        this.failOnUnknownProperties = initConfigFailOnUnknownProperties();
        this.forceMapArraySerializerForNullKeys = initForceMapArraySerializerForNullKeys();
        this.maxBigNumberLength = initMaxBigNumberLength();
        this.maxBigNumberScale = initMaxBigNumberScale();
        this.nullSerializer = initNullSerializer();
        this.userTypeMapping = initUserTypeMapping();
    }

    // --- Property resolution helpers ---

    /**
     * Resolves a Jakarta JSON Binding property. The property is only read from the {@link JsonbConfig};
     * system properties are not consulted.
     *
     * @param <T>           property type
     * @param propertyName  name of the property
     * @param propertyType  expected type of the property value
     * @param defaultValue  value used when the property is not set, must not be null
     * @return configured value or the default value
     * @throws JsonbException if the configured value is not an instance of the expected type
     */
    private <T> T getJsonbProperty(String propertyName, Class<T> propertyType, T defaultValue) {
        Objects.requireNonNull(defaultValue, "Default value cannot be null");
        return jsonbConfig.getProperty(propertyName)
                .map(o -> castOrThrow(o, propertyName, propertyType))
                .orElse(defaultValue);
    }

    /**
     * Resolves a Yasson property. Order of precedence: system property, {@link JsonbConfig} property, default value.
     *
     * @param <T>           property type
     * @param propertyName  name of the property
     * @param propertyType  expected type of the value set on the {@link JsonbConfig}
     * @param defaultValue  value used when the property is set nowhere
     * @param coerce        converts the system property string value to the property type
     * @param validate      validates the resolved value, throws {@link JsonbException} when invalid
     * @return resolved and validated value
     * @throws JsonbException if the {@link JsonbConfig} value has a wrong type or validation fails
     */
    private <T> T getYassonProperty(String propertyName,
                                    Class<T> propertyType, T defaultValue,
                                    Function<String, T> coerce, Consumer<? super T> validate) {

        T value = Optional.ofNullable(System.getProperty(propertyName))   // 1. system property
                .map(coerce)
                .or(() -> jsonbConfig.getProperty(propertyName)           // 2. JsonbConfig property
                            .map(o -> castOrThrow(o, propertyName, propertyType)))
                .orElse(defaultValue);                                    // 3. default

        validate.accept(value);
        return value;
    }

    private static <T> T castOrThrow(Object value, String propertyName, Class<T> propertyType) {
        if (!propertyType.isInstance(value)) {
            throw new JsonbException(Messages.getMessage(MessageKeys.JSONB_CONFIG_PROPERTY_INVALID_TYPE,
                                                         propertyName,
                                                         propertyType.getSimpleName()));
        }
        return propertyType.cast(value);
    }

    // --- init methods for Jsonb Config properties ---

    private String initBinaryDataStrategy(boolean strictIJson) {
        if (strictIJson) {
            return BinaryDataStrategy.BASE_64_URL;
        }
        return getJsonbProperty(JsonbConfig.BINARY_DATA_STRATEGY, String.class, BinaryDataStrategy.BYTE);
    }

    private JsonbDateFormatter initDateFormatter(Locale locale, boolean isZeroTimeDefaulting) {
        final String dateFormat = getGlobalConfigJsonbDateFormat();
        if (JsonbDateFormat.DEFAULT_FORMAT.equals(dateFormat) || JsonbDateFormat.TIME_IN_MILLIS.equals(dateFormat)) {
            return new JsonbDateFormatter(dateFormat, locale.toLanguageTag());
        }
        DateTimeFormatterBuilder builder = new DateTimeFormatterBuilder().appendPattern(dateFormat);
        if (isZeroTimeDefaulting) {
            builder.parseDefaulting(ChronoField.SECOND_OF_MINUTE, 0);
            builder.parseDefaulting(ChronoField.MINUTE_OF_HOUR, 0);
            builder.parseDefaulting(ChronoField.HOUR_OF_DAY, 0);
        }
        return new JsonbDateFormatter(builder.toFormatter(locale), dateFormat, locale.toLanguageTag());
    }

    private String getGlobalConfigJsonbDateFormat() {
        return getJsonbProperty(JsonbConfig.DATE_FORMAT, String.class, JsonbDateFormat.DEFAULT_FORMAT);
    }

    private Class<? extends Map> initDefaultMapImplType() {
        //We need to get PropertyOrderStrategy again. This time, if was not set, use ANY to get proper map implementation.
        //This is intentional!
        String propertyOrder = getJsonbProperty(JsonbConfig.PROPERTY_ORDER_STRATEGY, String.class, PropertyOrderStrategy.ANY);
        return PROPERTY_ORDER_STRATEGY_MAPS.getOrDefault(propertyOrder, HashMap.class);
    }

    /**
     * Gets locale from {@link JsonbConfig}.
     *
     * @return Configured locale.
     */
    private Locale initConfigLocale() {
        return getJsonbProperty(JsonbConfig.LOCALE, Locale.class, Locale.getDefault());
    }

    private boolean initConfigNullable() {
        return getJsonbProperty(JsonbConfig.NULL_VALUES, Boolean.class, false);
    }

    private PropertyNamingStrategy initPropertyNamingStrategy() {
        final Optional<Object> property = jsonbConfig.getProperty(JsonbConfig.PROPERTY_NAMING_STRATEGY);
        if (property.isEmpty()) {
            return StrategiesProvider.getPropertyNamingStrategy(PropertyNamingStrategy.IDENTITY);
        }
        Object propertyNamingStrategy = property.get();
        if (propertyNamingStrategy instanceof String) {
            return StrategiesProvider.getPropertyNamingStrategy((String) propertyNamingStrategy);
        } else if (!(propertyNamingStrategy instanceof PropertyNamingStrategy)) {
            throw new JsonbException(Messages.getMessage(MessageKeys.PROPERTY_NAMING_STRATEGY_INVALID));
        }
        return (PropertyNamingStrategy) property.get();
    }

    private Consumer<List<PropertyModel>> initOrderStrategy() {
        return StrategiesProvider.getOrderingFunction(getPropertyOrderStrategy());
    }

    private String getPropertyOrderStrategy() {
        return getJsonbProperty(JsonbConfig.PROPERTY_ORDER_STRATEGY, String.class, PropertyOrderStrategy.LEXICOGRAPHICAL);
    }

    private PropertyVisibilityStrategy initPropertyVisibilityStrategy() {
        final Optional<Object> property = jsonbConfig.getProperty(JsonbConfig.PROPERTY_VISIBILITY_STRATEGY);
        if (property.isEmpty()) {
            return null;
        }
        final Object propertyVisibilityStrategy = property.get();
        if (propertyVisibilityStrategy instanceof String) {
            return VisibilityStrategiesProvider.getStrategy((String) propertyVisibilityStrategy);
        } else if (!(propertyVisibilityStrategy instanceof PropertyVisibilityStrategy)) {
            throw new JsonbException("JsonbConfig.PROPERTY_VISIBILITY_STRATEGY must be instance of " + PropertyVisibilityStrategy.class);
        }
        return (PropertyVisibilityStrategy) propertyVisibilityStrategy;
    }

    private boolean initRequiredCreatorParameters() {
        // TODO why is this the only JsonbConfig property that reads a system property?
        String sysProp = System.getProperty(JsonbConfig.CREATOR_PARAMETERS_REQUIRED);

        if (sysProp != null) {
            return Boolean.parseBoolean(sysProp);
        }

        return getJsonbProperty(JsonbConfig.CREATOR_PARAMETERS_REQUIRED, Boolean.class, false);
    }

    private boolean initStrictJson() {
        return getJsonbProperty(JsonbConfig.STRICT_IJSON, Boolean.class, false);
    }

    // --- init methods for Yasson Config properties ---

    private boolean initDateInMillisecondsAsString() {
        return getYassonProperty(YassonConfig.DATE_TIME_IN_MILLIS_AS_A_STRING, Boolean.class, false,
                                 Boolean::parseBoolean, NO_VALIDATION);
    }

    private Set<Class<?>> initEagerInitClasses() {
        Optional<Object> property = jsonbConfig.getProperty(YassonConfig.EAGER_PARSE_CLASSES);
        if (property.isEmpty()) {
            return Collections.emptySet();
        }
        Object eagerInitClasses = property.get();
        if (!(eagerInitClasses instanceof Class<?>[])) {
            throw new JsonbException("YassonConfig.EAGER_PARSE_CLASSES must be instance of Class<?>[]");
        }
        return new HashSet<>(Arrays.asList((Class<?>[]) eagerInitClasses));
    }

    private boolean initConfigFailOnUnknownProperties() {
        return getYassonProperty(YassonConfig.FAIL_ON_UNKNOWN_PROPERTIES, Boolean.class, false,
                                 Boolean::parseBoolean, NO_VALIDATION);
    }

    private boolean initForceMapArraySerializerForNullKeys() {
        return getYassonProperty(YassonConfig.FORCE_MAP_ARRAY_SERIALIZER_FOR_NULL_KEYS, Boolean.class, false,
                                 Boolean::parseBoolean, NO_VALIDATION);
    }

    private int initMaxBigNumberLength() {
        try {
            return getYassonProperty(YassonConfig.MAX_BIG_NUMBER_LENGTH, Integer.class, 1100,
                Integer::parseInt, value -> {
                    if (value < 1) {
                        throw new JsonbException(Messages.getMessage(MessageKeys.JSONB_CONFIG_PROPERTY_BELOW_MINIMUM,
                                                             YassonConfig.MAX_BIG_NUMBER_LENGTH, 1, value));
                    }
                }
            );
        } catch (NumberFormatException e) {
                throw new JsonbException(Messages.getMessage(MessageKeys.JSONB_CONFIG_PROPERTY_INVALID_TYPE,
                                                             YassonConfig.MAX_BIG_NUMBER_LENGTH,
                                                             Integer.class.getSimpleName()), e);
        }
    }

    private int initMaxBigNumberScale() {
        try {
            return getYassonProperty(YassonConfig.MAX_BIG_NUMBER_SCALE, Integer.class, 100000,
                Integer::parseInt, value -> {
                    if (value < 0) {
                        throw new JsonbException(Messages.getMessage(MessageKeys.JSONB_CONFIG_PROPERTY_BELOW_MINIMUM,
                                                             YassonConfig.MAX_BIG_NUMBER_SCALE, 0, value));
                    }
                }
            );
        } catch (NumberFormatException e) {
                throw new JsonbException(Messages.getMessage(MessageKeys.JSONB_CONFIG_PROPERTY_INVALID_TYPE,
                                                             YassonConfig.MAX_BIG_NUMBER_SCALE,
                                                             Integer.class.getSimpleName()), e);
        }
    }

    @SuppressWarnings("unchecked")
    private JsonbSerializer<Object> initNullSerializer() {
        return jsonbConfig.getProperty(YassonConfig.NULL_ROOT_SERIALIZER)
                .map(o -> {
                    if (!(o instanceof JsonbSerializer)) {
                        throw new JsonbException("YassonConfig.NULL_ROOT_SERIALIZER must be instance of " + JsonbSerializer.class
                                                         + "<Object>");
                    }
                    return (JsonbSerializer<Object>) o;
                }).orElse(null);
    }

    @SuppressWarnings("unchecked")
    private Map<Class<?>, Class<?>> initUserTypeMapping() {
        return getYassonProperty(YassonConfig.USER_TYPE_MAPPING, Map.class, Collections.emptyMap(),
                                 s -> null, NO_VALIDATION);
    }

    private boolean initZeroTimeDefaultingForJavaTime() {
        return getYassonProperty(YassonConfig.ZERO_TIME_PARSE_DEFAULTING, Boolean.class, false,
            Boolean::parseBoolean, NO_VALIDATION);
    }

    // --- Getters for Jsonb Config properties ---

    /**
     * Checks for binary data strategy to use.
     *
     * @return Binary data strategy.
     */
    public String getBinaryDataStrategy() {
        return binaryDataStrategy;
    }

    /**
     * Gets instantiated shared config date formatter.
     *
     * @return Date formatter.
     */
    public JsonbDateFormatter getConfigDateFormatter() {
        return dateFormatter;
    }

    /**
     * Default {@link java.util.Map} implementation to use, based on order strategy.
     *
     * @return map impl type
     */
    public Class<?> getDefaultMapImplType() {
        return defaultMapImplType;
    }

    /**
     * Converts string locale to {@link Locale}.
     *
     * @param locale Locale to convert.
     * @return {@link Locale} instance.
     */
    public Locale getLocale(String locale) {
        if (locale.equals(JsonbDateFormat.DEFAULT_LOCALE)) {
            return this.locale;
        }
        return Locale.forLanguageTag(locale);
    }

    /**
     * Gets nullable from {@link JsonbConfig}.
     * If true null values are serialized to json.
     *
     * @return Configured nullable
     */
    public boolean getConfigNullable() {
        return nullable;
    }

    /**
     * Gets property naming strategy.
     *
     * @return Property naming strategy.
     */
    public PropertyNamingStrategy getPropertyNamingStrategy() {
        return propertyNamingStrategy;
    }

    /**
     * Gets property ordering component.
     *
     * @return Component for ordering properties.
     */
    public PropertyOrdering getPropertyOrdering() {
        return propertyOrdering;
    }

    /**
     * Gets property visibility strategy.
     *
     * @return Property visibility strategy.
     */
    public PropertyVisibilityStrategy getPropertyVisibilityStrategy() {
        return propertyVisibilityStrategy;
    }

    /**
     * If creator parameters are required to be present in the JSON document.
     * Can be set as a system property or on the {@link JsonbConfig}.
     *
     * @return true if creator parameters are required
     */
    public boolean hasRequiredCreatorParameters() {
        return requiredCreatorParameters;
    }

    /**
     * If strict IJSON patterns should be used.
     *
     * @return if IJSON is enabled
     */
    public boolean isStrictIJson() {
        return strictIJson;
    }

    // --- Getters for Yasson Config properties ---

    /**
     * Whether date and time values serialized as milliseconds are written as a JSON string
     * instead of a JSON number.
     *
     * @return true if time in milliseconds is written as a string
     */
    public boolean isDateInMillisecondsAsString() {
        return dateInMillisecondsAsString;
    }

    /**
     * Classes whose models are eagerly parsed when the {@link jakarta.json.bind.Jsonb} instance is created.
     *
     * @return classes to eagerly initialize, empty if none are configured
     */
    public Set<Class<?>> getEagerInitClasses() {
        return eagerInitClasses;
    }

    /**
     * Gets unknown properties flag from {@link JsonbConfig}.
     * If false, {@link JsonbException} is not thrown for deserialization, when json key
     * cannot be mapped to class property.
     *
     * @return {@link JsonbException} is risen on unknown property. Default is false even if
     * not set in json config.
     */
    public boolean getConfigFailOnUnknownProperties() {
        return failOnUnknownProperties;
    }

    /**
     * Whether the MapToEntriesArraySerializer is selected when a null key
     * is detected in a map.
     *
     * @return false or true
     */
    public boolean isForceMapArraySerializerForNullKeys() {
        return forceMapArraySerializerForNullKeys;
    }

    /**
     * Maximum number of characters of a JSON number that may be deserialized into a {@link java.math.BigDecimal}
     * or {@link java.math.BigInteger}.
     *
     * @return max big number length
     */
    public int getMaxBigNumberLength() {
        return maxBigNumberLength;
    }

    /**
     * Maximum absolute value of the scale of a {@link java.math.BigDecimal} created while deserializing a JSON number.
     *
     * @return max big number scale
     */
    public int getMaxBigNumberScale() {
        return maxBigNumberScale;
    }

    /**
     * Serializer used when the root object being serialized is null.
     *
     * @return configured null root serializer, or null if none is configured
     */
    public JsonbSerializer<Object> getNullSerializer() {
        return nullSerializer;
    }

    /**
     * User type mapping for map interface to implementation classes.
     *
     * @return User type mapping.
     */
    public Map<Class<?>, Class<?>> getUserTypeMapping() {
        return userTypeMapping;
    }

    /**
     * <p>Makes parsing dates defaulting to zero hour, minute and second.
     * This will made available to parse patterns like yyyy.MM.dd to
     * {@link java.util.Date}, {@link java.util.Calendar}, {@link java.time.Instant} {@link java.time.LocalDate}
     * or even {@link java.time.ZonedDateTime}.
     * <p>If time zone is not set in the pattern than UTC time zone is used.
     * So for example json value 2018.01.01 becomes 2018.01.01 00:00:00 UTC when parsed
     * to instant {@link java.time.Instant}.
     *
     * @return true if time should be defaulted to zero.
     */
    public boolean isZeroTimeDefaulting() {
        return zeroTimeDefaulting;
    }
}
