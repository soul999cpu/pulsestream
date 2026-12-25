FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src/ src/
RUN mvn -B -ntp clean verify

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /build/target/pulsestream.jar .
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=55.0", "-jar", "/app/pulsestream.jar", "--serve"]
