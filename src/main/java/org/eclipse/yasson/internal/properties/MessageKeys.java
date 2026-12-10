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
     * {0} is the source type of the adapter binding
     * {1} is the target type of the adapter binding
     * {2} is the adapter implementation class
     */
    ADAPTER_EXCEPTION("adapterException"),
    /**
     * Adapter for current type has been found.
     * {0} is the source type of the adapter
     * {1} is the target type of the adapter
     */
    ADAPTER_FOUND("adapterFound"),
    /**
     * Adapter is incompatible for current type.
     * {0} is the runtime type of the adapter binding
     * {1} is the type of the property the adapter is applied to
     */
    ADAPTER_INCOMPATIBLE("adapterIncompatible"),
    /**
     * Target annotation is not visible in modules or classpath.
     * {0} is the class name of the annotation that is not available
     */
    ANNOTATION_NOT_AVAILABLE("annotationNotAvailable"),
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
     * {0} is the target type the JSON value could not be converted into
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
     * {0} is the name of the first property or creator parameter
     * {1} is the name of the second property or creator parameter
     * {2} is the name of the class containing the properties
     * {3} is the key both names collapse to
     */
    CASE_INSENSITIVE_COLLISION("caseInsensitiveCollision"),
    /**
     * Loading of specific class in not allowed.
     * {0} is the name of the class that is not allowed to be loaded
     */
    CLASS_LOAD_NOT_ALLOWED("classLoadNotAllowed"),
    /**
     * Jsonb config property is below its minimum allowed value.
     * {0} is the name of the configuration property
     * {1} is the minimum allowed value
     * {2} is the actual value that was configured
     */
    JSONB_CONFIG_PROPERTY_BELOW_MINIMUM("configPropertyBelowMinimum"),
    /**
     * Jsonb config property contains invalid type.
     * {0} is the name of the configuration property
     * {1} is the simple name of the expected type
     */
    JSONB_CONFIG_PROPERTY_INVALID_TYPE("configPropertyInvalidType"),
    /**
     * Conversion target type from or to String is not supported.
     * {0} is the type that is not supported for conversion to or from String
     */
    CONVERSION_NOT_SUPPORTED("conversionNotSupported"),
    /**
     * Am error has occurred while creating handles.
     */
    CREATING_HANDLES("creatingHandles"),
    /**
     * Creator parameter has to be annotated by {@link JsonbProperty} annotation.
     * {0} is the creator executable that has the unannotated parameter
     */
    CREATOR_PARAMETER_NOT_ANNOTATED("creatorParameterNotAnnotated"),
    /**
     * An error occurred while DatatypeFactory creation.
     */
    DATATYPE_FACTORY_CREATION_FAILED("datatypeFactoryCreationFailed"),
    /**
     * Data type is not supported.
     * {0} is the unsupported date type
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
     * {0} is the target type of the deserialization
     */
    DESERIALIZE_VALUE_ERROR("deserializeValueError"),
    /**
     * End of the json structure reached.
     */
    END_OF_JSON_STRUCTURE("endOfJsonStructure"),
    /**
     * An error occurred while calling {@link JsonbCreator}.
     * {0} is the class on which the creator was invoked
     */
    ERROR_CALLING_JSONB_CREATOR("errorCallingJsonbCreator"),
    /**
     * There has been an error during parsing number.
     * {0} is the JSON value that could not be parsed
     * {1} is the target date type
     */
    DATE_PARSE_ERROR("errorParsingDate"),
    /**
     * Generic bound not found.
     * {0} is the type variable whose bound was not found
     * {1} is the type or declaration that was searched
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
     * {0} is a description of the action that is not permitted
     */
    ILLEGAL_ACCESS("illegalAccess"),
    /**
     * Implementation class is not compatible.
     * {0} is the configured implementation class
     * {1} is the interface type the implementation class must be a subtype of
     */
    IMPL_CLASS_INCOMPATIBLE("implClassIncompatible"),
    /**
     * Return type of the {@link JsonbCreator} has to be the same as target type.
     * {0} is the creator method
     * {1} is the class the creator is required to return
     */
    INCOMPATIBLE_FACTORY_CREATOR_RETURN_TYPE("incompatibleFactoryCreatorReturnType"),
    /**
     * Type could not be inferred to deserialization.
     * {0} is the name of the class a type could not be inferred for
     */
    INFER_TYPE_FOR_UNMARSHALL("inferTypeForUnmarshall"),
    /**
     * An internal error has occurred.
     * {0} is a description of the internal error
     */
    INTERNAL_ERROR("internalError"),
    /**
     * Json value type could not be deserialized to the target type.
     * {0} is the JSON value type that was encountered
     * {1} is the target type of the deserialization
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
     * {@link JsonbConfig#FORMATTING} supports only Boolean types.
     */
    JSONB_CONFIG_FORMATTING_ILLEGAL_VALUE("jsonbConfigFormattingIllegalValue"),
    /**
     * Json does not contain all necessary properties for {@link JsonbCreator}.
     * {0} is the name of the creator parameter missing in the JSON document
     */
    JSONB_CREATOR_MISSING_PROPERTY("jsonbCreatorMissingProperty"),
    /**
     * {@link JsonbTransient} was not the only annotation on class property.
     */
    JSONB_TRANSIENT_WITH_OTHER_ANNOTATIONS("jsonbTransientWithOtherAnnotations"),
    /**
     * Error setting member accessible.
     * {0} is the member name
     * {1} is the declaring class name
     * {2} is the module name
     * {3} is the package name
     */
    MEMBER_ACCESSIBILITY_ERROR("memberAccessibilityError"),
    /**
     * Missing value property in target annotation.
     * {0} is the name of the annotation type missing the value property
     */
    MISSING_VALUE_PROPERTY_IN_ANNOTATION("missingValuePropertyInAnnotation"),
    /**
     * More than one constructor annotated with {@link ConstructorProperties} declared in target class.
     * {0} is the name of the class declaring multiple annotated constructors
     */
    MULTIPLE_CONSTRUCTOR_PROPERTIES_CREATORS("multipleConstructorPropertiesCreators"),
    /**
     * Only one {@link JsonbCreator} can be present in the class.
     * {0} is the class declaring multiple creators
     */
    MULTIPLE_JSONB_CREATORS("multipleJsonbCreators"),
    /**
     * CDI API provider has not been found.
     * {0} is the name of the CDI SPI class that was not found
     */
    NO_CDI_API_PROVIDER("noCdiApiProvider"),
    /**
     * CDI environment is not available.
     */
    NO_CDI_ENVIRONMENT("noCdiEnvironment"),
    /**
     * Class does not have default constructor.
     * {0} is the class that has no default constructor
     */
    NO_DEFAULT_CONSTRUCTOR("noDefaultConstructor"),
    /**
     * No JNDI provider found.
     * {0} is the name of the JNDI initial context class that was not found
     */
    NO_JNDI_ENVIRONMENT("noJndiEnvironment"),
    /**
     * No logger name provided.
     */
    NO_LOGGER_NAME("noLoggerName"),
    /**
     * Target type is not {@link ParameterizedType}.
     * {0} is the type that is not parametrized
     */
    NON_PARAMETRIZED_TYPE("nonParametrizedType"),
    /**
     * Value is not of target type.
     * {0} is the type that is not a value type
     */
    NOT_VALUE_TYPE("notValueType"),
    /**
     * Target json value is not valid {@link JsonNumber}.
     * {0} is the JSON value type found in the array
     */
    NUMBER_INCOMPATIBLE_VALUE_TYPE_ARRAY("numberIncompatibleValueTypeArray"),
    /**
     * Target json value is not valid {@link JsonNumber}.
     * {0} is the JSON value type found in the object
     * {1} is the key of the value in the object
     */
    NUMBER_INCOMPATIBLE_VALUE_TYPE_OBJECT("numberIncompatibleValueTypeObject"),
    /**
     * Parsing offset date from epoch millisecond, UTC zone offset will be used.
     * {0} is the simple name of the date/time type being parsed
     */
    OFFSET_DATE_TIME_FROM_MILLIS("offsetDateTimeFromMillis"),
    /**
     * Number has unsupported format.
     * {0} is the value that could not be parsed
     * {1} is the number format that was applied
     */
    PARSING_NUMBER("parsingNumber"),
    /**
     * An error has occurred while json deserialization.
     * {0} is the class being processed
     * {1} is the converter being used
     */
    PROCESS_FROM_JSON("processFromJson"),
    /**
     * An error has occurred while object serialization.
     * {0} is the class being processed
     * {1} is the converter being used
     */
    PROCESS_TO_JSON("processToJson"),
    /**
     * Handled property has the same read/write name in target class as some other property present there.
     * {0} is the name of the property being checked
     * {1} is the name of the already collected property it clashes with
     * {2} is the name of the class containing the properties
     */
    PROPERTY_NAME_CLASH("propertyNameClash"),
    /**
     * Property not found in target class.
     * {0} is the name of the JSON property
     * {1} is the class that was expected to contain the property
     * {2} is the value that is skipped
     */
    PROPERTY_NOT_FOUND_DESERIALIZER("propertyNotFoundDeserializer"),
    /**
     * Property order strategy not recognized.
     * {0} is the name of the unrecognized property order strategy
     */
    PROPERTY_ORDER("propertyOrder"),
    /**
     * Error setting protected constructor accessible.
     * {0} is the class name
     * {1} is the module name
     * {2} is the package name
     */
    PROTECTED_CONSTRUCTOR_ACCESSIBILITY_ERROR("protectedConstructorAccessibilityError"),
    /**
     * Class does not have default constructor.
     * {0} is the record class that has multiple constructors
     */
    RECORD_MULTIPLE_CONSTRUCTORS("recordMultipleConstructors"),
    /**
     * Recursive reference detected.
     * {0} is the class of the object containing the recursive reference
     */
    RECURSIVE_REFERENCE("recursiveReference"),
    /**
     * Reflective access to a member was denied (IllegalAccessException).
     * {0} is the member name
     * {1} is the declaring class name
     * {2} is the module name
     * {3} is the package name
     */
    REFLECTIVE_ACCESS_ERROR("reflectiveAccessError"),
    /**
     * Reflective access to a member was denied (IllegalAccessException) for a class on the classpath.
     * {0} is the member name
     * {1} is the declaring class name
     * {2} is the module name
     * {3} is the package name
     */
    REFLECTIVE_ACCESS_ERROR_CLASSPATH("reflectiveAccessErrorClasspath"),
    /**
     * {@link ParameterizedType} superclass could not be resolved.
     * {0} is the type whose ParameterizedType superclass could not be resolved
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
     * {0} is the name of the property being set
     * {1} is the class containing the property
     * {2} is the value being set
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
     * {0} is the simple name of the time type that cannot be converted
     */
    TIME_TO_EPOCH_MILLIS_ERROR("timeToEpochMillisError"),
    /**
     * A {@code @JsonbTypeInfo} discriminator key collides with a property name on the implementing class.
     * {0} is the discriminator key defined by the type info
     * {1} is the name of the conflicting property
     * {2} is the name of the class containing the property
     */
    TYPE_INFO_KEY_CLASH("typeInfoKeyClash"),
    /**
     * An error has occurred during runtime type resolution.
     * {0} is the type that could not be resolved
     */
    TYPE_RESOLUTION_ERROR("typeResolutionError"),
    /**
     * Unexpected parser event has occurred.
     * {0} is the unexpected parser event
     */
    UNEXPECTED_PARSE_EVENT("unexpectedParseEvent"),
    /**
     * Unknown binary data strategy selected.
     * {0} is the name of the unknown binary data strategy
     */
    UNKNOWN_BINARY_DATA_STRATEGY("unknownBinaryDataStrategy"),
    /**
     * Json property could not be mapped to the target class.
     * {0} is the name of the JSON property that could not be mapped
     * {1} is the class the property could not be mapped to
     */
    UNKNOWN_JSON_PROPERTY("unknownJsonProperty"),
    /**
     * Unknown visibility strategy.
     * {0} is the name of the unrecognized visibility strategy
     */
    UNKNOWN_VISIBILITY_STRATEGY("unknownVisibilityStrategy"),
    /**
     * String contains unpaired surrogate.
     */
    UNPAIRED_SURROGATE("unpairedSurrogate"),
    /**
     * Unsupported Jsonp serializer value.
     * {0} is the type of the unsupported value
     */
    UNSUPPORTED_JSONP_SERIALIZER_VALUE("unsupportedJsonpSerializerValue"),
    /**
     * There has been an error parsing a URI value.
     * {0} is the JSON value that could not be parsed as a URI
     */
    URI_PARSE_ERROR("uriParseError"),
    /**
     * There has been an error parsing a URL value.
     * {0} is the JSON value that could not be parsed as a URL
     */
    URL_PARSE_ERROR("urlParseError"),
    /**
     * CDI bean manager not found, serializers and adapters will not have CDI support.
     */
    BEAN_MANAGER_NOT_FOUND_USING_DEFAULT("usingDefaultConstructorInstantiator"),
    /**
     * There has been an error during zone deserialization.
     * {0} is the JSON value that could not be parsed as a zone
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
