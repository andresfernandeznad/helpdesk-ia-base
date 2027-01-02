# The image with which the grader runs a program when its own Dockerfile does not build
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 app
COPY --from=build /build/target/visits.jar /app/visits.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-jar", "/app/visits.jar"]
