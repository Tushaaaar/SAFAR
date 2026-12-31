# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && ./mvnw -B -DskipTests package && cp target/safar-backend-*.jar /app.jar

FROM eclipse-temurin:25-jre
RUN groupadd --system safar && useradd --system --gid safar --home /app safar \
    && mkdir -p /data/uploads && chown -R safar:safar /data
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
USER safar
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Duser.timezone=UTC"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
