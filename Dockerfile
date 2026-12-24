# Build the Spring Boot backend in a Java 21 development image.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Copy only the Maven wrapper files first so dependency downloads can be cached.
COPY .mvn .mvn
COPY mvnw mvnw
COPY pom.xml pom.xml

# Fix Windows CRLF line endings and make the Maven wrapper executable.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

# Download dependencies before copying application source.
RUN ./mvnw -B dependency:go-offline

# Copy the backend source and build the jar without running tests.
COPY src src
RUN ./mvnw -B -DskipTests package

# Run the packaged backend in a smaller Java 21 runtime image.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
