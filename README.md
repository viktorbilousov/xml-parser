# xml-parser

Lightweight, hand-written streaming XML parser for Kotlin/JVM. It reads XML documents that are embedded in text/log
streams (for example equipment logs where many `<?xml ...?>` documents follow each other), builds a simple immutable
tree of `XmlEntry` objects, and offers a small DSL to build and print such trees.

## Overview

| Block                   | Purpose                                                                                                   | Class                                   |
|-------------------------|-----------------------------------------------------------------------------------------------------------|-----------------------------------------|
| String parser           | Parse one XML document from a `String`.                                                                   | `XmlParser`                             |
| Stream deserializer     | `AStreamDeserializer<XmlEntry>` from `logs-processing`; reads the next XML document from any stream.       | `XmlRecordStreamDeserializer`           |
| Model                   | Tree node with name, text value, children, attributes and optional `<?xml ...?>` header attributes.       | `XmlEntry`                              |
| Builder DSL             | Build `XmlEntry` trees in code; convert a tree to a `Map`.                                                | `xml(...)`, `xmlParameter(...)`, `XmlEntry.toMap()` |

Characteristics (from the implementation):

- It is not based on a generic XML library: the deserializer scans characters using a `HistoryReader` from `toolbox`.
- Comments (`<!-- ... -->`) are skipped; attributes may use either quote character.
- Truncated input raises `UnfinishedObjectException`; `XmlParser.parse` wraps failures in `ParserExecutorException`.
- With `validateXml = true` (default in `XmlParser.parse`) close tags are checked against the open tag name.
- The `<?xml ... ?>` header attributes are stored in the record context under `XML-Schema` and attached to the root
  `XmlEntry` as `headerAttributes`.

## Coordinates and version

| Property     | Value            |
|--------------|------------------|
| Group        | `org.vib`        |
| Artifact     | `xml-parser`     |
| Version      | `1.0.0-SNAPSHOT` |
| Root package | `org.vib.parser.xml` |

```kotlin
dependencies {
    implementation("org.vib:xml-parser:1.0.0-SNAPSHOT")
}
```

The artifact is published to the local Maven repository (`publishToMavenLocal`); consumers need `mavenLocal()`.
Sources and Javadoc jars are published as well.

Dependencies (from `build.gradle.kts`, all `implementation`):

- `org.vib:toolbox:1.4-SNAPSHOT`
- `org.vib:logs-processing:1.3.1-SNAPSHOT`
- `org.vib:sml:2.0.0-SNAPSHOT`
- `org.slf4j:slf4j-api:2.0.17`, `kotlin("stdlib-jdk8")`

Because they are `implementation` dependencies, consumers that use types from these libraries (e.g.
`StreamReaderUtils`, `FStreamReader`) must declare them too.

## Requirements

- JDK 11 or newer; the build uses `kotlin { jvmToolchain(11) }`.
- Kotlin Gradle plugin `2.3.20`.
- Gradle: bundled wrapper (`gradle-wrapper.properties` points to Gradle `8.14.5`).
- The three sibling libraries above must be resolvable from `mavenLocal()` or through the composite build.

## Place in the composite build

`xml-parser` is one of eight modules composed by `includeBuild(...)` in the root `settings.gradle.kts` of the `parser`
workspace; each module is its own git repository with its own Gradle wrapper.

- Depends on: `toolbox`, `logs-processing`, `sml`.
- Used by: none of the other composite modules declare it as an internal dependency; it is a standalone consumer of the
  stream framework in `logs-processing`.

When built from the composite root, Gradle substitutes the sibling coordinates with their local sources.

## Project structure

```
xml-parser
├── build.gradle.kts / settings.gradle.kts
├── src/main/kotlin/org/vib/parser/xml
│   ├── XmlParser.kt                      String -> XmlEntry
│   ├── XmlRecordStreamDeserializer.kt    stream deserializer + ready-to-use configs
│   └── model
│       ├── XmlEntry.kt
│       └── builder   InlineFunctions.kt, XmlSectionBuilder.kt, XmlParameterBuilder.kt, XmlEntryBuilder.kt
├── src/main/resources                    example.xml, books.xml
└── src/test
    ├── kotlin/org/vib/parser/xml/XmlEntryStreamDeserializerTest.kt
    └── resources   xml/ (valid samples), broken-xml/ (invalid samples), eqc-F4VCO539_002.log, ...
```

## Key classes and APIs

### XmlParser

```kotlin
val entry: XmlEntry? = XmlParser.parse(xmlString)                       // validates close tags
val fast: XmlEntry?  = XmlParser.parse(xmlString, validateXml = false)  // skips close-tag name check
```

Example input from the unit tests:

```kotlin
val entry = XmlParser.parse("""
    <SERVICE type="L" size="11">
        <SERVICE_VERSION type="A">4.6.x</SERVICE_VERSION>
        <LAST_CALL type="D" nil="true"/>
    </SERVICE>
""".trimIndent())
```

### XmlEntry

Immutable node: `name`, `value`, `children`, `attributes`, `headerAttributes`. Derived flags: `isSection` (has
children, no value), `isEmptyValue` (`<TAG attr="v"/>`), `hasHeader`. Access: `entry["CHILD"]` returns the first
child with that name, `getItem("A", "B")` walks down the tree. `toString()` prints the node back as indented XML, which
the tests rely on to check that parsing followed by printing reproduces the source.

### Reading many documents from a log

`XmlRecordStreamDeserializer.configs` is a ready `StreamDeserializerConfiguration<XmlEntry>` that is applied to lines
containing `<?xml`. Plug it into a `logs-processing` stream reader (as the tests do):

```kotlin
val xmlReader = FStreamReader.create<XmlEntry> {
    addParser(XmlRecordStreamDeserializer.configs)
}

val entries: List<XmlEntry> =
    StreamReaderUtils.readAll(Input(xmlReader, DataSource.of(File("eqc-F4VCO539_002.log"))))
```

`XmlRecordStreamDeserializer(checkCloseTag = false)` can also be used directly via the `deserializeNext(reader, context)`
methods inherited from `AStreamDeserializer`.

### Builder DSL

```kotlin
val doc = xml("MESSAGE", header = mapOf("version" to "1.0", "encoding" to "UTF-8")) {
    parameter("CMD", "EVENT_REPORT", mapOf("type" to "A"))
    "MID" withParameter "F4VCO539"
    "CONTENTS" withSection {
        "ID" withParameter 1
    }
}
println(doc)           // indented XML with <?xml ...?> header
val map = doc.toMap()  // nested Map<String, Any>
```

Builder members: `parameter`, `section`, `add(entry)`, `attributes`, infix `withParameter`, `withSection`, `with`
(accepts values, lists, arrays, maps), and `from(map | pair | list)`.

## Build, test, publish

From the `xml-parser` directory (use `./gradlew` on non-Windows):

```bat
gradlew.bat build                    REM compile + tests + jars
gradlew.bat test                     REM unit tests (slf4j-simple at DEBUG level)
gradlew.bat benchmark                REM benchmark source set (src/benchmark/kotlin; none present yet)
gradlew.bat publishToMavenLocal      REM publish org.vib:xml-parser:1.0.0-SNAPSHOT
```

Because `logs-processing`, `sml` and `toolbox` are consumed as SNAPSHOTs, build and publish them first (or build from
the composite root); the workspace scripts `buildJars.bat` and `publishToMavenLocal.bat` do this in dependency order.

## Testing notes

- JUnit 5 (`junit-jupiter`, `junit-jupiter-params`) with Kotest assertions; `slf4j-simple` with
  `-Dorg.slf4j.simpleLogger.defaultLogLevel=debug` is set for the `test` task.
- `XmlEntryStreamDeserializerTest`:
  - parameterized round trip over the XML fixtures in `src/test/resources/xml` (parse then print must equal the source,
    ignoring whitespace);
  - parameterized check that broken XML fixtures throw `ParserExecutorException`;
  - truncation test: every nonempty proper prefix of a document must throw `ParserExecutorException`;
  - EOF, line-ending, blank-input, and reader-position checks;
  - reading many XML documents from `eqc-F4VCO539_002.log` and comparing their count with the number of `<?xml` lines.
- Tests load fixtures from the classpath, independent of the working directory.
