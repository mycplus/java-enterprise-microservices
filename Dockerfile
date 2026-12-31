# Build the executable jar in a JDK image, then copy only its run-time layers into a JRE image.
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
WORKDIR /workspace

# Resolve Maven and the dependencies before copying the source, so a source change keeps this layer.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY services/product-service/pom.xml services/product-service/pom.xml
RUN ./mvnw -B -ntp -pl services/product-service dependency:go-offline

COPY . .
RUN ./mvnw -B -ntp -pl services/product-service -DskipTests package

# Spring Boot 4's tools jar mode splits the application into layers.
RUN cp services/product-service/target/product-service-*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination extracted

FROM eclipse-temurin:25.0.5.1_2-jre-alpine-3.24 AS runtime

# Alpine's JRE has wget but no curl; the Compose health check uses wget.
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app

COPY --from=build --chown=app:app /workspace/extracted/dependencies/ ./
COPY --from=build --chown=app:app /workspace/extracted/spring-boot-loader/ ./
COPY --from=build --chown=app:app /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=app:app /workspace/extracted/application/ ./

USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
