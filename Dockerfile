FROM maven:3.9.9-eclipse-temurin-21

WORKDIR /tests

# Resolve dependencies first so they are cached between builds
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src

# The API under test. Override with -e BASE_URL=... when running the container.
ENV BASE_URL=http://host.docker.internal:8080

CMD ["sh", "-c", "mvn -B clean test -Dbase.url=$BASE_URL"]
