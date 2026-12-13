#!/usr/bin/env bash
# Runs every example from the article. Needs JDK 25 exactly: StableValues.java and
# StructuredConcurrency.java use preview APIs that changed in JDK 26, so they don't compile there.
set -euo pipefail
cd "$(dirname "$0")"

version=$(java -XshowSettings:properties -version 2>&1 | awk -F' = ' '/java.specification.version/ {print $2}')
if [ "$version" != "25" ]; then
  echo "This needs JDK 25, found Java $version" >&2
  exit 1
fi

section() { printf '\n==== %s ====\n' "$1"; }

section "JEP 512: compact source files"
java Hello.java
java Greeter.java Ada Linus
echo Duke | java AskName.java
echo

section "JEP 511: module imports"
java ModuleImports.java
java Ambiguous.java

section "JEP 513: flexible constructor bodies"
java FlexibleConstructors.java
# Early.java must NOT compile: it calls a method before super()
tmp=$(mktemp -d)
if javac -d "$tmp" Early.java; then
  echo "Early.java compiled, but it shouldn't" >&2
  exit 1
fi
rm -rf "$tmp"

section "JEP 507: primitive patterns (preview)"
java --enable-preview PrimitivePatterns.java

section "JEP 506: scoped values"
java ScopedValues.java

section "JEP 505: structured concurrency (preview)"
java --enable-preview StructuredConcurrency.java

section "JEP 502: stable values (preview)"
java --enable-preview StableValues.java

section "JEP 510: key derivation (HKDF)"
java Hkdf.java

section "JEP 470: PEM encodings (preview)"
java --enable-preview Pem.java
if command -v openssl >/dev/null; then
  openssl pkey -in private.pem -passin pass:'correct horse battery staple' -noout -text | head -1
fi

section "JEP 508: Vector API (incubator)"
java --add-modules jdk.incubator.vector Vectors.java

section "JEP 519: compact object headers"
java Headers.java
java -XX:+UseCompactObjectHeaders Headers.java

section "JEP 521: generational Shenandoah"
java -XX:+UseShenandoahGC -XX:ShenandoahGCMode=generational -Xlog:gc+init -version 2>&1 | grep 'Mode:'

section "JEP 514 + 515: AOT cache"
(
  cd aot
  rm -rf classes app.jar app.aot
  javac -d classes App.java
  jar --create --file app.jar --main-class App -C classes .
  java -XX:AOTCacheOutput=app.aot -Xlog:aot=error -jar app.jar
  java -XX:AOTCache=app.aot -jar app.jar
  ./measure.sh
)

section "JEP 509 + 520: JFR CPU-time profiling, method timing and tracing"
(
  cd jfr
  rm -rf classes
  javac -d classes Checkout.java
  java '-XX:StartFlightRecording=jdk.CPUTimeSample#enabled=true,jdk.CPUTimeSample#throttle=1ms,filename=cpu.jfr' \
    -Xlog:jfr+startup=off -cp classes Checkout
  jfr view --width 110 cpu-time-hot-methods cpu.jfr | head -9
  java '-XX:StartFlightRecording=method-timing=Checkout::lookupPrice,filename=timing.jfr' \
    -Xlog:jfr+startup=off -cp classes Checkout
  jfr view method-timing timing.jfr
)

section "Coming from Java 21"
(
  cd from-21
  java Unnamed.java
  java StreamGatherers.java
  java --enable-native-access=ALL-UNNAMED NativeCall.java
  rm -rf classes docs
  javac --release 21 -d classes Pinning.java
  java -Djdk.virtualThreadScheduler.parallelism=4 -cp classes Pinning
  if command -v docker >/dev/null; then
    docker run --rm -v "$PWD/classes:/p:ro" eclipse-temurin:21-jre java -Djdk.virtualThreadScheduler.parallelism=4 -cp /p Pinning
  fi
  javadoc -quiet -d docs Totals.java
  grep -c '<strong>Markdown</strong>' docs/Totals.html
)
