# Java 17 runtime pinned to a verified image digest
FROM eclipse-temurin:17-jre-alpine@sha256:2b4113ae80e31f103b284dd3bc3e008add670cf8555417b5b289fa1128f2f0a3

# Dedicated non-root application user
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app

WORKDIR /app
COPY --chown=app:app target/*.jar app.jar

USER 10001:10001
EXPOSE 8089

# Docker health check; Kubernetes uses its own probes
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD wget -qO- http://localhost:8089/student/actuator/health/liveness > /dev/null || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
