# The first image has the JDK and builds one service's jar. The second image runs it.
# Build with --build-arg SERVICE=product-service, user-service or inventory-service (and PORT).
FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build
ARG SERVICE=product-service
WORKDIR /workspace

# Dependencies change rarely. Load them before the source, so that a code change can reuse them.
# The parent POM lists every module, so Maven needs every module POM even when it builds one.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY services/product-service/pom.xml services/product-service/
COPY services/user-service/pom.xml services/user-service/
COPY services/inventory-service/pom.xml services/inventory-service/
RUN ./mvnw -B -ntp -pl services/${SERVICE} -am dependency:go-offline

# The tests need Docker themselves, so they run before the image is built, not in here.
COPY services/${SERVICE}/src/main/ services/${SERVICE}/src/main/
RUN ./mvnw -B -ntp -pl services/${SERVICE} -am -DskipTests package
RUN cp services/${SERVICE}/target/${SERVICE}-*.jar application.jar \
    && java -Djarmode=tools -jar application.jar extract --layers --destination layers

FROM eclipse-temurin:25.0.5.1_2-jre-alpine-3.24
ARG PORT=8080
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app

# The files belong to root. The service can read them but not change them.
COPY --from=build /workspace/layers/dependencies/ ./
COPY --from=build /workspace/layers/spring-boot-loader/ ./
COPY --from=build /workspace/layers/snapshot-dependencies/ ./
COPY --from=build /workspace/layers/application/ ./

USER app
EXPOSE ${PORT}
ENTRYPOINT ["java", "-jar", "application.jar"]
