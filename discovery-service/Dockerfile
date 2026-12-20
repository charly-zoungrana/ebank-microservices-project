FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
COPY --chown=10001:10001 target/discovery-service-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 8761
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
