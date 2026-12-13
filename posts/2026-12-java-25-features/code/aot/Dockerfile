# Build app.jar first (see the code README). The cache must be built by the same JDK
# that runs it, so the training run happens inside the image.
FROM eclipse-temurin:25.0.5.1_2-jre-alpine
WORKDIR /app
COPY app.jar .
RUN java -XX:AOTCacheOutput=app.aot -Xlog:aot=error -jar app.jar
ENTRYPOINT ["java", "-XX:AOTCache=app.aot", "-jar", "app.jar"]
