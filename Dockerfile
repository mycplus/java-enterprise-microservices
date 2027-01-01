# The first image has the JDK and builds the jar. Nothing of it reaches the final image
# except the four directories copied below.
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
WORKDIR /workspace

# Dependencies change rarely. Load them before the source, so that a code change can reuse them.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY services/product-service/pom.xml services/product-service/
RUN ./mvnw -B -ntp -pl services/product-service dependency:go-offline

# The tests need Docker themselves, so they run before the image is built, not in here.
COPY services/product-service/src/main/ services/product-service/src/main/
RUN ./mvnw -B -ntp -pl services/product-service -DskipTests package
RUN cp services/product-service/target/product-service-*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination layers

FROM eclipse-temurin:25.0.5.1_2-jre-alpine-3.24
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app

# The files belong to root. The service can read them but not change them.
COPY --from=build /workspace/layers/dependencies/ ./
COPY --from=build /workspace/layers/spring-boot-loader/ ./
COPY --from=build /workspace/layers/snapshot-dependencies/ ./
COPY --from=build /workspace/layers/application/ ./

USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "application.jar"]
