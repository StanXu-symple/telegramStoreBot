# Stage 1: Build with Maven and JDK 17
FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /build

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# Stage 2: Runtime image with JRE 17
FROM eclipse-temurin:17-jre
WORKDIR /app

ENV TZ=Asia/Shanghai \
    APP_DATA_DIR=/app/data \
    SERVER_PORT=8080

RUN mkdir -p /app/data/sqlite /app/data/logs

COPY --from=builder /build/target/telegram-store-bot-*.jar /app/app.jar

EXPOSE 8080
VOLUME ["/app/data"]

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
