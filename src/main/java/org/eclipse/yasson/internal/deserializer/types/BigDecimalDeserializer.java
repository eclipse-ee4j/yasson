/*
 * Copyright (c) 2021, 2022 Oracle and/or its affiliates. All rights reserved.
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

package org.eclipse.yasson.internal.deserializer.types;

import java.lang.reflect.Type;
import java.math.BigDecimal;

import org.eclipse.yasson.internal.DeserializationContextImpl;

/**
 * Deserializer of the {@link BigDecimal} type.
 */
class BigDecimalDeserializer extends AbstractNumberDeserializer<BigDecimal> {

    private final BigNumberLimits limits;

    BigDecimalDeserializer(TypeDeserializerBuilder builder) {
        super(builder, false);
        this.limits = new BigNumberLimits(builder.getConfigProperties());
    }

    @Override
    Object deserializeStringValue(String value, DeserializationContextImpl context, Type rType) {
        // check before any number format parsing is attempted
        limits.checkLength(value);
        return super.deserializeStringValue(value, context, rType);
    }

    @Override
    BigDecimal parseNumberValue(String value) {
        return limits.parseBigDecimal(value);
    }
}
