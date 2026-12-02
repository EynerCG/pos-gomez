# Build from the backend folder:  docker build -f server/Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./
COPY domain/pom.xml domain/
COPY application/pom.xml application/
COPY persistence/pom.xml persistence/
COPY api/pom.xml api/
COPY server/pom.xml server/
COPY local/pom.xml local/
RUN mvn -B -q dependency:go-offline -pl server -am || true
COPY . .
RUN mvn -B -q package -pl server -am -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/server/target/server-*.jar app.jar
# Settings to fit in 512 MB (Render Free / Starter).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
