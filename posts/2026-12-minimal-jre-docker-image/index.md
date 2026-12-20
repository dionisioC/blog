# Minimal Java 25 Docker Image: jlink, Distroless and Vulnerability Scanning

This post builds a small Docker image for a Spring Boot service on Java 25. The jar is split into
layers so Docker can cache the parts that rarely change, the Java runtime is cut down with `jlink`
to the modules the application uses, and the image that ships is based on Google's distroless Debian
image, which has no shell and no package manager.

On the official Temurin JRE (Java Runtime Environment) image, the same service is a 352 MB image,
and two vulnerability scanners report 59 and 80 findings in it (a finding is a package matched to a
known vulnerability). The image built here is 113 MB, and both scanners report 11, none of which had
a fixed version when I scanned. I also found a problem with the scanners themselves: when I built
the image with an outdated Java runtime, one of them reported 75 findings in that runtime, and the
other, Trivy, a widely used open source scanner, didn't report any.

The same method works on Java 21 with four small changes. Where something is different, a **Java
21** note explains it and gives the fix. The most important one is that on Java 21 the cut-down
runtime can't open a TLS (Transport Layer Security) connection to GitHub, Google or Maven Central
unless you add one module, and nothing tells you that it's missing.

The application, three Dockerfiles and the scan script are in
[the companion folder](https://github.com/dionisioC/blog/tree/main/posts/2026-12-minimal-jre-docker-image/code).
All the numbers are from 19 December 2026, on x86-64 Linux, except the file ownership check, which
is from 20 December. Vulnerability counts change every day, so yours will be different.

---

## What I Used

| Tool                       | Version                                                                                           |
| -------------------------- | ------------------------------------------------------------------------------------------------- |
| Docker Engine              | 29.10.2, with the containerd image store                                                          |
| JDK (Java Development Kit) | Eclipse Temurin 25.0.5.1+2, and 21.0.13.1+2 for the Java 21 notes, both released 18 November 2026 |
| Spring Boot                | 4.2.1, with Kotlin 2.5.0 and Gradle 9.9.4                                                         |
| Trivy                      | 0.77.0, vulnerability database updated 19 December 2026 at 13:11 UTC                              |
| Grype                      | 0.124.0, vulnerability database built 19 December 2026 at 06:18 UTC                               |
| Syft                       | 1.58.0                                                                                            |

Trivy (by Aqua Security) and Grype (by Anchore) look for packages with known CVEs (Common
Vulnerabilities and Exposures, the public IDs given to known vulnerabilities) in container images.
Syft, also by Anchore, lists what an image contains, and Grype uses it internally. I ran all three
from their own Docker images, pinned by digest, for reasons I explain in the Dockerfile section.

---

## The Application

The application is a small Spring Boot 4.2.1 service written in Kotlin and built with Gradle.
Besides `/hello`, it has a second endpoint that I added on purpose, because it only works if the
runtime includes a module that `jdeps` can't detect:

```kotlin
@RestController
class HelloController {

    @GetMapping("/hello")
    fun hello(): String = GREETING

    @GetMapping("/day")
    fun day(@RequestParam(defaultValue = "es") lang: String): String =
        CHRISTMAS_2026.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag(lang))

    companion object {
        const val GREETING = "hello world"
        private val CHRISTMAS_2026: LocalDate = LocalDate.of(2026, 12, 25)
    }
}
```

`/day?lang=es` returns the day of the week of Christmas 2026 in Spanish, `viernes`. Two details of
the Gradle build matter later for the image. `bootJar` always writes the jar to
`build/libs/app.jar`, so the Dockerfile doesn't need a wildcard to find it. And
`gradle-wrapper.properties` includes `distributionSha256Sum`, which makes the wrapper refuse a
Gradle download whose SHA-256 checksum doesn't match the published one.

> **Java 21:** the build compiles for Java 25, so inside a Java 21 JDK image Gradle fails with
> `Cannot find a Java installation on your machine (...) matching: {languageVersion=25, ...}`.
> Compile for 21 instead, with `jvmToolchain(21)`. The companion build reads the version from a
> Gradle property, so `Dockerfile.java21` runs `./gradlew --no-daemon -PjavaVersion=21 bootJar`.

---

## Splitting the Jar Into Layers

A Spring Boot jar contains an index, `layers.idx`, that groups its contents by how often they
change. After `./gradlew bootJar`, you can list the groups:

```bash
docker run --rm -v "$PWD/build/libs:/in:ro" eclipse-temurin:25.0.5.1_2-jdk-noble \
    java -Djarmode=tools -jar /in/app.jar list-layers
```

```text
dependencies
spring-boot-loader
snapshot-dependencies
application
```

`extract --layers` writes each group to its own folder, and the Dockerfile copies each folder with a
separate `COPY`, so each one becomes an image layer. `extract` also has a `--launcher` option, which
extracts Spring Boot's launcher so that the image starts `JarLauncher`. Spring Boot's current
[Dockerfile documentation](https://docs.spring.io/spring-boot/reference/packaging/container-images/dockerfiles.html)
doesn't use it. It starts a small `application.jar` that references the extracted libraries, with a
plain `java -jar`, and I did the same.

To check that the layers help, I changed the greeting string, rebuilt the image and compared both
versions layer by layer. 19 of the 20 layers had the same digest, including the 67.7 MB runtime and
the 26.2 MB of dependencies. Only the 16.4 kB application layer changed, so a registry or a node
that already has the previous version only has to receive that one layer, in compressed form. The
runtime layer stays cached because of the way the Dockerfile splits its stages, which I explain in
the Dockerfile section.

---

## Cutting Down the Runtime With jlink

`jlink` builds a Java runtime with only the modules you give it and the modules they require.
`jdeps` reads compiled classes and lists the JDK modules they use, which gives jlink its list.

### What jdeps Finds

The `modules` stage of the Dockerfile runs this against the extracted jars:

```bash
jdeps --multi-release 25 --ignore-missing-deps --print-module-deps \
    --class-path 'extracted/dependencies/lib/*' extracted/application/application.jar
```

`--multi-release 25` reads the Java 25 version of the classes in multi-release jars (jars that carry
different classes for different Java versions). `--ignore-missing-deps` skips references to classes
that aren't on the class path, like those in the optional libraries that Spring Boot supports. It
skips every missing class, though, so it would also hide a jar that's missing by mistake.
`--print-module-deps` prints a comma-separated list that jlink can use directly. The build then adds
one module to that list, `jdk.localedata` (explained below), and prints the result:

```bash
docker build --progress=plain --no-cache-filter modules -t minimal-jre . 2>&1 | grep 'java\.base'
```

```text
#16 3.521 java.base,java.compiler,java.desktop,java.instrument,java.management,java.naming,java.net.http,java.prefs,java.scripting,java.security.jgss,java.sql,jdk.jfr,jdk.unsupported,jdk.localedata
```

These are the 14 modules the build gives jlink. jlink adds the modules they require, such as
`java.xml` and `java.logging`, so the runtime has 19.

The class path is quoted so that jdeps expands the `*` itself. Without the quotes, the shell expands
`lib/*` into many arguments, and jdeps treats most of the jars as input to analyze instead of as the
class path. I tried both ways, and two other variations, on Java 25, and all of them gave the same
13 modules, but the quoted form seems to be the safer choice.

> **Java 21:** use `--multi-release 21`. jdeps 21 accepts 25 without a warning, but then it reads
> classes that a Java 21 runtime never loads: `jackson-core` has classes for Java 23, and
> `spring-core` for Java 24. For this app the result was the same 13 modules either way, but it
> seems better to let jdeps read the classes that will actually run.

The Temurin 25 image doesn't have the `jmods/` folder that jlink used to need:

```bash
docker run --rm eclipse-temurin:25.0.5.1_2-jdk-noble ls /opt/java/openjdk
```

```text
bin
conf
include
legal
lib
man
NOTICE
release
```

jlink still works, because this JDK is built to link from its own runtime image, which
[JEP 493](https://openjdk.org/jeps/493) (JDK Enhancement Proposal 493) made possible in JDK 24. This
has a side effect on corporate networks that I cover near the end.

> **Java 21:** Temurin's Java 21 JDK still has `jmods/` and jlink uses it, so that side effect
> doesn't apply.

### jdeps Exits With 0 When a File Is Missing

In my first build the jar had a different name, so jdeps got a path that didn't exist. This
reproduces what happened:

```bash
docker run --rm eclipse-temurin:25.0.5.1_2-jdk-noble \
    sh -c 'jdeps --print-module-deps /no/such.jar; echo "exit code $?"'
```

```text
Warning: Path does not exist: /no/such.jar

exit code 0
```

jdeps prints the warning to standard output and exits with 0, so `jdeps ... > jdeps.txt` succeeds
and the warning ends up in the module list. In my case jlink then failed with
`Error: Module Warning: Path does not exist: extracted/application/application.jar not found`, so at
least I noticed, but the exit code won't tell you. That's why the Dockerfile prints `modules.txt` in
the build log, so you can read it.

### What jdeps Can't See

jdeps follows references between classes, so it can't see anything that a program looks up by name
at run time. That includes classes loaded through reflection and service providers, the
implementations that Java finds through `ServiceLoader`, its plug-in mechanism. Locale data is
loaded that way. The app gets the language from the request, and the Spanish day names are in
`jdk.localedata`, a module that no class refers to. This is what `/day` returns on three different
runtimes:

| `lang` | Full JRE | jlink, jdeps modules only | jlink, plus `jdk.localedata` for `en,es` |
| ------ | -------- | ------------------------- | ---------------------------------------- |
| `en`   | Friday   | Friday                    | Friday                                   |
| `es`   | viernes  | Fri                       | viernes                                  |
| `fr`   | vendredi | Fri                       | Fri                                      |
| `de`   | Freitag  | Fri                       | Fri                                      |
| `ja`   | 金曜日   | Fri                       | Fri                                      |

There's no exception and nothing in the log. Without the module, the runtime falls back to the
default locale data, and a Spanish user gets `Fri`. The unit test still passes because it runs on
the full JDK, so the only way to find this is to test the image itself.

jlink can help you find candidates. Given a list of service types, `--suggest-providers` prints the
modules that implement them:

```bash
docker run --rm eclipse-temurin:25.0.5.1_2-jdk-noble jlink --add-modules java.base \
    --suggest-providers java.nio.charset.spi.CharsetProvider,java.nio.file.spi.FileSystemProvider,javax.naming.spi.InitialContextFactory,sun.util.locale.provider.LocaleDataMetaInfo
```

```text

Suggested providers:
  jdk.charsets provides java.nio.charset.spi.CharsetProvider used by java.base
  java.base provides java.nio.file.spi.FileSystemProvider used by java.base
  jdk.zipfs provides java.nio.file.spi.FileSystemProvider used by java.base
  jdk.naming.dns provides javax.naming.spi.InitialContextFactory used by java.naming
  jdk.naming.rmi provides javax.naming.spi.InitialContextFactory used by java.naming
  jdk.localedata provides sun.util.locale.provider.LocaleDataMetaInfo used by java.base
```

For a server application, these are the ones to check: `jdk.localedata` (dates, numbers and currency
names beyond English), `jdk.charsets` (character encodings beyond the common ones), `jdk.zipfs`
(opening a zip file as a file system) and `jdk.naming.dns` (DNS lookups through JNDI, the Java
Naming and Directory Interface).

### Java 21 and `jdk.crypto.ec`

In Java 21, elliptic-curve cryptography, which most TLS connections use, is a security provider in
its own module:

```bash
docker run --rm eclipse-temurin:21.0.13.1_2-jdk-noble java --describe-module jdk.crypto.ec
```

```text
jdk.crypto.ec@21.0.13.1
requires java.base mandated
provides java.security.Provider with sun.security.ec.SunEC
contains sun.security.ec
contains sun.security.ec.ed
contains sun.security.ec.point
```

Java loads security providers as services too, so no class refers to the module and jdeps doesn't
list it. To see what happens without it, build the Java 21 image with `EXTRA_MODULES` overridden,
since that's where `Dockerfile.java21` adds the module:

```bash
docker build -f Dockerfile.java21 --build-arg EXTRA_MODULES=jdk.localedata \
    -t minimal-jre:21-no-ec .
```

The image builds, starts and returns `viernes` for `/day?lang=es`, so everything looks fine. To test
TLS you can use `keytool`, which can run a handshake and is in the runtime built here, because it's
part of `java.base`. This loop opens one connection to each of seven servers that a Java service
might call:

```bash
for host in github.com www.google.com repo1.maven.org registry-1.docker.io \
    s3.amazonaws.com login.microsoftonline.com www.cloudflare.com; do
  printf '%-26s' "$host"
  docker run --rm --entrypoint /opt/jre/bin/keytool minimal-jre:21-no-ec \
      -printcert -sslserver "$host:443" 2>&1 | grep -m1 -oE 'Owner: CN=[^,]*|keytool error.*'
done
```

```text
github.com                keytool error: java.lang.Exception: No certificate from the SSL server
www.google.com            keytool error: java.lang.Exception: No certificate from the SSL server
repo1.maven.org           keytool error: java.lang.Exception: No certificate from the SSL server
registry-1.docker.io      keytool error: java.lang.Exception: No certificate from the SSL server
s3.amazonaws.com          keytool error: java.lang.Exception: No certificate from the SSL server
login.microsoftonline.com keytool error: java.lang.Exception: No certificate from the SSL server
www.cloudflare.com        keytool error: java.lang.Exception: No certificate from the SSL server
```

All seven handshakes fail. The debug log shows why:

```bash
docker run --rm --entrypoint /opt/jre/bin/keytool minimal-jre:21-no-ec \
    -J-Djavax.net.debug=ssl:handshake -printcert -sslserver github.com:443 2>&1 \
    | grep -oE 'Algorithm x25519 not available|Received fatal alert: [a-z_]+' | sort -u
```

```text
Algorithm x25519 not available
Received fatal alert: handshake_failure
```

Without elliptic curves, the only key exchange the client can offer is finite-field Diffie-Hellman,
an older method that these servers don't accept. Adding the module fixes it. Build with the default
from the file, `EXTRA_MODULES=jdk.localedata,jdk.crypto.ec`:

```bash
docker build -f Dockerfile.java21 -t minimal-jre:21 .
```

With `minimal-jre:21`, the same loop gets a certificate from all seven servers. As with the locale
data, the unit tests can't catch this, because they run on the full JDK.

Java 25 doesn't need this. The module still exists, but it's empty, and the provider is in
`java.base`:

```bash
docker run --rm eclipse-temurin:25.0.5.1_2-jdk-noble java --describe-module jdk.crypto.ec
```

```text
jdk.crypto.ec@25.0.5.1
requires java.base mandated
```

### Sizes

These are the sizes of the linked runtime, from `du -sm` (in MiB). All of them use
`--strip-debug --no-man-pages --no-header-files`, which remove debug information, manual pages and C
header files that a server doesn't need:

| jlink run                                            | Size (MiB) |
| ---------------------------------------------------- | ---------- |
| The 13 jdeps modules, `--compress=zip-6`             | 65         |
| The same, without compression                        | 97         |
| Plus `jdk.localedata` with every locale              | 75         |
| Plus `jdk.localedata` with `--include-locales=en,es` | 65         |
| The `en,es` runtime plus `--generate-cds-archive`    | 93         |
| The whole JDK, for comparison                        | 253        |

The older `--compress 2` gives the same 65 MiB, but it prints a deprecation warning.

`--strip-debug` removes the source file names, line numbers and local variable names from the JDK's
classes, so JDK frames in a stack trace show `java.base/java.lang.Integer.parseInt(Unknown Source)`
instead of `java.base/java.lang.Integer.parseInt(Integer.java:565)`. The frames from your own code
and from the libraries in the jar keep their line numbers, because only the JDK goes through jlink.

CDS (class data sharing) stores the JDK's core classes already parsed, so the JVM (Java virtual
machine) can map them at startup instead of loading them one by one. The Temurin JDK image includes
CDS archives, but jlink only creates them if you pass `--generate-cds-archive`, and that added two
files of 14.4 and 14.7 MB (the second one is for heaps of 32 GiB and more). I measured startup with
the app limited to two CPUs (processors), five runs each. The median was 2.57 s with the archives,
2.71 s without them, and 2.66 s for the stock Temurin JRE image. Saving 0.14 s didn't seem worth 7.8
MB more to pull (79.3 against 71.5 MB compressed), so I left the archives out. If startup time
matters to you, Spring Boot's documentation describes an
[AOT (ahead-of-time) cache](https://docs.spring.io/spring-boot/reference/packaging/aot-cache.html)
for Java 25 and later, which I haven't measured.

> **Java 21:** there's no AOT cache. `java -XX:AOTCache=app.aot` stops with
> `Unrecognized VM option 'AOTCache=app.aot'`. jlink 21's `--generate-cds-archive` writes the same
> two archives as on 25.

---

## The Dockerfile

This is the complete Dockerfile from the companion folder:

```dockerfile
# A Java 25 runtime linked down to the modules this app uses, on a base with no shell and no
# package manager. Build: docker build -t minimal-jre .

# Both base images are pinned by digest: a tag can be moved to other bytes, a digest can't. The tag
# stays for people and update bots, and Docker pulls by digest.
#
# BASE is the image that ships: distroless, with glibc, CA certificates, time zone data and a
# nonroot user, but no shell and no package manager. For a copy with a shell, build with
# --build-arg BASE=debian:13-slim@sha256:353279db7fe205451ab3aaf24621c31ce51c344b72fc8a1e9e8003dc03833747
ARG BASE=gcr.io/distroless/base-nossl-debian13:nonroot@sha256:a6d287ece9070d33e24682f426e24c95f3ee30ca5a5ffc0826d6be87aba0441b
FROM eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:0538ad255ad3893e3598b0b46f0314ae258481d483428c28f0ec3743602ac210 AS jdk

# 1. Build the jar with the project's own Gradle wrapper, which checks the distribution's SHA-256.
FROM jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
COPY src src
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon bootJar

# 2. Split the jar into layers, then list the JDK modules its bytecode refers to.
FROM jdk AS modules
WORKDIR /work
COPY --from=build /src/build/libs/app.jar application.jar
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted
# jdeps only sees modules that classes name. EXTRA_MODULES holds the ones found another way:
# jdk.localedata, because the app formats dates in Spanish and that data is loaded as a service.
ARG EXTRA_MODULES=jdk.localedata
RUN jdeps --multi-release 25 --ignore-missing-deps --print-module-deps \
        --class-path 'extracted/dependencies/lib/*' extracted/application/application.jar > jdeps.txt \
 && echo "$(cat jdeps.txt),${EXTRA_MODULES}" > modules.txt \
 && cat modules.txt

# 3. Link the runtime. Only modules.txt comes in, so this step and its layer stay cached until the
#    module list changes, however often the application code does.
FROM jdk AS jre
COPY --from=modules /work/modules.txt /tmp/modules.txt
RUN jlink --add-modules "$(cat /tmp/modules.txt)" --include-locales=en,es \
        --strip-debug --no-man-pages --no-header-files --compress=zip-6 \
        --output /jre

# 4. The image that ships.
FROM ${BASE}
# WORKDIR creates /app as the current user, 65532 in the distroless base. Root has to create it,
# or the app could replace its own jars.
USER 0:0
COPY --from=jre /jre /opt/jre
WORKDIR /app
COPY --from=modules /work/extracted/dependencies/ ./
COPY --from=modules /work/extracted/spring-boot-loader/ ./
COPY --from=modules /work/extracted/snapshot-dependencies/ ./
COPY --from=modules /work/extracted/application/ ./
# Everything above belongs to root: the app can read its code and its runtime, never rewrite them.
# A numeric user lets Kubernetes check runAsNonRoot without reading /etc/passwd.
USER 65532:65532
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["/opt/jre/bin/java", "-jar", "application.jar"]
```

Build it twice. The second build uses the `BASE` argument to make the same image on Debian 13 slim,
which has a shell. A few of the tests below need one:

```bash
docker build -t minimal-jre .
docker build -t minimal-jre:debian-slim \
    --build-arg BASE=debian:13-slim@sha256:353279db7fe205451ab3aaf24621c31ce51c344b72fc8a1e9e8003dc03833747 .
```

> **Java 21:** `Dockerfile.java21` is this file with four lines changed: the JDK image
> (`eclipse-temurin:21.0.13.1_2-jdk-noble`, pinned by digest), `-PjavaVersion=21`,
> `--multi-release 21`, and `jdk.crypto.ec` added to `EXTRA_MODULES`. I ran the checks from the next
> section on the Java 21 image (the endpoints and the locale fallback, the clean stop, the memory
> settings and the read-only run), and the scans too, and got the same results. The image is 110.3
> MB uncompressed and 69.9 MB compressed, against 113.4 and 71.5 MB on Java 25.

Some of the choices in this file need an explanation.

### Pinned Base Images

With `FROM image:tag@sha256:...`, Docker pulls the exact bytes behind that digest, even if the tag
is later moved to something else. The tag is still useful for people, and for update bots such as
Renovate or Dependabot, which can update the tag and the digest together in a pull request. This
matters for scanners too. In March 2026, attackers with stolen credentials published a malicious
Trivy 0.69.4 release, including its container images, and later malicious 0.69.5 and 0.69.6 images
on Docker Hub. Trivy's
[security advisory](https://github.com/aquasecurity/trivy/security/advisories/GHSA-69fq-xp46-6x23)
lists "trivy images referenced by digest" among the setups that weren't affected. The scan script
pins Trivy and Grype the same way, and the SBOM example below pins Syft.

### Five Stages

`jdk` names the pinned JDK image once, for the three stages that use it. `build` compiles the app,
`modules` extracts the layers and runs jdeps, `jre` runs jlink, and the last stage is the image that
ships. The `jre` stage only receives `modules.txt`, and Docker's build cache decides whether a
`COPY` has changed by looking at the content of what it copies. As long as the module list stays the
same, the jlink step comes from the cache and the runtime layer keeps its digest. That's why only
the application layer changed in the layer test above: jdeps ran again, but jlink didn't.

### A Distroless Base

`gcr.io/distroless/base-nossl-debian13` is one of Google's distroless images. It contains Debian's C
library (glibc), CA (certificate authority) certificates, time zone data, a `nonroot` user and a few
small data files. It doesn't have a shell, a package manager or OpenSSL, which Java doesn't need
because it has its own TLS implementation. Without a shell, `docker exec minimal-jre sh` fails, as
the next section shows. That takes tools away from someone who gets into the container, but
`docker exec` can still run the programs in `/opt/jre/bin`: `java`, `jfr`, `jrunscript` and
`keytool`. The base is a build argument only so that the same file can build the Debian slim copy.

I didn't use Alpine, the other common choice for small images, for two reasons. A runtime made by
jlink is native code built for the C library of the JDK that ran jlink. Temurin's Ubuntu JDK uses
glibc and Alpine uses musl, so the runtime from this Dockerfile doesn't start on Alpine (the error
is `exec /opt/jre/bin/java: no such file or directory`), and you'd need Temurin's Alpine JDK for the
jlink stage. And on the day I measured, Alpine wasn't better on vulnerabilities: Temurin's Alpine
JRE image had fewer findings than the Ubuntu one in total, but more high and critical ones (see the
table below).

### Root-Owned Files and a Numeric User

The Dockerfile doesn't `chown` anything. Every copied file stays owned by root and readable by
everyone, so the app can read its code and its runtime but can't change them. If someone manages to
run code as the app's user, they can't add a CA to the runtime's `lib/security/cacerts` or replace a
jar.

That's only true if root also owns the folders, which is what the `USER 0:0` line in the last stage
is for. My first version of the Dockerfile didn't have it, and its last stage started like this:

```dockerfile
FROM ${BASE}
COPY --from=jre /jre /opt/jre
WORKDIR /app
```

To see what that version does, build it under its own tag, next to the `minimal-jre` image built
above. This makes a copy of the Dockerfile without the `USER 0:0` line and builds it from the
companion folder:

```bash
sed '/^USER 0:0$/d' Dockerfile > /tmp/Dockerfile.before
docker build -f /tmp/Dockerfile.before -t minimal-jre:before .
```

The image has no shell to run `ls` in, so the check creates a container without starting it, exports
its file system as a tar archive and lists the entries for `/app`, the jar and `/app/lib`, with
numeric owners:

```bash
docker create --name own-check minimal-jre:before > /dev/null
docker export own-check | tar --numeric-owner -tvf - | grep -E ' app/(application\.jar|lib/)?$'
docker rm own-check > /dev/null
```

```text
drwxr-xr-x 65532/65532       0 1980-02-01 01:00 app/
-rw-r--r-- 0/0            6043 2026-12-19 18:15 app/application.jar
drwxr-xr-x 0/0               0 1980-02-01 01:00 app/lib/
```

`/app` belongs to 65532 because of the order of the instructions. The distroless `nonroot` base sets
the current user to 65532, and `WORKDIR` creates a missing folder as the current user. `COPY`
doesn't look at the current user and creates files and folders as root, which is why the jar, `lib/`
and everything under `/opt/jre` belong to root.

Root owning the jar isn't enough. Deleting a file or creating one only needs write and execute
permission on its folder (execute on a folder lets you reach the files in it), so the app can delete
`application.jar` and write another one in its place. The next start would run that jar, because its
manifest names the main class and the class path. The app could also add an `application.properties`
to `/app` or `/app/config/`, where Spring Boot looks for configuration at startup. The read-only
root file system described below prevents both, but I'd rather the image didn't depend on it.

The current Dockerfile switches to root before `WORKDIR`, so root creates `/app`:

```dockerfile
FROM ${BASE}
USER 0:0
COPY --from=jre /jre /opt/jre
WORKDIR /app
```

Both versions end with the same `USER 65532:65532`, so Java runs as the unprivileged user in both,
and only the owner of `/app` changes. To repeat the check, build the current Dockerfile, the one
`minimal-jre` came from, as `minimal-jre:after`:

```bash
docker build -t minimal-jre:after .
```

Then run the same three commands on it:

```bash
docker create --name own-check minimal-jre:after > /dev/null
docker export own-check | tar --numeric-owner -tvf - | grep -E ' app/(application\.jar|lib/)?$'
docker rm own-check > /dev/null
```

```text
drwxr-xr-x 0/0               0 1980-02-01 01:00 app/
-rw-r--r-- 0/0            6043 2026-12-19 20:04 app/application.jar
drwxr-xr-x 0/0               0 1980-02-01 01:00 app/lib/
```

Root now owns the app's files and folders, and the app runs as 65532, which can read them but can't
change them. Both outputs are from the Java 25 `Dockerfile`. I built `Dockerfile.java21` the same
two ways and got the same owners: 65532 on `/app` without the `USER 0:0` line, and root on
everything under `/app` and `/opt/jre` with it.

A `chown` would also make the image bigger. A layer can't change a file that is in a layer below it,
so changing a file's owner stores a full new copy of the file. In the Debian slim copy, adding
`RUN chown -R 65532:65532 /opt/jre /app` before the final `USER` added a 93.9 MB layer, and the
image went from 181.9 to 275.8 MB uncompressed and from 95.5 to 161 MB compressed.

`USER 65532:65532` is the distroless `nonroot` user, written as numbers. When a pod has
`runAsNonRoot: true`, the kubelet (the Kubernetes agent on each node) has to make sure the user
isn't root before it starts the container, and it can't do that with a user name without reading the
image's `/etc/passwd`. The kubelet's
[source](https://github.com/kubernetes/kubernetes/blob/master/pkg/kubelet/kuberuntime/security_context_others.go)
has an error message for this case: "container has runAsNonRoot and image has non-numeric user (…),
cannot verify user is non-root".

### Settings in an Environment Variable

The JVM reads `JAVA_TOOL_OPTIONS` by itself, so the default heap setting doesn't need a shell
script, and you can override it with `docker run -e`. When the variable is set, the JVM prints
`Picked up JAVA_TOOL_OPTIONS: ...` at startup, which is expected. The image also doesn't need
`-Djava.security.egd=file:/dev/./urandom`, an old workaround from the days when reading
`/dev/random` could block until the kernel had gathered enough entropy. The
[random(4) manual page](https://man7.org/linux/man-pages/man4/random.4.html) says: "Since Linux 5.6,
the O_NONBLOCK flag is ignored as /dev/random will no longer block except during early boot
process." A container uses its host's kernel, and a host that runs containers is long past early
boot.

### Exec Form

`ENTRYPOINT ["/opt/jre/bin/java", ...]` starts Java directly, with no shell in between, so Java is
PID 1 (process ID 1), which is the process Docker sends its stop signals to.

---

## Running the Image

```bash
docker run -d --name minimal-jre -p 8080:8080 minimal-jre
```

```bash
curl localhost:8080/hello; echo
curl 'localhost:8080/day?lang=es'; echo
curl 'localhost:8080/day?lang=fr'; echo
```

```text
hello world
viernes
Fri
```

`fr` isn't included in `--include-locales=en,es`, so it falls back, as in the table above. French
numbers fall back too: `NumberFormat.getInstance(Locale.FRENCH)` formats 3.14 as `3.14` instead of
`3,14`. And as expected, there's no shell:

```bash
docker exec minimal-jre sh
```

```text
OCI runtime exec failed: exec failed: unable to start container process: exec: "sh": executable file not found in $PATH
```

### Stopping the Container

`docker stop` sends SIGTERM (the signal that asks a process to stop) to PID 1 and waits up to 10
seconds for it to exit. If it's still running after that, Docker sends SIGKILL, which can't be
caught. With Java as PID 1, it looks like this:

```bash
time docker stop minimal-jre
docker inspect -f '{{.State.ExitCode}}' minimal-jre
docker logs minimal-jre 2>&1 | grep -oiE '(commencing graceful|graceful shutdown complete).*'
```

```text
minimal-jre

real    0m0.222s
user    0m0.016s
sys     0m0.020s
143
Commencing graceful shutdown. Waiting for active requests to complete
Graceful shutdown complete
```

The exit code 143 is 128 plus 15, the number of SIGTERM. The JVM exited because of the signal, after
running its shutdown hooks, and Spring Boot's graceful shutdown (enabled by default) runs in one of
those hooks.

To compare, here's the same app with a shell as PID 1, using the Debian slim copy because distroless
has no shell. The `; echo exited` keeps the shell running (some shells replace themselves with the
last command of a `-c` string). Start it, wait a few seconds, and stop it:

```bash
docker run -d --name shell-pid1 --entrypoint sh minimal-jre:debian-slim \
    -c '/opt/jre/bin/java -jar application.jar; echo exited'
```

```bash
time docker stop shell-pid1
docker inspect -f '{{.State.ExitCode}}' shell-pid1
docker logs shell-pid1 2>&1 | grep -ciE 'graceful|exited'
```

```text
shell-pid1

real    0m10.181s
user    0m0.025s
sys     0m0.015s
137
0
```

The kernel doesn't apply the default action of SIGTERM to PID 1, and the shell doesn't forward the
signal to Java, so Docker waits the full 10 seconds and kills everything. The exit code is 137 (128
plus 9, for SIGKILL), there's no graceful shutdown, and `exited` is never printed. A start script
can avoid this by launching Java with `exec`, which replaces the shell, but with the exec form you
don't need a script at all.

### Memory

The JVM reads the container's memory limit from its cgroup (the kernel feature Docker uses for
limits), and `MaxRAMPercentage` sets the heap size as a percentage of that limit:

```bash
docker run --rm --memory=512m --entrypoint /opt/jre/bin/java minimal-jre \
    -XshowSettings:vm -version 2>&1 | grep -E 'Picked|Max. Heap'
docker run --rm --memory=512m -e JAVA_TOOL_OPTIONS= --entrypoint /opt/jre/bin/java minimal-jre \
    -XshowSettings:vm -version 2>&1 | grep 'Max. Heap'
docker run --rm --memory=512m -e JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=60 \
    --entrypoint /opt/jre/bin/java minimal-jre -XshowSettings:vm -version 2>&1 | grep 'Max. Heap'
```

```text
Picked up JAVA_TOOL_OPTIONS: -XX:MaxRAMPercentage=75
    Max. Heap Size (Estimated): 371.25M
    Max. Heap Size (Estimated): 123.75M
    Max. Heap Size (Estimated): 297.75M
```

The three lines are the image's 75%, the JVM's own default of 25% (with the variable emptied), and
an override to 60%. 75% of 512 MiB is 384 MiB, not 371.25 MiB, and the difference comes from the
garbage collector the JVM picked, which isn't the one you might expect:

```bash
docker run --rm --memory=512m --entrypoint /opt/jre/bin/java minimal-jre \
    -Xlog:gc -XX:+PrintFlagsFinal -version 2>&1 | grep -E 'Using|size_t MaxHeapSize'
```

```text
[0.003s][info][gc] Using Serial
   size_t MaxHeapSize                              = 402653184                                 {product} {ergonomic}
```

The maximum heap is 402,653,184 bytes, which is 384 MiB. `-XshowSettings:vm` shows how much of the
heap can be used at once, and the Serial collector leaves one survivor space (a holding area for
young objects) out of that number. With less than 1792 MiB of memory, or with a single CPU, the JVM
uses Serial instead of G1. I got Serial at 1791 MiB and G1 at 1792 MiB, and Serial with one CPU and
4 GiB. If you want G1 in a small container, you have to ask for it with `-XX:+UseG1GC`.

The heap isn't the only memory Java uses, which is why the percentage isn't 100. Class metadata,
thread stacks, the code cache of the JIT (just-in-time) compiler and direct buffers live outside the
heap, and if the total goes over the limit, the kernel kills the container (Kubernetes shows
`OOMKilled`, killed for running out of memory). 75% leaves a quarter of the limit for everything
else. Measure your app's total memory under load before you raise it.

### Fewer Privileges

Docker can also remove things the app doesn't need: a writable root file system, the Linux
capabilities (root's privileges split into pieces, such as binding to low ports), and the ability to
gain privileges later through setuid programs. The app works without all of them, except that it
needs a writable temporary folder:

```bash
docker run --rm --read-only --cap-drop=ALL --security-opt=no-new-privileges minimal-jre \
    2>&1 | grep -E '^Caused by' | cut -c 1-130
```

```text
Caused by: org.springframework.boot.web.server.WebServerException: Unable to create tempDir. java.io.tmpdir is set to /tmp
Caused by: java.nio.file.FileSystemException: /tmp/tomcat.8080.5540830058749829484: Read-only file system
```

The embedded Tomcat creates a work folder in `/tmp` when it starts. A small `/tmp` in memory is
enough:

```bash
docker run -d --name locked -p 8080:8080 --read-only --tmpfs /tmp:rw,noexec,nosuid,size=64m \
    --cap-drop=ALL --security-opt=no-new-privileges minimal-jre
```

```bash
curl localhost:8080/hello; echo
```

```text
hello world
```

In Kubernetes, the same settings are `readOnlyRootFilesystem: true`, `capabilities: drop: ["ALL"]`
and `allowPrivilegeEscalation: false` in the container's `securityContext`, plus an `emptyDir`
volume mounted at `/tmp` with `medium: Memory` and `sizeLimit: 64Mi`. Without `medium: Memory`, the
volume is on the node's disk, and with it,
[files in the volume count against the container's memory limit](https://kubernetes.io/docs/reference/storage/volume-types/).
Docker also applies a [default seccomp profile](https://docs.docker.com/engine/security/seccomp/) (a
filter on the system calls a container can make). Kubernetes runs pods without one unless the
[kubelet is configured to use the runtime's default](https://kubernetes.io/docs/tutorials/security/seccomp/),
so add `seccompProfile: {type: RuntimeDefault}` to the `securityContext` as well.

---

## Comparing the Images

I put the same application on six different images. All of them have the same application layers
(26.2 MB of dependencies and the 16.4 kB application layer), so only the base and the Java runtime
change. "Uncompressed" is the size of all the layers unpacked. "Compressed" is what a registry
stores and a node downloads. I pushed two of the images to a local registry to check that number,
and what it received matched Docker's figure within 0.1 MB. With the containerd image store,
Docker's own disk usage figure for an image is bigger than either, because it keeps both. The
findings columns count every severity, with critical and high in parentheses.

| Image                                           | Uncompressed | Compressed | Trivy        | Grype        |
| ----------------------------------------------- | ------------ | ---------- | ------------ | ------------ |
| Temurin JDK, Ubuntu 24.04                       | 434.9 MB     | 164 MB     | 139 (0 / 2)  | 168 (0 / 2)  |
| Temurin JRE, Ubuntu 24.04                       | 351.9 MB     | 128 MB     | 59 (0 / 2)   | 80 (0 / 2)   |
| Temurin JRE, Alpine 3.24                        | 262.3 MB     | 102 MB     | 43 (0 / 15)  | 61 (1 / 30)  |
| Google distroless Java 25, Debian 13            | 258.9 MB     | 97 MB      | 66 (0 / 9)   | 66 (0 / 21)  |
| jlink on Debian 13 slim (`BASE=debian:13-slim`) | 181.9 MB     | 95.5 MB    | 198 (0 / 50) | 183 (2 / 60) |
| jlink on distroless, Debian 13 (`Dockerfile`)   | 113.4 MB     | 71.5 MB    | 11 (0 / 0)   | 11 (0 / 2)   |

All of them run Temurin 25.0.5.1, including Google's distroless Java image. The four stock images
come from `Dockerfile.stock`, which puts the same layered app on whatever base you pass as a build
argument, and all the counts come from `./scan.sh`. For the two `jlink` images built above:

```bash
./scan.sh minimal-jre minimal-jre:debian-slim
```

```text
== minimal-jre:latest
   trivy: 7 LOW  4 MEDIUM
            11 on libc6@2.41-12+deb13u6
   grype: 7 Negligible  2 Low  2 High
            11 on libc6@2.41-12+deb13u6
== minimal-jre:debian-slim
   trivy: 71 MEDIUM  66 LOW  50 HIGH  11 UNKNOWN
            22 on libsqlite3-0@3.46.1-7+deb13u2
            12 on perl-base@5.40.1-6+deb13u1
            11 on libc6@2.41-12+deb13u6
   grype: 60 High  57 Medium  53 Negligible  11 Low  2 Critical
            22 on libsqlite3-0@3.46.1-7+deb13u2
            12 on perl-base@5.40.1-6+deb13u1
            11 on libc6@2.41-12+deb13u6
```

The script prints the findings per severity, then the three packages with the most findings.

The two scanners don't agree. On Google's distroless Java image both report 66 findings, but Trivy
rates 9 of them high and Grype 21. They use different advisory sources and rate severity
differently, so neither count is the right one, and I look at both.

The Debian slim copy shows what the packages of an ordinary Debian base cost. It has the same
runtime and the same app as the distroless image, and 198 and 183 findings instead of 11. Most of
them are in packages that the distroless image doesn't have, such as SQLite (`libsqlite3-0`) and
Perl (`perl-base`), and the app runs fine there without them. Packages the app doesn't need still
matter if someone gets into the container, because a shell and a package manager are the first
things they'd want.

The 11 findings in the distroless image are all in glibc, and none of them had a fixed version when
I scanned. Seven are rated negligible, and Debian marks the other four as "won't fix" (Grype shows
this in the SBOM section below).

The application's own jars, the 37 of Spring Boot 4.2.1, had zero findings in every image on the day
I scanned them.

---

## A Scanner Can Miss the Java Runtime

Every image in the table runs Java 25.0.5.1, the latest release, so I didn't expect findings in the
runtime. To check whether the scanners would report an old one, I rebuilt the same Dockerfile with
the JDK image changed to Temurin 25.0.1 from October 2025
(`eclipse-temurin:25.0.1_8-jdk-noble@sha256:1b3d3d1c8ea56660082d82e00e09578073827cdd1e825f71c70ab3b56e9b35b5`)
and tagged it `minimal-jre:jdk-25.0.1`:

```bash
./scan.sh minimal-jre:jdk-25.0.1
```

```text
== minimal-jre:jdk-25.0.1
   trivy: 7 LOW  4 MEDIUM
            11 on libc6@2.41-12+deb13u6
   grype: 44 Medium  20 Low  15 High  7 Negligible
            75 on openjdk@25.0.1
            11 on libc6@2.41-12+deb13u6
```

Trivy gives the same result as for the current image: 11 findings, all in glibc. Grype finds 75
more, all in OpenJDK 25.0.1 and all with a fixed version, for example CVE-2026-21932, which was
fixed in 25.0.2 in January 2026.

It's not caused by jlink. The stock `eclipse-temurin:25.0.1_8-jre-noble` image gives the same split:
Trivy reports 408 findings, all of them in Ubuntu packages, and Grype reports the same 75 in OpenJDK
on top of its Ubuntu findings.

The reason is how Java gets into the image. Temurin's runtime isn't installed with a package
manager. It's unpacked from an archive, or written by jlink, so it doesn't appear in any package
database. Trivy found the Debian packages and the application's jars, and its full package list
(`--list-all-pkgs`) for the jlink image doesn't include a Java runtime. Grype gets its inventory
from Syft, which recognizes a Java installation from the `release` file at its root and, when I
deleted that file, from the version string inside `bin/java`. It found 25.0.1 both ways.

Here's what I do about it:

1. Check the Java version yourself, because a clean scan doesn't mean the runtime is current. In a
   CI (continuous integration) job, for example, you can compare the image's Java with the newest
   release from Adoptium, the project behind Temurin:

   ```bash
   docker run --rm --entrypoint /opt/jre/bin/java minimal-jre -version 2>&1 | grep version
   curl -s 'https://api.adoptium.net/v3/info/release_names?release_type=ga&version=%5B25%2C26%29&page_size=1&sort_order=DESC'
   ```

   ```text
   openjdk version "25.0.5.1" 2026-11-17 LTS
   {
       "releases": [
           "jdk-25.0.5.1+2"
       ]
   }
   ```

   The query asks for the newest generally available release from 25 up to, but not including, 26.

2. Rebuild the image when Java releases an update. Oracle publishes
   [Critical Patch Updates](https://www.oracle.com/security-alerts/) "on the third Tuesday of
   January, April, July, and October", and OpenJDK's update releases follow the same schedule.
   Temurin's builds come a few days later: 25.0.5+8 on 22 October 2026, two days after the October
   update, and an extra 25.0.5.1 on 18 November. The next update is due on 19 January 2027. A
   runtime made by jlink has no package manager to patch it, so rebuilding the image is the only way
   to patch it.

3. Test your scanner with a vulnerable image that gets Java the same way as yours, like the 25.0.1
   build above. If it reports nothing for that image's Java runtime, don't count on it to report
   anything for yours.

---

## Keeping an SBOM

An SBOM (software bill of materials) lists the components that a tool finds in an image, with
versions, in a standard format. Syft can write one in CycloneDX, one of the two common SBOM formats.
The `:latest` in the first command matters, because `docker save` with only a repository name saves
every tag in it:

```bash
docker save -o minimal-jre.tar minimal-jre:latest
docker run --rm -u "$(id -u):$(id -g)" -e TMPDIR=/work -v "$PWD:/work" \
    anchore/syft:v1.58.0@sha256:1be4f32a53fdf0e20751603b88a26853044648089a017cc5cad7f5778a9fda03 \
    -q docker-archive:/work/minimal-jre.tar -o cyclonedx-json=/work/minimal-jre.cdx.json
```

`-u` makes the output file yours, and because that user can't write to the image's own `/tmp`,
`TMPDIR` points Syft to the mounted folder instead. The SBOM lists the operating system, 46 packages
(the Debian packages and the jars), the Java runtime as `openjdk 25.0.5.1`, and one entry per file.

Grype can scan an SBOM the same way it scans an image, so you can keep the SBOM of each release and
scan it again every day without needing the image. Using the same cache folder as `scan.sh`:

```bash
docker run --rm -u "$(id -u):$(id -g)" -v "$PWD:/work" \
    -v "$HOME/.cache/image-scanners:/cache" -e GRYPE_DB_CACHE_DIR=/cache/grype -e TMPDIR=/cache/tmp \
    anchore/grype:v0.124.0@sha256:4a04a5aa499cf7b31034a7a64adc098d642ab35b76535db878503dfacf8e9a77 \
    -q sbom:/work/minimal-jre.cdx.json
```

```text
NAME   INSTALLED        FIXED IN     TYPE  VULNERABILITY     SEVERITY    EPSS         RISK
libc6  2.41-12+deb13u6               deb   CVE-2018-20796    Negligible  5.8% (93rd)  0.3
libc6  2.41-12+deb13u6  (won't fix)  deb   CVE-2026-146837   High        0.4% (31st)  0.3
libc6  2.41-12+deb13u6               deb   CVE-2019-1010022  Negligible  3.2% (88th)  0.2
libc6  2.41-12+deb13u6               deb   CVE-2019-1010024  Negligible  3.2% (88th)  0.2
libc6  2.41-12+deb13u6               deb   CVE-2019-1010023  Negligible  3.1% (88th)  0.2
libc6  2.41-12+deb13u6  (won't fix)  deb   CVE-2026-146838   High        0.2% (9th)   0.1
libc6  2.41-12+deb13u6               deb   CVE-2010-4756     Negligible  2.6% (86th)  0.1
libc6  2.41-12+deb13u6  (won't fix)  deb   CVE-2026-145112   Low         0.4% (34th)  0.1
libc6  2.41-12+deb13u6  (won't fix)  deb   CVE-2026-148716   Low         0.4% (38th)  0.1
libc6  2.41-12+deb13u6               deb   CVE-2019-1010025  Negligible  2.5% (85th)  0.1
libc6  2.41-12+deb13u6               deb   CVE-2019-9192     Negligible  2.4% (85th)  0.1
```

EPSS (Exploit Prediction Scoring System) estimates how likely a vulnerability is to be exploited in
the next 30 days. The two high findings have low scores, and the oldest finding is from 2010.

On the SBOM of the 25.0.1 image, Grype found the same 86 findings as on the image itself. Trivy can
read CycloneDX too, but it reported nothing for that SBOM, not even the glibc findings. Whichever
SBOM tool and scanner you use together, test them first with an image you know is vulnerable.

---

## On a Corporate Network

Building and scanning images inside a company network has a few extra problems.

### TLS-Inspecting Proxies

Many companies decrypt and re-encrypt outgoing HTTPS traffic with their own root CA. Inside
`docker build`, the Gradle wrapper and Gradle then usually fail with `PKIX path building failed`,
which is how Java says that it doesn't trust the certificate, because the JDK in the build stage
doesn't know that CA. Add the CA to the build stage only. The certificate is public, so a plain
`COPY` is fine, but the companion's `.dockerignore` only lets in what it lists, so you also need a
`!corp-root-ca.pem` line there:

```dockerfile
FROM jdk AS build
COPY corp-root-ca.pem /tmp/corp-root-ca.pem
RUN keytool -importcert -cacerts -storepass changeit -noprompt \
        -alias corp-root-ca -file /tmp/corp-root-ca.pem
WORKDIR /src
```

I tested this with a throwaway CA created with `openssl req -x509`. The build stage trusts it, and
the final image doesn't.

Don't add it to the shared `jdk` stage, though. This JDK links from its own runtime image (JEP 493,
mentioned above), so jlink copies whatever `cacerts` it finds there. I imported the CA into the JDK,
ran jlink, and the linked runtime trusted it, without any warning. A CA that was only meant for
downloading dependencies would then be trusted by your service in production.

> **Java 21:** jlink reads the JDK's `jmods/` folder, whose `cacerts` you didn't change. I imported
> the CA the same way, and the linked runtime didn't have it. Nothing leaks, but nothing gets there
> either, so on both versions, if the runtime needs the CA, add it after jlink as shown below.

If the service itself calls internal HTTPS services, add the CA to the runtime on purpose, right
after jlink. The runtime built here has `keytool`, because it's part of `java.base`:

```dockerfile
FROM jdk AS jre
COPY --from=modules /work/modules.txt /tmp/modules.txt
RUN jlink --add-modules "$(cat /tmp/modules.txt)" --include-locales=en,es \
        --strip-debug --no-man-pages --no-header-files --compress=zip-6 \
        --output /jre
COPY corp-root-ca.pem /tmp/corp-root-ca.pem
RUN /jre/bin/keytool -importcert -cacerts -storepass changeit -noprompt \
        -alias corp-root-ca -file /tmp/corp-root-ca.pem
```

### Build Arguments and Secrets

If the build needs a token, for example for a private Maven repository, don't pass it as a build
argument. To see why, save this Dockerfile in an empty folder. It only prints the length of the
token:

```dockerfile
FROM debian:13-slim@sha256:353279db7fe205451ab3aaf24621c31ce51c344b72fc8a1e9e8003dc03833747
ARG REPO_TOKEN
RUN echo "building with a token of ${#REPO_TOKEN} characters"
```

```bash
docker build --build-arg REPO_TOKEN=s3cr3t-value \
    --build-arg HTTPS_PROXY=http://user:p4ss@proxy.example:3128 -t argleak:test .
```

Then read the image's history:

```bash
docker history --no-trunc --format '{{.CreatedBy}}' argleak:test | head -2
```

```text
RUN |1 REPO_TOKEN=s3cr3t-value /bin/sh -c echo "building with a token of ${#REPO_TOKEN} characters" # buildkit
ARG REPO_TOKEN=s3cr3t-value
```

The build already warns about it
(`SecretsUsedInArgOrEnv: Do not use ARG or ENV instructions for sensitive data (ARG "REPO_TOKEN")`),
and the history shows why: anyone who pulls the image can read the token. Docker leaves out its
predefined proxy arguments (`HTTP_PROXY`, `HTTPS_PROXY`, `NO_PROXY` and their variants), so the
`HTTPS_PROXY` above, with its password, isn't in the history. For any other secret, use a BuildKit
secret (`RUN --mount=type=secret,...`), which is never stored in a layer.

### Scanner Databases

The scanners download a lot of data. After the first run, Trivy's cache took 3.4 GB on disk and
Grype's 4.1 GB. Check that this is acceptable before every build agent downloads it, or mirror the
databases once inside the network. Trivy pulls them from container registries and accepts other
locations with `--db-repository` and `--java-db-repository`. Grype downloads from `grype.anchore.io`
and accepts another address in `GRYPE_DB_UPDATE_URL`.

Behind a TLS-inspecting proxy, the scanners have the same problem as Gradle in the build stage: they
don't trust the company CA, so the database downloads fail. Trivy takes the CA certificate with
`--cacert` and Grype with `GRYPE_DB_CA_CERT`. In `scan.sh` both run in containers, so the
certificate file has to be mounted into them as well. Trivy also has `--insecure`, which turns
certificate checks off altogether, and I wouldn't use it.

---

## Summary

This is what I'd apply to any Java image:

- Pin base images and tool images by digest, and let a bot update them.
- Give jlink its own stage that depends only on the module list, and check that list in the build
  log, because jdeps exits with 0 when an input file is missing.
- Test the image, not only the code. Anything that depends on locales, character sets or providers
  needs a check against the built image, including one outbound TLS handshake.
- On Java 21, add `jdk.crypto.ec` to jlink's module list.
- Don't `chown`, let root create the app's folder (`USER 0:0` before `WORKDIR`), use a numeric
  `USER`, and use the exec form for `ENTRYPOINT`.
- Start with `JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"`, measure the app's memory under load, and
  remember that small containers get the Serial collector.
- Run with `--read-only` (with a `/tmp` in memory), `--cap-drop=ALL` and `no-new-privileges`.
- Scan with two scanners, check the Java version yourself, keep an SBOM for each release, and
  rebuild after every Java update.
