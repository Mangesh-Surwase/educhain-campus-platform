# syntax=docker/dockerfile:1
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY backend backend
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -f backend/pom.xml -pl services/communication-service -am package -DskipTests

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
    && groupadd --system appgroup && useradd --system --gid appgroup appuser
WORKDIR /app
COPY --from=build /workspace/backend/services/communication-service/target/communication-service-*.jar app.jar
USER appuser
EXPOSE 8088
HEALTHCHECK --interval=15s --timeout=5s --retries=5 \
  CMD curl -fsS http://localhost:8088/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
