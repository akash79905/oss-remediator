FROM eclipse-temurin:17-jdk-alpine

RUN apk add --no-cache maven git

WORKDIR /app

COPY target/oss-remediator-*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]