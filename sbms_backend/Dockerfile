FROM gradle:8.5-jdk21 AS build
WORKDIR /workspace
COPY . .
RUN gradle --no-daemon bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseContainerSupport"
COPY --from=build /workspace/build/libs/*.jar /app/sbms-backend.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/sbms-backend.jar"]
