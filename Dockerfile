FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package

FROM eclipse-temurin:21-jre
COPY --from=build /app/target/lms.jar /lms.jar
USER 10001
ENTRYPOINT ["java","-jar","/lms.jar"]
