# ---- Stage 1: build the jar with Maven ----
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests
# Unpack the jar, so Java reads plain files instead of jars nested inside a jar.
RUN cp target/jobtrack-api-*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --destination extracted

# ---- Stage 2: run it on a small Java runtime image ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 spring
COPY --from=build /app/extracted extracted

# Faster cold starts (free hosting restarts the app after it sleeps): start the
# app once during the build and save every class it loads into a cache (app.jsa).
# Each real start then maps that cache instead of loading thousands of classes
# again. The practice run uses the built-in H2 database and stops as soon as the
# app is ready, so no real database is needed here.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
         -jar extracted/app.jar --server.port=0

USER spring
EXPOSE 8080
# MaxRAMPercentage: size the heap from the container's memory (free plans have 512 MB).
# TieredStopAtLevel=1: skip Java's slowest optimizing compiler, which on a fraction
#   of a CPU mostly competes with the app for time.
# UseSerialGC: the simplest garbage collector, the right choice for one small CPU.
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-XX:MaxRAMPercentage=75.0", "-jar", "extracted/app.jar"]
