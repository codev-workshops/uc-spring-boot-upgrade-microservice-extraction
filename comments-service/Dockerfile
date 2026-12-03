FROM eclipse-temurin:11-jdk AS build
WORKDIR /workspace
ARG MAVEN_MIRROR_URL=
ENV MAVEN_MIRROR_URL=${MAVEN_MIRROR_URL}
COPY gradle/docker/maven-mirror.gradle /root/.gradle/init.d/maven-mirror.gradle
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:11-jre
WORKDIR /app
RUN mkdir -p /data
COPY --from=build /workspace/build/libs/comments-service.jar app.jar
ENV SPRING_DATASOURCE_URL=jdbc:sqlite:/data/comments.db
EXPOSE 8081
HEALTHCHECK --interval=5s --timeout=3s --start-period=30s --retries=12 \
  CMD curl -fsS http://localhost:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
