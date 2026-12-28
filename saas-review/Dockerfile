FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
# Tests and formatting are checked in CI, not while building the image.
RUN mvn -B -q package -DskipTests -Dspotless.check.skip=true

FROM eclipse-temurin:21-jre
# Reads the text of receipt screenshots.
RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/target/saas-review-*.jar app.jar
USER 1000
EXPOSE 8080
# Cloud Run sets PORT.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
CMD ["sh", "-c", "exec java -Dserver.port=${PORT:-8080} -jar app.jar"]
