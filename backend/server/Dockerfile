# Cloud image for Render. Build from the backend folder:  docker build -f server/Dockerfile .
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
RUN mvn -B -q package -pl server -am -DskipTests -Dspotless.check.skip=true -Dspotbugs.skip=true -Djacoco.skip=true \
    && java -Djarmode=tools -jar server/target/server-*.jar extract --destination /app/extracted \
    && mv /app/extracted/server-*.jar /app/extracted/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
# Extracted jar: loose classes load faster than a fat jar (ADR-007), which matters on Render's small CPUs.
COPY --from=build /app/extracted/ ./
RUN useradd --system --no-create-home pos
USER pos
# Fits in 512 MB (Render Free / Starter).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
