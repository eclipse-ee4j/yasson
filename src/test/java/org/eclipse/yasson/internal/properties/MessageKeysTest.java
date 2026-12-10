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

package org.eclipse.yasson.internal.properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Verifies that {@link MessageKeys} and {@code yasson-messages.properties} are in sync.
 */
public class MessageKeysTest {

    private static final String MESSAGES_RESOURCE = "yasson-messages.properties";

    private static Properties messages;

    @BeforeAll
    static void loadMessages() throws IOException {
        messages = new Properties();
        try (InputStream is = MessageKeys.class.getClassLoader().getResourceAsStream(MESSAGES_RESOURCE)) {
            assertNotNull(is, MESSAGES_RESOURCE + " not found on the classpath");
            try (Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                messages.load(reader);
            }
        }
    }

    @Test
    public void everyPropertyKeyHasEnum() {
        Set<String> enumKeys = Arrays.stream(MessageKeys.values())
                .map(MessageKeys::getKey)
                .collect(Collectors.toSet());

        Set<String> missingEnums = new TreeSet<>(messages.stringPropertyNames());
        missingEnums.removeAll(enumKeys);

        assertTrue(missingEnums.isEmpty(),
                   "Keys in " + MESSAGES_RESOURCE + " without a corresponding MessageKeys enum: " + missingEnums);
    }

    @Test
    public void everyEnumHasValidMessage() {
        Set<String> problems = new TreeSet<>();
        for (MessageKeys key : MessageKeys.values()) {
            String raw = messages.getProperty(key.getKey());
            if (raw == null || raw.trim().isEmpty()) {
                problems.add(key.name() + " (" + key.getKey() + ") has no message in " + MESSAGES_RESOURCE);
                continue;
            }
            try {
                String message = Messages.getMessage(key, Locale.ROOT);
                if (message == null || message.trim().isEmpty()) {
                    problems.add(key.name() + " (" + key.getKey() + ") resolved to an empty message");
                }
            } catch (RuntimeException e) {
                problems.add(key.name() + " (" + key.getKey() + ") failed to resolve: " + e);
            }
        }
        assertTrue(problems.isEmpty(), "MessageKeys enums without a valid message: " + problems);
    }

    @Test
    public void enumIsAlphabeticalByKey() {
        List<String> actual = Arrays.stream(MessageKeys.values())
                .map(MessageKeys::getKey)
                .collect(Collectors.toList());

        assertSortedByKey(actual, "MessageKeys enum");
    }

    @Test
    public void propertiesFileIsAlphabeticalByKey() throws IOException {
        assertSortedByKey(readKeysInFileOrder(), MESSAGES_RESOURCE);
    }

    private static void assertSortedByKey(List<String> actual, String source) {
        List<String> expected = new ArrayList<>(actual);
        expected.sort(String.CASE_INSENSITIVE_ORDER);

        for (int i = 0; i < actual.size(); i++) {
            assertEquals(expected.get(i), actual.get(i),
                         source + " is not alphabetical by key at position " + i + ". Expected order: " + expected);
        }
    }

    /**
     * Reads the keys of the properties file in the order they are declared, ignoring comments,
     * blank lines and continuation lines of multi-line values.
     */
    private static List<String> readKeysInFileOrder() throws IOException {
        List<String> keys = new ArrayList<>();
        try (InputStream is = MessageKeys.class.getClassLoader().getResourceAsStream(MESSAGES_RESOURCE);
                BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            boolean continuation = false;
            String line;
            while ((line = reader.readLine()) != null) {
                boolean wasContinuation = continuation;
                continuation = endsWithOddBackslashes(line);
                if (wasContinuation) {
                    continue;
                }
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!")) {
                    continuation = false;
                    continue;
                }
                int end = 0;
                while (end < trimmed.length() && "=: \t".indexOf(trimmed.charAt(end)) < 0) {
                    end++;
                }
                keys.add(trimmed.substring(0, end));
            }
        }
        return keys;
    }

    private static boolean endsWithOddBackslashes(String line) {
        int count = 0;
        for (int i = line.length() - 1; i >= 0 && line.charAt(i) == '\\'; i--) {
            count++;
        }
        return count % 2 == 1;
    }
}
