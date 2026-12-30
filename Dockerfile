# Compiles the app to a native binary with GraalVM.
FROM ghcr.io/graalvm/native-image-community:25i6-25.0.5.1-ol9 AS build
COPY --from=docker.io/library/maven:3.9.11-eclipse-temurin-25 /usr/share/maven /opt/maven
WORKDIR /app
COPY pom.xml .
COPY src src
RUN /opt/maven/bin/mvn -B -ntp -Pnative -DskipTests native:compile

# The runtime image holds the binary and the C library, and no JVM.
FROM gcr.io/distroless/base-debian13
COPY --from=build /app/target/api /api
# Vercel sends requests to port 80.
ENV PORT=80
EXPOSE 80
ENTRYPOINT ["/api"]
