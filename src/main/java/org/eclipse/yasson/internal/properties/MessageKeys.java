/*
 * Copyright (c) 2015, 2026 Oracle and/or its affiliates. All rights reserved.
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

package org.eclipse.yasson.internal.properties;

import java.beans.ConstructorProperties;
import java.lang.reflect.ParameterizedType;
import java.sql.Date;

import jakarta.json.JsonNumber;
import jakarta.json.JsonValue;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.annotation.JsonbCreator;
import jakarta.json.bind.annotation.JsonbProperty;
import jakarta.json.bind.annotation.JsonbTransient;

/**
 * Contains all message keys present in language property files.
 * 
 * The enum is sorted by alphabetically by key name for serviceability.
 */
public enum MessageKeys {

    /**
     * An exception occurred while adapting object.
     */
    ADAPTER_EXCEPTION("adapterException"),
    /**
     * Adapter for current type has been found.
     */
    ADAPTER_FOUND("adapterFound"),
    /**
     * Adapter is incompatible for current type.
     */
    ADAPTER_INCOMPATIBLE("adapterIncompatible"),
    /**
     * Target annotation is not visible in modules or classpath.
     */
    ANNOTATION_NOT_AVAILABLE("annotationNotAvailable"),
    /**
     * Bean manager provider not found.
     */
    BEAN_MANAGER_PROVIDER_NOT_FOUND("beanManagerProviderNotFound"),
    /**
     * Number is longer than the configured maximum length.
     * {0} is the length of the number
     * {1} is the maximum allowed length
     */
    BIG_NUMBER_LENGTH_LIMIT("bigNumberLengthLimit"),
    /**
     * Number scale exceeds the configured maximum.
     * {0} is the scale of the number
     * {1} is the maximum allowed absolute scale
     */
    BIG_NUMBER_SCALE_LIMIT("bigNumberScaleLimit"),
    /**
     * Object cannot be serialized.
     */
    CANNOT_MARSHAL_OBJECT("cannotMarshallObject"),
    /**
     * {@link JsonValue} could not be converted to some type.
     */
    CANT_CONVERT_JSON_VALUE("cantConvertJsonValue"),
    /**
     * Instance could not be created.
     */
    CANT_CREATE_INSTANCE("cantCreateInstance"),
    /**
     * Root instance could not be created.
     */
    CANT_CREATE_ROOT_INSTANCE("cantCreateRootInstance"),
    /**
     * Two properties or creator parameters collapse to the same key under CASE_INSENSITIVE naming strategy.
     */
    CASE_INSENSITIVE_COLLISION("caseInsensitiveCollision"),
    /**
     * Loading of specific class in not allowed.
     */
    CLASS_LOAD_NOT_ALLOWED("classLoadNotAllowed"),
    /**
     * Jsonb config property is below its minimum allowed value.
     */
    JSONB_CONFIG_PROPERTY_BELOW_MINIMUM("configPropertyBelowMinimum"),
    /**
     * Jsonb config property contains invalid type.
     */
    JSONB_CONFIG_PROPERTY_INVALID_TYPE("configPropertyInvalidType"),
    /**
     * Conversion target type from or to String is not supported.
     */
    CONVERSION_NOT_SUPPORTED("conversionNotSupported"),
    /**
     * Am error has occurred while creating handles.
     */
    CREATING_HANDLES("creatingHandles"),
    /**
     * Creator parameter has to be annotated by {@link JsonbProperty} annotation.
     */
    CREATOR_PARAMETER_NOT_ANNOTATED("creatorParameterNotAnnotated"),
    /**
     * An error occurred while DatatypeFactory creation.
     */
    DATATYPE_FACTORY_CREATION_FAILED("datatypeFactoryCreationFailed"),
    /**
     * Data type is not supported.
     */
    UNSUPPORTED_DATE_TYPE("dateTypeNotSupported"),
    /**
     * There has been an error during property deserialization.
     * {0} is the property name
     * {1} is the chained error message
     */
    DESERIALIZE_PROPERTY_ERROR("deserializePropertyError"),
    /**
     * There has been an error during value deserialization.
     */
    DESERIALIZE_VALUE_ERROR("deserializeValueError"),
    /**
     * End of the json structure reached.
     */
    END_OF_JSON_STRUCTURE("endOfJsonStructure"),
    /**
     * An error occurred while calling {@link JsonbCreator}.
     */
    ERROR_CALLING_JSONB_CREATOR("errorCallingJsonbCreator"),
    /**
     * There has been an error during parsing number.
     */
    DATE_PARSE_ERROR("errorParsingDate"),
    /**
     * Generic bound not found.
     */
    GENERIC_BOUND_NOT_FOUND("genericBoundNotFound"),
    /**
     * Could not get field value.
     */
    GETTING_VALUE("gettingValue"),
    /**
     * Could not get field value with method. 
     * {0} is the class name of the object
     * {1} is the method invoked
     */
    GETTING_VALUE_WITH("gettingValueWith"),
    /**
     * Cannot serialize single value due to I-Json support is enabled.
     */
    IJSON_ENABLED_SINGLE_VALUE("iJsonEnabledSingleValue"),
    /**
     * Insufficient permissions to access property.
     */
    ILLEGAL_ACCESS("illegalAccess"),
    /**
     * Implementation class is not compatible.
     */
    IMPL_CLASS_INCOMPATIBLE("implClassIncompatible"),
    /**
     * Return type of the {@link JsonbCreator} has to be the same as target type.
     */
    INCOMPATIBLE_FACTORY_CREATOR_RETURN_TYPE("incompatibleFactoryCreatorReturnType"),
    /**
     * Type could not be inferred to deserialization.
     */
    INFER_TYPE_FOR_UNMARSHALL("inferTypeForUnmarshall"),
    /**
     * An internal error has occurred.
     */
    INTERNAL_ERROR("internalError"),
    /**
     * Json value type could not be deserialized to the target type.
     */
    INVALID_DESERIALIZATION_JSON_TYPE("invalidDeserializationType"),
    /**
     * Invalid property naming strategy selected.
     */
    PROPERTY_NAMING_STRATEGY_INVALID("invalidPropertyNamingStrategy"),
    /**
     * There has been an error while invoking getter.
     */
    INVOKING_GETTER("invokingGetter"),
    /**
     * Json does not contain all necessary properties for {@link JsonbCreator}.
     */
    JSONB_CREATOR_MISSING_PROPERTY("jsonbCreatorMissingProperty"),
    /**
     * {@link JsonbTransient} was not the only annotation on class property.
     */
    JSONB_TRANSIENT_WITH_OTHER_ANNOTATIONS("jsonbTransientWithOtherAnnotations"),
    /**
     * Error setting member accessible.
     */
    MEMBER_ACCESSIBILITY_ERROR("memberAccessibilityError"),
    /**
     * Missing value property in target annotation.
     */
    MISSING_VALUE_PROPERTY_IN_ANNOTATION("missingValuePropertyInAnnotation"),
    /**
     * More than one constructor annotated with {@link ConstructorProperties} declared in target class.
     */
    MULTIPLE_CONSTRUCTOR_PROPERTIES_CREATORS("multipleConstructorPropertiesCreators"),
    /**
     * Only one {@link JsonbCreator} can be present in the class.
     */
    MULTIPLE_JSONB_CREATORS("multipleJsonbCreators"),
    /**
     * CDI API provider has not been found.
     */
    NO_CDI_API_PROVIDER("noCdiApiProvider"),
    /**
     * CDI environment is not available.
     */
    NO_CDI_ENVIRONMENT("noCdiEnvironment"),
    /**
     * Class does not have default constructor.
     */
    NO_DEFAULT_CONSTRUCTOR("noDefaultConstructor"),
    /**
     * No JNDI provider found.
     */
    NO_JNDI_ENVIRONMENT("noJndiEnvironment"),
    /**
     * No logger name provided.
     */
    NO_LOGGER_NAME("noLoggerName"),
    /**
     * Target type is not {@link ParameterizedType}.
     */
    NON_PARAMETRIZED_TYPE("nonParametrizedType"),
    /**
     * Value is not of target type.
     */
    NOT_VALUE_TYPE("notValueType"),
    /**
     * Target json value is not valid {@link JsonNumber}.
     */
    NUMBER_INCOMPATIBLE_VALUE_TYPE_ARRAY("numberIncompatibleValueTypeArray"),
    /**
     * Target json value is not valid {@link JsonNumber}.
     */
    NUMBER_INCOMPATIBLE_VALUE_TYPE_OBJECT("numberIncompatibleValueTypeObject"),
    /**
     * Parsing offset date from epoch millisecond, UTC zone offset will be used.
     */
    OFFSET_DATE_TIME_FROM_MILLIS("offsetDateTimeFromMillis"),
    /**
     * {@link JsonbConfig#FORMATTING} supports only Boolean types.
     */
    JSONB_CONFIG_FORMATTING_ILLEGAL_VALUE("Only Boolean type values are supported for JsonbConfig.FORMATTING property."),
    /**
     * Number has unsupported format.
     */
    PARSING_NUMBER("parsingNumber"),
    /**
     * An error has occurred while json deserialization.
     */
    PROCESS_FROM_JSON("processFromJson"),
    /**
     * An error has occurred while object serialization.
     */
    PROCESS_TO_JSON("processToJson"),
    /**
     * Handled property has the same read/write name in target class as some other property present there.
     */
    PROPERTY_NAME_CLASH("propertyNameClash"),
    /**
     * Property not found in target class.
     */
    PROPERTY_NOT_FOUND_DESERIALIZER("propertyNotFoundDeserializer"),
    /**
     * Property order strategy not recognized.
     */
    PROPERTY_ORDER("propertyOrder"),
    /**
     * Error setting protected constructor accessible.
     */
    PROTECTED_CONSTRUCTOR_ACCESSIBILITY_ERROR("protectedConstructorAccessibilityError"),
    /**
     * Class does not have default constructor.
     */
    RECORD_MULTIPLE_CONSTRUCTORS("recordMultipleConstructors"),
    /**
     * Recursive reference detected.
     */
    RECURSIVE_REFERENCE("recursiveReference"),
    /**
     * {@link ParameterizedType} superclass could not be resolved.
     */
    RESOLVE_PARAMETRIZED_TYPE("resolveParametrizedType"),
    /**
     * There has been an error during property serialization.
     * {0} is the property name
     * {1} is the canonical class name of the object being serialized
     * {2} is the chained error message
     */
    SERIALIZE_PROPERTY_ERROR("serializePropertyError"),
    /**
     * Property could not be set to target property.
     */
    SETTING_PROPERTY_DESERIALIZER("settingPropertyDeserializer"),
    /**
     * Could not set field value.
     */
    SETTING_VALUE("settingValue"),
    /**
     * Could not set field value with method. 
     * {0} is the class name of the object.
     * {1} is the method invoked
     */
    SETTING_VALUE_WITH("settingValueWith"),
    /**
     * {@link Date} is not supported I-Json is enabled.
     */
    SQL_DATE_IJSON_ERROR("sqlDateIJsonError"),
    /**
     * Target date object could not be converted to or from epoch millis.
     */
    TIME_TO_EPOCH_MILLIS_ERROR("timeToEpochMillisError"),
    /**
     * A {@code @JsonbTypeInfo} discriminator key collides with a property name on the implementing class.
     */
    TYPE_INFO_KEY_CLASH("typeInfoKeyClash"),
    /**
     * An error has occurred during runtime type resolution.
     */
    TYPE_RESOLUTION_ERROR("typeResolutionError"),
    /**
     * Unexpected parser event has occurred.
     */
    UNEXPECTED_PARSE_EVENT("unexpectedParseEvent"),
    /**
     * Unknown binary data strategy selected.
     */
    UNKNOWN_BINARY_DATA_STRATEGY("unknownBinaryDataStrategy"),
    /**
     * Json property could not be mapped to the target class.
     */
    UNKNOWN_JSON_PROPERTY("unknownJsonProperty"),
    /**
     * Unknown visibility strategy.
     */
    UNKNOWN_VISIBILITY_STRATEGY("unknownVisibilityStrategy"),
    /**
     * String contains unpaired surrogate.
     */
    UNPAIRED_SURROGATE("unpairedSurrogate"),
    /**
     * Unsupported Jsonp serializer value.
     */
    UNSUPPORTED_JSONP_SERIALIZER_VALUE("unsupportedJsonpSerializerValue"),
    /**
     * There has been an error parsing a URI value.
     */
    URI_PARSE_ERROR("uriParseError"),
    /**
     * There has been an error parsing a URL value.
     */
    URL_PARSE_ERROR("urlParseError"),
    /**
     * CDI bean manager not found, serializers and adapters will not have CDI support.
     */
    BEAN_MANAGER_NOT_FOUND_USING_DEFAULT("usingDefaultConstructorInstantiator"),
    /**
     * There has been an error during zone deserialization.
     */
    ZONE_PARSE_ERROR("zoneParseError");

    /**
     * Message bundle key.
     */
    private final String key;

    /**
     * Creates an instance of message bundle key.
     *
     * @param key Message key from bundle.
     */
    MessageKeys(final String key) {
        this.key = key;
    }

    /**
     * Returns message bundle key.
     *
     * @return message bundle key
     */
    public String getKey() {
        return key;
    }
}
