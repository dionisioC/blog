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
