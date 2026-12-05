FROM maven:3.9.11-eclipse-temurin-25 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests

FROM eclipse-temurin:25-jre AS runner
WORKDIR /app
COPY --from=builder /app/target/OnlineShop-0.0.1-SNAPSHOT.jar app.jar

# ✅ FIX: Create uploads dir and give ownership to spring user
RUN mkdir -p /app/uploads && \
    groupadd -r spring && useradd -r -g spring spring && \
    chown -R spring:spring /app /app/uploads

USER spring:spring

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]