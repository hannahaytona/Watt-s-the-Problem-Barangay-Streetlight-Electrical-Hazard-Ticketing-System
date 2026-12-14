FROM eclipse-temurin:21-jre

WORKDIR /app
COPY target/wattstheproblem-0.0.1-SNAPSHOT.jar app.jar

EXPOSE 8080

CMD ["java", "-jar", "app.jar", "--spring.profiles.active=web"]