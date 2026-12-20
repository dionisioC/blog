# Code for "Minimal Java 25 Docker Image"

A Spring Boot 4.2.1 app in Kotlin, the Dockerfiles that package it, and the script that scans the
images. Everything the article measures came from these files on 19 December 2026, except the file
ownership check, which ran on 20 December, before and after the `USER 0:0` fix.

| File                | What it is                                                                       |
| ------------------- | -------------------------------------------------------------------------------- |
| `Dockerfile`        | The recommended image: a jlink runtime on Google's distroless `base-nossl` image |
| `Dockerfile.java21` | `Dockerfile` on Java 21: four lines differ, each explained in the article        |
| `Dockerfile.stock`  | The same layered app on any stock base image, for the comparison table           |
| `scan.sh`           | Saves each image and scans it with digest-pinned Trivy and Grype                 |
| `src/`              | The app: `/hello`, and `/day?lang=es`, which needs the locale data module        |

## Run it

```bash
./gradlew test detekt                                      # what CI runs for this folder
docker build -t minimal-jre .
docker build -f Dockerfile.java21 -t minimal-jre:21 .
docker run -d --name minimal-jre -p 8080:8080 minimal-jre
curl 'localhost:8080/day?lang=es'                          # viernes
./scan.sh minimal-jre
```

The final stage's base is a build argument, `BASE`. The article also builds the same image on Debian
13 slim, which has a shell, for the tests that need one:

```bash
docker build -t minimal-jre:debian-slim \
    --build-arg BASE=debian:13-slim@sha256:353279db7fe205451ab3aaf24621c31ce51c344b72fc8a1e9e8003dc03833747 .
```

`scan.sh` needs only Docker. Its first run downloads the vulnerability databases into
`~/.cache/image-scanners` (about 7.5 GB on disk once unpacked); set `CACHE` to use another folder.

## Java 21

`Dockerfile.java21` changes four lines of `Dockerfile`: the JDK image
(`eclipse-temurin:21.0.13.1_2-jdk-noble`), `-PjavaVersion=21` for Gradle, `--multi-release 21` for
jdeps, and `jdk.crypto.ec` in `EXTRA_MODULES`, without which TLS handshakes with GitHub, Google or
Maven Central fail.

The build compiles for Java 25 unless `-PjavaVersion=21` says otherwise, so the tests run on 21 with
`./gradlew -PjavaVersion=21 test` where a JDK 21 is installed.

## The stock images in the comparison

```bash
docker build -f Dockerfile.stock -t minimal-jre:temurin-jre \
    --build-arg BASE=eclipse-temurin:25.0.5.1_2-jre-noble@sha256:4d4dcd22a86e89648ddee73ca484ae307df38d26c33a7475fe0b0458d2da2c0e .
```

| Tag                  | `BASE`                                                                                                               |
| -------------------- | -------------------------------------------------------------------------------------------------------------------- |
| `temurin-jdk`        | `eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:0538ad255ad3893e3598b0b46f0314ae258481d483428c28f0ec3743602ac210`       |
| `temurin-jre`        | `eclipse-temurin:25.0.5.1_2-jre-noble@sha256:4d4dcd22a86e89648ddee73ca484ae307df38d26c33a7475fe0b0458d2da2c0e`       |
| `temurin-jre-alpine` | `eclipse-temurin:25.0.5.1_2-jre-alpine-3.24@sha256:69c2a26e9894016e274c880fa542956d005b3755f84db765145185e87405bd89` |
| `distroless-java25`  | `gcr.io/distroless/java25-debian13:nonroot@sha256:1824306a43ade0e23658a606e8b6bd4422778a5e5d437cfc7c4035dce32396ca`  |

The outdated-runtime test in the article (Java 25.0.1) is `Dockerfile` with its first `FROM` changed
to
`eclipse-temurin:25.0.1_8-jdk-noble@sha256:1b3d3d1c8ea56660082d82e00e09578073827cdd1e825f71c70ab3b56e9b35b5`.

Toolchain: JDK 25 (or 21), Kotlin 2.5.0, Spring Boot 4.2.1, Gradle 9.9.4 (the wrapper checks the
distribution's SHA-256), detekt 2.0.0-alpha.8. CI runs the tests and detekt; the Docker builds and
scans run by hand.
