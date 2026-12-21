FROM eclipse-temurin:11-jdk AS build
WORKDIR /app

COPY gradlew build.gradle ./
COPY gradle ./gradle
COPY src ./src

RUN chmod +x gradlew && ./gradlew bootJar --no-daemon -x test

FROM eclipse-temurin:11-jre
WORKDIR /app

RUN groupadd --system appuser && useradd --system --gid appuser appuser \
    && chown appuser:appuser /app

COPY --from=build --chown=appuser:appuser /app/build/libs/*.jar /app.jar

USER appuser
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app.jar"]
