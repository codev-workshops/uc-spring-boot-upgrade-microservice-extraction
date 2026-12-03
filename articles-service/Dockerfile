# articles-service image. Build the jar first: ./gradlew bootJar
FROM eclipse-temurin:11-jre
WORKDIR /app
COPY build/libs/articles-service-*-SNAPSHOT.jar app.jar
ENV ARTICLES_DB_URL=jdbc:sqlite:/data/articles.db
RUN mkdir -p /data
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
