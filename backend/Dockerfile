# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon bootJar -x test && cp build/libs/*-SNAPSHOT.jar /app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 app && mkdir -p /data/uploads /data/uploads-private && chown -R app /data
COPY --from=build /app.jar /app/app.jar
USER app
ENV TZ=Asia/Seoul \
    UPLOAD_DIR=/data/uploads \
    UPLOAD_PRIVATE_DIR=/data/uploads-private
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
