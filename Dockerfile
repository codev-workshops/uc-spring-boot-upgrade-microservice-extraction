# Monolith image (users, profiles, follows, comments). Build the jar first: ./gradlew bootJar
FROM eclipse-temurin:11-jre
WORKDIR /app
COPY build/libs/*-SNAPSHOT.jar app.jar
ENV MONOLITH_DB_URL=jdbc:sqlite:/data/monolith.db
RUN mkdir -p /data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
