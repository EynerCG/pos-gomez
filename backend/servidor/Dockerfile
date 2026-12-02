# Construir desde la carpeta backend:  docker build -f servidor/Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./
COPY dominio/pom.xml dominio/
COPY aplicacion/pom.xml aplicacion/
COPY persistencia/pom.xml persistencia/
COPY api/pom.xml api/
COPY servidor/pom.xml servidor/
COPY local/pom.xml local/
RUN mvn -B -q dependency:go-offline -pl servidor -am || true
COPY . .
RUN mvn -B -q package -pl servidor -am -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/servidor/target/servidor-*.jar app.jar
# Ajustes para caber en 512 MB (Render Free / Starter).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
