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

package org.eclipse.yasson.internal.deserializer.types;

import java.math.BigDecimal;
import java.math.BigInteger;

import jakarta.json.bind.JsonbException;

import org.eclipse.yasson.internal.JsonbConfigProperties;
import org.eclipse.yasson.internal.properties.MessageKeys;
import org.eclipse.yasson.internal.properties.Messages;

/**
 * Enforces the configured size limits when creating {@link BigDecimal} and {@link BigInteger} values.
 *
 * @see org.eclipse.yasson.YassonConfig#MAX_BIG_NUMBER_LENGTH
 * @see org.eclipse.yasson.YassonConfig#MAX_BIG_NUMBER_SCALE
 */
final class BigNumberLimits {

    private final int maxScale;
    private final int maxLength;

    BigNumberLimits(JsonbConfigProperties properties) {
        this.maxLength = properties.getMaxBigNumberLength();
        this.maxScale = properties.getMaxBigNumberScale();
    }

    /**
     * Rejects a textual number which is longer than the configured maximum length.
     *
     * @param value textual number
     * @throws JsonbException if the value is too long
     */
    void checkLength(String value) {
        if (value.length() > maxLength) {
            throw new JsonbException(Messages.getMessage(MessageKeys.BIG_NUMBER_LENGTH_LIMIT, value.length(), maxLength));
        }
    }

    /**
     * Parses a {@link BigDecimal}, enforcing both the length and the scale limit.
     *
     * @param value textual number
     * @return parsed value
     * @throws JsonbException if a limit is exceeded
     */
    BigDecimal parseBigDecimal(String value) {
        checkLength(value);
        BigDecimal result = new BigDecimal(value);
        if (Math.abs((long) result.scale()) > maxScale) {
            throw new JsonbException(Messages.getMessage(MessageKeys.BIG_NUMBER_SCALE_LIMIT, result.scale(), maxScale));
        }
        return result;
    }

    /**
     * Parses a {@link BigInteger}, enforcing the length limit.
     *
     * @param value textual number
     * @return parsed value
     * @throws JsonbException if the limit is exceeded
     */
    BigInteger parseBigInteger(String value) {
        checkLength(value);
        return new BigInteger(value);
    }
}
