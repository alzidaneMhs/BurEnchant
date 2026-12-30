# Compatibility

Target range: Paper and Purpur 1.21 to 26.4.1, with one JAR.

The plugin compiles against the oldest API (1.21) and produces Java 21 bytecode. `./gradlew
apiCompatibility` additionally compiles the sources against newer APIs. That finds API that was removed
or changed in the source, but it does not prove that the plugin runs there.

| Version | Java | Compiles | Paper startup | Purpur startup |
|---|---|---|---|---|
| 1.21 | 21 | Yes | Not tested | Not tested |
| 1.21.1 | 21 | Not checked; unit tests use this API | Not tested | Not tested |
| 1.21.4 | 21 | Yes | Not tested | Not tested |
| 1.21.11 | 21 | Yes | Not tested | Not tested |
| 26.3 | 25 | Not checked | Not tested | Not tested |
| 26.4.1 | 25 | Yes | Not tested | Not tested |

Use the newest build of a version. The first builds of 1.21 may lack API that the plugin needs to read items.

A version is only advertised as supported after a real server start.
