# Runtime image only. CI builds and tests the JAR first (mvn verify), then builds this image,
# so the code is compiled and tested once. Locally: ./mvnw -DskipTests package && docker build -t scholarsprout-api .
FROM eclipse-temurin:25-jre-alpine AS extract
WORKDIR /app

# Extract the Spring Boot JAR into layers: dependencies change rarely, so pulls on the VPS stay small.
COPY target/scholarsprout-api.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted \
    && rm app.jar

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=extract /app/extracted/dependencies/ ./
COPY --from=extract /app/extracted/spring-boot-loader/ ./
COPY --from=extract /app/extracted/snapshot-dependencies/ ./
COPY --from=extract /app/extracted/application/ ./
USER app

EXPOSE 8080
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
