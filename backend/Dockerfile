# ---- Build ----
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -q -B dependency:go-offline

COPY src ./src
RUN mvn -q -B package -DskipTests

# ---- Run ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

ARG NEW_RELIC_AGENT_VERSION=8.18.0

RUN apk add --no-cache wget unzip \
    && wget -qO /tmp/newrelic.zip \
      "https://download.newrelic.com/newrelic/java-agent/newrelic-agent/${NEW_RELIC_AGENT_VERSION}/newrelic-java-${NEW_RELIC_AGENT_VERSION}.zip" \
    && unzip -q /tmp/newrelic.zip -d /tmp \
    && mv /tmp/newrelic /app/newrelic \
    && rm -rf /tmp/newrelic.zip \
    && apk del unzip \
    && addgroup -S quickride && adduser -S quickride -G quickride

COPY --from=build /app/target/quick-ride-*.jar app.jar
COPY newrelic/newrelic.yml /app/newrelic/newrelic.yml
COPY docker-entrypoint.sh /app/docker-entrypoint.sh

RUN chmod +x /app/docker-entrypoint.sh \
    && chown -R quickride:quickride /app

USER quickride

EXPOSE 8080

ENTRYPOINT ["/app/docker-entrypoint.sh"]
