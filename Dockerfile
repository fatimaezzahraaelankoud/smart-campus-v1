FROM maven:3.9-eclipse-temurin-21-noble AS build

WORKDIR /workspace
COPY . .

ARG SERVICE_MODULE
RUN test -n "${SERVICE_MODULE}" \
    && mvn -B -pl "services/${SERVICE_MODULE}" -am -DskipTests package \
    && cp services/"${SERVICE_MODULE}"/target/"${SERVICE_MODULE}"-*.jar /workspace/app.jar

FROM eclipse-temurin:21-jre-noble

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 campus \
    && useradd --system --uid 10001 --gid campus --home-dir /app campus \
    && mkdir -p /app \
    && chown campus:campus /app

WORKDIR /app
COPY --from=build --chown=campus:campus /workspace/app.jar /app/app.jar

USER 10001:10001
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
