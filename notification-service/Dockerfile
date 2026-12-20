FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN mkdir -p /data && chown 10001:10001 /data
COPY target/notification-service-0.0.1-SNAPSHOT.jar app.jar
RUN chown 10001:10001 /app/app.jar
USER 10001:10001
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
