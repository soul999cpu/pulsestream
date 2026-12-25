FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY --chmod=755 mvnw ./mvnw
COPY pom.xml .
COPY src/ src/
RUN ./mvnw -B -ntp clean verify

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /build/target/pulsestream.jar .
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=55.0", "-jar", "/app/pulsestream.jar", "--serve"]
