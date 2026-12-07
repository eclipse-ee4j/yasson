---
layout: default
title: Security hardening
permalink: /dev/security/
---

# Security hardening

Applications that deserialize untrusted JSON should use a patched Yasson release and choose input limits that fit their data. The JSON Processing (JSON-P) provider can limit how deeply a document nests arrays and objects. Yasson can limit the cost of converting numeric input to Java objects.

## Choose a patched release

| Yasson line | First release with big-number limits (CVE-2026-137408) | First release with formatted-number synchronization (CVE-2026-132043) |
| --- | --- | --- |
| 3.0.x | 3.0.7 | 3.0.6 |
| 2.0.x | 2.0.5 | Unaffected |
| 1.0.x | 1.0.12 | Unaffected |

For the releases listed above, the Maven group ID is `org.eclipse.yasson` and the artifact ID is `yasson`. When upgrading from 2.0.4 or 1.0.11, update the group ID as well as the version. In a managed runtime, verify which Yasson and JSON-P implementations the application actually loads. [CVE-2026-137408](https://www.cve.org/CVERecord?id=CVE-2026-137408) and [CVE-2026-132043](https://www.cve.org/CVERecord?id=CVE-2026-132043)

## Limit nesting depth with Eclipse Parsson

When Yasson binds JSON to `Object.class`, the JSON-P parser reads the structure and Yasson binds nested arrays to lists and nested objects to maps. In the case reported against Yasson 3.0.6, these binding calls recurse on the request thread. Parsson introduced a shared depth counter for arrays and objects in versions 1.0.4 and 1.1.3 on their respective release lines. The default threshold is 1,000. A thread can exhaust its Java stack before parsing reaches that limit. The available stack depends on the JVM's thread stack size, the application call path and the binding code invoked for each level. [Yasson issue #816](https://github.com/eclipse-ee4j/yasson/issues/816) and [Yasson's untyped deserializer](https://github.com/eclipse-ee4j/yasson/blob/3.0.6/src/main/java/org/eclipse/yasson/internal/deserializer/types/ObjectTypeDeserializer.java)

If the application uses Parsson, set a positive depth limit at JVM startup. For example, an application with shallow request documents might evaluate this setting:

```text
-Dorg.eclipse.parsson.maxDepth=64
```

Choose a value that accommodates the deepest valid request and leaves stack headroom on the actual request path. Parsson rejects further nesting when its depth counter **reaches** the configured value. Treat 64 as an example rejection threshold. [Parsson parser depth check](https://github.com/eclipse-ee4j/parsson/blob/1.1.9/impl/src/main/java/org/eclipse/parsson/JsonParserImpl.java)

The system property supplies a JVM-wide default for Parsson contexts. An explicit Parsson factory setting takes precedence. In Yasson 3.0.6 and 3.0.7, putting this key in `JsonbConfig` does not forward it to the JSON-P parser factory. If the runtime supplies another JSON-P provider, consult that provider's configuration. [Parsson configuration lookup](https://github.com/eclipse-ee4j/parsson/blob/1.1.9/impl/src/main/java/org/eclipse/parsson/JsonContext.java) and [Yasson parser factory configuration](https://github.com/eclipse-ee4j/yasson/blob/3.0.7/src/main/java/org/eclipse/yasson/internal/JsonbContext.java)

Verify the setting through the application's normal deserialization entry point, using its deployed JVM options, provider and target types. Check that the deepest supported document succeeds and that a small test document just beyond the chosen limit produces a controlled input error. Include arrays, objects and mixed nesting if the endpoint accepts all three. For an HTTP endpoint, map a depth-limit rejection to an appropriate client error. A lower limit mitigates the stack risk on the tested path. The numeric security fixes below do not change this nesting threshold.

## Limit big-number conversion

CVE-2026-137408 concerns CPU consumption while converting oversized numeric input. It affects explicit big-number targets and paths that infer numeric types, including values bound to `Object`. The fixed releases enforce the following defaults in Yasson. [CVE-2026-137408](https://www.cve.org/CVERecord?id=CVE-2026-137408)

| Yasson property | Default | What it limits |
| --- | ---: | --- |
| `yasson.max-big-number-length` | 1,100 | Number of characters in input converted to a `BigInteger` or `BigDecimal` |
| `yasson.max-big-number-scale` | 100,000 | Absolute scale of a `BigDecimal`, including scale implied by an exponent |

The defaults apply on upgrade. To use tighter limits for a particular binding instance, pass integer values in its `JsonbConfig`. For example:

```java
JsonbConfig config = new JsonbConfig()
        .setProperty("yasson.max-big-number-length", 128)
        .setProperty("yasson.max-big-number-scale", 32);
Jsonb jsonb = JsonbBuilder.create(config);
```

The same keys are available as JVM system properties. Choose limits that accommodate legitimate precision and exponent ranges. For example, when bound to a `BigDecimal`, the JSON string `"1E999999"` has a scale of -999,999 and exceeds the default absolute scale limit despite its short length. [Yasson big-number checks](https://github.com/eclipse-ee4j/yasson/blob/3.0.7/src/main/java/org/eclipse/yasson/internal/deserializer/types/BigNumberLimits.java)

### Limit big-number conversion in Parsson

Jakarta JSON Processing distinguishes a JSON number such as `12.50` from a JSON string such as `"12.50"`. Yasson can bind either to a Java numeric property and can interpret formatted strings using `@JsonbNumberFormat`. These binding rules are outside the scope of JSON-P. Yasson therefore reads the input text and performs those conversions itself, enforcing its own limits.

**If your application also uses Parsson directly, configure numeric limits at both layers.** Keep the Yasson settings above for JSON-B binding. For direct JSON-P operations, set the following Parsson properties on the JSON-P factory your code uses, or supply them as JVM system properties at startup.

| Parsson 1.1.9 property | Default | Where it applies |
| --- | ---: | --- |
| `org.eclipse.parsson.maxBigDecimalLength` | 1,100 | Limits the number of source characters Parsson parses into a `BigDecimal`. |
| `org.eclipse.parsson.maxBigIntegerScale` | 100,000 | Limits the absolute scale of the source decimal when `JsonNumber.bigIntegerValue()` or `bigIntegerValueExact()` converts it to a `BigInteger`. |

Choose each scale limit for the operation it protects. Yasson checks input length when parsing either a `BigInteger` or a `BigDecimal` and checks absolute scale when parsing a `BigDecimal`. Parsson checks length when parsing a `BigDecimal` and checks the source decimal's absolute scale when converting a `JsonNumber` to a `BigInteger`. [Parsson numeric properties](https://github.com/eclipse-ee4j/parsson/blob/1.1.9/impl/src/main/java/org/eclipse/parsson/api/JsonConfig.java)

## Use a patched formatter when sharing Jsonb instances

In Yasson 3.0 through 3.0.5, concurrent requests sharing a `Jsonb` instance could parse a property annotated with `@JsonbNumberFormat` using the same mutable formatter. A request could receive an incorrect number, including a value from another request, or fail with an exception. Starting with 3.0.6, Yasson synchronizes access to the shared formatter during parsing and formatting. Upgrading applies the fix without configuration changes. [CVE-2026-132043](https://www.cve.org/CVERecord?id=CVE-2026-132043) and [Yasson PR #813](https://github.com/eclipse-ee4j/yasson/pull/813)
