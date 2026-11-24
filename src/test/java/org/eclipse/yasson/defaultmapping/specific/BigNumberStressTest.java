/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation. All rights reserved.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0,
 * or the Eclipse Distribution License v. 1.0 which is available at
 * http://www.eclipse.org/org/documents/edl-v10.php.
 *
 * SPDX-License-Identifier: EPL-2.0 OR BSD-3-Clause
 */

package org.eclipse.yasson.defaultmapping.specific;

import java.io.StringReader;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import javax.json.Json;
import javax.json.JsonNumber;
import javax.json.bind.Jsonb;
import javax.json.bind.JsonbBuilder;
import javax.json.bind.JsonbException;
import javax.json.bind.annotation.JsonbNumberFormat;
import javax.json.bind.annotation.JsonbProperty;
import javax.json.stream.JsonParser;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInfo;

/**
 * Stress tests for every deserialization path that turns a JSON token into a {@link BigDecimal} or {@link BigInteger}.
 * <p>
 * {@code new BigDecimal(String)} / {@code new BigInteger(String)} are O(n^2) in the number of digits, so an unbounded
 * number token lets a small payload burn seconds of CPU. Each case must either be rejected or finish within
 * {@link #BUDGET}; both outcomes are acceptable, a long CPU-bound parse is not.
 */
public class BigNumberStressTest {

    /** Digits in the hostile token. About 11 s of parsing on a vulnerable build, far below any document-size limit. */
    private static final int DIGITS = 300_000;

    /** Time allowed for a hostile payload to be either parsed or rejected. */
    private static final Duration BUDGET = Duration.ofSeconds(1);

    private static final Jsonb JSONB = JsonbBuilder.create();

    private static final String HUGE_INT = "9".repeat(DIGITS);
    private static final String HUGE_DECIMAL = "9".repeat(DIGITS / 2) + "." + "9".repeat(DIGITS / 2);

    /** Display name of the running test method; also valid for the dynamic tests a {@link TestFactory} returns. */
    private String testName;

    @BeforeEach
    void captureTestName(TestInfo testInfo) {
        testName = testInfo.getDisplayName().replace("()", "");
    }

    @AfterAll
    static void close() throws Exception {
        JSONB.close();
    }

    // Models
    public static class ObjectHolder {
        public Object value;
    }

    public static class NumberHolder {
        public Number value;
    }

    public static class BigDecimalHolder {
        public BigDecimal value;
    }

    public static class BigIntegerHolder {
        public BigInteger value;
    }

    public static class JsonNumberHolder {
        public JsonNumber value;
    }

    public static class BigDecimalListHolder {
        public List<BigDecimal> values;
    }

    public static class RenamedBigIntegerHolder {
        @JsonbProperty("n")
        public BigInteger value;
    }

    public static class FormattedNumberHolder {
        @JsonbNumberFormat("#,##0.00")
        public Number value;
    }

    public static class FormattedBigDecimalHolder {
        @JsonbNumberFormat("#,##0.00")
        public BigDecimal value;
    }

    public static class FormattedBigIntegerHolder {
        @JsonbNumberFormat("#,##0")
        public BigInteger value;
    }

    public static class PrimitiveHolder {
        public int intValue;
        public Long boxedLong;
    }

    // Assertion / reporting
    private void report(String name, long startNanos) {
        System.out.printf("%-28s %-28s %6d ms%n", testName, name, (System.nanoTime() - startNanos) / 1_000_000);
    }

    private void assertBounded(String name, Callable<Object> action) {
        long start = System.nanoTime();
        try {
            Assertions.assertTimeoutPreemptively(BUDGET, () -> {
                try {
                    action.call();
                } catch (JsonbException | NumberFormatException | ArithmeticException expected) {
                    // rejected: expected
                }
            }, () -> testName + " / " + name + " did not finish within " + BUDGET);
        } finally {
            report(name, start);
        }
    }

    // Dynamic test for a TestFactory
    private DynamicTest dynamic(String name, Callable<Object> action) {
        return DynamicTest.dynamicTest(name, () -> assertBounded(name, action));
    }

    @TestFactory
    Stream<DynamicTest> hugeDecimalToken() {
        String body = "{\"value\":" + HUGE_DECIMAL + "}";
        return Stream.of(
                dynamic("Map.class", () -> JSONB.fromJson(body, Map.class)),
                dynamic("Object field", () -> JSONB.fromJson(body, ObjectHolder.class)),
                dynamic("Number field", () -> JSONB.fromJson(body, NumberHolder.class)),
                dynamic("BigDecimal field", () -> JSONB.fromJson(body, BigDecimalHolder.class)),
                dynamic("JsonNumber field", () -> JSONB.fromJson(body, JsonNumberHolder.class))
        );
    }

    /**
     * Large exponents are a separate amplification vector: parsing {@code 1E999999999} is cheap, but any later
     * {@code toBigInteger()}, {@code toPlainString()} or {@code equals} on the result is not.
     * The deserializer itself must stay fast and must not blow the heap.
     */
    @TestFactory
    Stream<DynamicTest> hugeExponent() {
        String body = "{\"value\":1E999999999}";
        return Stream.of(
                dynamic("Map.class", () -> JSONB.fromJson(body, Map.class)),
                dynamic("BigDecimal field", () -> JSONB.fromJson(body, BigDecimalHolder.class)),
                dynamic("BigInteger field", () -> JSONB.fromJson(body, BigIntegerHolder.class)),
                dynamic("JsonNumber field", () -> JSONB.fromJson(body, JsonNumberHolder.class))
        );
    }

    /**
     * {@code NumberDeserializer} ignores {@link JsonbNumberFormat}, so a formatted {@code Number} field still
     * takes the unbounded path. {@code AbstractNumberDeserializer} runs {@code NumberFormat.parse} before
     * {@code parseNumberValue}; the whole path, including the format parse, must stay within budget.
     */
    @TestFactory
    Stream<DynamicTest> hugeFormattedToken() {
        String bareInt = "{\"value\":" + HUGE_INT + "}";
        String quotedDec = "{\"value\":\"" + HUGE_DECIMAL + "\"}";
        return Stream.of(
                dynamic("Formatted Number", () -> JSONB.fromJson(bareInt, FormattedNumberHolder.class)),
                dynamic("Formatted BigInteger", () -> JSONB.fromJson(bareInt, FormattedBigIntegerHolder.class)),
                dynamic("Formatted BigDecimal",
                        () -> JSONB.fromJson(quotedDec, FormattedBigDecimalHolder.class))
        );
    }

    @TestFactory
    Stream<DynamicTest> hugeIntegerToken() {
        String body = "{\"value\":" + HUGE_INT + "}";
        return Stream.of(
                dynamic("Map.class", () -> JSONB.fromJson(body, Map.class)),
                dynamic("Object.class", () -> JSONB.fromJson("{\"a\":" + HUGE_INT + "}", Object.class)),
                dynamic("Object field", () -> JSONB.fromJson(body, ObjectHolder.class)),
                dynamic("Number field", () -> JSONB.fromJson(body, NumberHolder.class)),
                dynamic("BigDecimal field", () -> JSONB.fromJson(body, BigDecimalHolder.class)),
                dynamic("BigInteger field", () -> JSONB.fromJson(body, BigIntegerHolder.class)),
                dynamic("Renamed BigInteger field",
                        () -> JSONB.fromJson("{\"n\":" + HUGE_INT + "}", RenamedBigIntegerHolder.class)),
                dynamic("BigInteger root", () -> JSONB.fromJson(HUGE_INT, BigInteger.class)),
                dynamic("BigDecimal root", () -> JSONB.fromJson(HUGE_INT, BigDecimal.class)),
                dynamic("Number root", () -> JSONB.fromJson(HUGE_INT, Number.class)),
                dynamic("JsonNumber field", () -> JSONB.fromJson(body, JsonNumberHolder.class)),
                dynamic("JsonNumber root", () -> JSONB.fromJson(HUGE_INT, JsonNumber.class)),
                dynamic("List of Object", () -> JSONB.fromJson("[" + HUGE_INT + "]", List.class)),
                dynamic("List of BigDecimal",
                        () -> JSONB.fromJson("{\"values\":[" + HUGE_INT + "]}", BigDecimalListHolder.class)),
                dynamic("Map of BigInteger",
                        () -> JSONB.fromJson(body, new HashMap<String, BigInteger>() { }.getClass().getGenericSuperclass()))
        );
    }

    /** Bounded primitive targets are not part of the finding, but must stay fast with a hostile token. */
    @TestFactory
    Stream<DynamicTest> hugePrimitiveTargets() {
        return Stream.of(
                dynamic("int field", () -> JSONB.fromJson("{\"intValue\":" + HUGE_INT + "}", PrimitiveHolder.class)),
                dynamic("Long field", () -> JSONB.fromJson("{\"boxedLong\":" + HUGE_INT + "}", PrimitiveHolder.class))
        );
    }

    @TestFactory
    Stream<DynamicTest> hugeQuotedString() {
        String bigInt = "{\"value\":\"" + HUGE_INT + "\"}";
        String bigDec = "{\"value\":\"" + HUGE_DECIMAL + "\"}";
        return Stream.of(
                dynamic("BigInteger field, integer", () -> JSONB.fromJson(bigInt, BigIntegerHolder.class)),
                dynamic("BigDecimal field, integer", () -> JSONB.fromJson(bigInt, BigDecimalHolder.class)),
                dynamic("BigDecimal field, decimal", () -> JSONB.fromJson(bigDec, BigDecimalHolder.class)),
                dynamic("Number field, integer", () -> JSONB.fromJson(bigInt, NumberHolder.class)),
                dynamic("JsonNumber field, integer", () -> JSONB.fromJson(bigInt, JsonNumberHolder.class)),
                dynamic("JsonNumber field, decimal", () -> JSONB.fromJson(bigDec, JsonNumberHolder.class))
        );
    }

    /**
     * The JSON-P provider's number length limit (Parsson {@code maxBigDecimalLength}, default 1100) is only enforced
     * in {@code JsonParser.getBigDecimal()}. Yasson reads the token with {@code getString()}, so a 5000 digit token
     * must still be rejected by Yasson itself, for bare numbers and for quoted strings.
     */
    @Test
    @Disabled("There exists no public JSON-P Implementation that supports a getBigDecimal limit")
    void jsonpNumberLimitIsNotBypassed() {
        String digits = "9".repeat(5_000);

        // Precondition: the provider on the classpath does enforce a limit when getBigDecimal() is used.
        try (JsonParser parser = Json.createParser(new StringReader(digits))) {
            parser.next();
            Assertions.assertThrows(RuntimeException.class, parser::getBigDecimal,
                                    "JSON-P provider does not limit getBigDecimal(); bypass cannot be demonstrated");
        }

        String bare = "{\"value\":" + digits + "}";
        String quoted = "{\"value\":\"" + digits + "\"}";
        Assertions.assertAll(
                () -> Assertions.assertThrows(JsonbException.class, () -> JSONB.fromJson(bare, BigDecimalHolder.class),
                                              "BigDecimal bare"),
                () -> Assertions.assertThrows(JsonbException.class, () -> JSONB.fromJson(bare, Map.class),
                                              "Map bare"),
                () -> Assertions.assertThrows(JsonbException.class, () -> JSONB.fromJson(quoted, BigIntegerHolder.class),
                                              "BigInteger quoted"),
                () -> Assertions.assertThrows(JsonbException.class, () -> JSONB.fromJson(quoted, JsonNumberHolder.class),
                                              "JsonNumber quoted"),
                () -> Assertions.assertThrows(JsonbException.class, () -> JSONB.fromJson("\"" + digits + "\"", JsonNumber.class),
                                              "JsonNumber root quoted")
        );
    }

    /** Many mid-sized tokens: the aggregate cost must not exceed the budget either. */
    @Test
    void manyMediumTokens() {
        String token = "9".repeat(1_000);
        StringBuilder sb = new StringBuilder("{\"values\":[");
        for (int i = 0; i < 2_000; i++) {
            sb.append(i == 0 ? "" : ",").append(token);
        }
        sb.append("]}");
        assertBounded("2000 x 1000 digits", () -> JSONB.fromJson(sb.toString(), BigDecimalListHolder.class));
    }

    /** Positive control: ordinary values, including the 19 digit literals used by the TCK, are unchanged. */
    @Test
    void normalSizedValuesAreUnchanged() {
        String int19 = "9223372036854775807";
        String dec100 = "1".repeat(50) + "." + "2".repeat(50);

        Assertions.assertEquals(new BigInteger(int19), JSONB.fromJson(int19, BigInteger.class));
        Assertions.assertEquals(new BigDecimal(dec100), JSONB.fromJson("\"" + dec100 + "\"", BigDecimal.class));
        Assertions.assertEquals(new BigDecimal(dec100), JSONB.fromJson(dec100, Number.class));
        Assertions.assertEquals(new BigDecimal(dec100), JSONB.fromJson(dec100, JsonNumber.class).bigDecimalValue());
        Assertions.assertEquals(new BigDecimal(dec100), JSONB.fromJson("\"" + dec100 + "\"", JsonNumber.class).bigDecimalValue());
        Assertions.assertEquals(new BigDecimal(dec100), JSONB.fromJson("{\"k\":" + dec100 + "}", Map.class).get("k"));
    }

    /** Prints growth so quadratic behaviour is visible: doubling the digits should not quadruple the time. */
    @Test
    void scalingReport() {
        for (int digits : new int[] {25_000, 50_000, 100_000, 200_000}) {
            String body = "{\"x\":" + "9".repeat(digits) + "}";
            long start = System.nanoTime();
            try {
                JSONB.fromJson(body, Map.class);
            } catch (JsonbException | NumberFormatException expected) {
                // rejected: expected
            }
            report(String.format("Map.class, %,d digits", digits), start);
        }
    }

}
