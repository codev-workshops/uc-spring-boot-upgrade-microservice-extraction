FROM eclipse-temurin:11-jdk AS build
WORKDIR /workspace
ARG MAVEN_MIRROR_URL=
ENV MAVEN_MIRROR_URL=${MAVEN_MIRROR_URL}
COPY gradle/docker/maven-mirror.gradle /root/.gradle/init.d/maven-mirror.gradle
COPY gradlew settings.gradle* build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src/main src/main
RUN ./gradlew --no-daemon bootJar

FROM eclipse-temurin:11-jre
WORKDIR /app
RUN mkdir -p /data
COPY --from=build /workspace/build/libs/*.jar app.jar
ENV SPRING_DATASOURCE_URL=jdbc:sqlite:/data/realworld.db \
    COMMENTS_SERVICE_URL=http://comments-service:8081
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
