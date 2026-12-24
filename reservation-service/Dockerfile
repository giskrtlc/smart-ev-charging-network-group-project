# syntax=docker/dockerfile:1
# Build from the repository root: docker build -f reservation-service/Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY common-lib/pom.xml common-lib/
COPY api-gateway/pom.xml api-gateway/
COPY auth-service/pom.xml auth-service/
COPY station-service/pom.xml station-service/
COPY reservation-service/pom.xml reservation-service/
COPY charging-service/pom.xml charging-service/
COPY billing-service/pom.xml billing-service/
COPY integration-tests/pom.xml integration-tests/
COPY common-lib/src common-lib/src
COPY reservation-service/src reservation-service/src
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -ntp -q -pl reservation-service -am package -DskipTests
RUN cp reservation-service/target/*-exec.jar app.jar && java -Djarmode=tools -jar app.jar extract --layers --destination layers

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /workspace/layers/dependencies/ ./
COPY --from=build /workspace/layers/spring-boot-loader/ ./
COPY --from=build /workspace/layers/snapshot-dependencies/ ./
COPY --from=build /workspace/layers/application/ ./
USER app
EXPOSE 8083
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s \
    CMD wget -qO /dev/null http://127.0.0.1:8083/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
