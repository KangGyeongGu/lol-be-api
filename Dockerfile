FROM eclipse-temurin:21-jre
WORKDIR /app
COPY build/libs/lol-be-api-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70.0", "-jar", "/app/app.jar"]