# Code for "Java 25 for Kotlin Developers"

One file per feature from the article, plus the AOT cache and JFR demos in their own folders. The
examples are written for **JDK 25**, and `run-all.sh` refuses any other version: `StableValues.java`
and `StructuredConcurrency.java` use preview APIs that changed in JDK 26, so they don't compile
there.

```bash
./run-all.sh
```

`run-all.sh` checks the Java version, then runs every Java example in the order of the article,
except `TlsKeyExchange.java`, which needs the network.

| File                           | JEP      | Run with                                                  |
| ------------------------------ | -------- | --------------------------------------------------------- |
| `Hello.java`                   | 512      | `java Hello.java`                                         |
| `Greeter.java`                 | 512      | `java Greeter.java Ada Linus`                             |
| `AskName.java`                 | 512      | `echo Duke \| java AskName.java`                          |
| `ModuleImports.java`           | 511      | `java ModuleImports.java`                                 |
| `Ambiguous.java`               | 511      | `java Ambiguous.java` (delete line 3 to see the error)    |
| `FlexibleConstructors.java`    | 513      | `java FlexibleConstructors.java`                          |
| `Early.java`                   | 513      | `javac -d out Early.java` (doesn't compile, on purpose)   |
| `ConstructorTrap.kt`           | 513      | paste into any Kotlin project (tested with Kotlin 2.5.0)  |
| `PrimitivePatterns.java`       | 507      | `java --enable-preview PrimitivePatterns.java`            |
| `ScopedValues.java`            | 506      | `java ScopedValues.java`                                  |
| `StructuredConcurrency.java`   | 505      | `java --enable-preview StructuredConcurrency.java`        |
| `StableValues.java`            | 502      | `java --enable-preview StableValues.java`                 |
| `Hkdf.java`                    | 510      | `java Hkdf.java`                                          |
| `Pem.java`                     | 470      | `java --enable-preview Pem.java` (writes `private.pem`)   |
| `Vectors.java`                 | 508      | `java --add-modules jdk.incubator.vector Vectors.java`    |
| `Headers.java`                 | 519      | `java -XX:+UseCompactObjectHeaders Headers.java`          |
| `aot/`                         | 514, 515 | see below                                                 |
| `jfr/Checkout.java`            | 509, 520 | see below                                                 |
| `TlsKeyExchange.java`          | 527      | see below; sends one request to `www.cloudflare.com`      |
| `from-21/Unnamed.java`         | 456      | `java Unnamed.java`                                       |
| `from-21/StreamGatherers.java` | 485      | `java StreamGatherers.java`                               |
| `from-21/NativeCall.java`      | 454      | `java --enable-native-access=ALL-UNNAMED NativeCall.java` |
| `from-21/Pinning.java`         | 491      | see below                                                 |
| `from-21/Totals.java`          | 467      | `javadoc -d docs Totals.java`                             |

## AOT cache

The cache only accepts classes from JAR files, so build one first:

```bash
cd aot
javac -d classes App.java
jar --create --file app.jar --main-class App -C classes .
java -XX:AOTCacheOutput=app.aot -jar app.jar   # training run, writes app.aot
java -XX:AOTCache=app.aot -jar app.jar         # production run
./measure.sh                                   # average startup without and with the cache
```

`Dockerfile` builds the cache inside a `eclipse-temurin:25.0.5.1_2-jre-alpine` image, so the JDK
that builds the cache is the one that runs it: `docker build -t java25-aot-demo .` after building
`app.jar`.

## JFR

```bash
cd jfr
javac -d classes Checkout.java
java '-XX:StartFlightRecording=jdk.CPUTimeSample#enabled=true,jdk.CPUTimeSample#throttle=1ms,filename=cpu.jfr' -cp classes Checkout
jfr view cpu-time-hot-methods cpu.jfr
java '-XX:StartFlightRecording=method-timing=Checkout::lookupPrice,filename=timing.jfr' -cp classes Checkout
jfr view method-timing timing.jfr
```

CPU-time profiling (JEP 509) works on Linux only.

## Post-quantum TLS

`TlsKeyExchange.java` prints the TLS key exchange Cloudflare's trace page reports. JDK 25.0.5 and
later print `kex=X25519MLKEM768`; earlier 25 updates print `kex=X25519`:

```bash
javac -d kex TlsKeyExchange.java
java -cp kex TlsKeyExchange
docker run --rm -v "$PWD/kex:/k:ro" eclipse-temurin:25.0.5.1_2-jre-alpine java -cp /k TlsKeyExchange
```

Behind a proxy that inspects TLS, the result describes the proxy's connection, not your JVM's.

## Coming from Java 21

The `from-21` folder has the Java 22–24 features from the article's last part. `Pinning.java`
compares virtual threads blocking inside `synchronized` on Java 21 and 25, so it's compiled for 21:

```bash
cd from-21
javac --release 21 -d classes Pinning.java
java -Djdk.virtualThreadScheduler.parallelism=4 -cp classes Pinning
docker run --rm -v "$PWD/classes:/p:ro" eclipse-temurin:21-jre java -Djdk.virtualThreadScheduler.parallelism=4 -cp /p Pinning
```
