# Build e execucao da API no Render (plano gratuito: 512 MB de RAM)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests && cp target/*.jar app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home vestiarium
COPY --from=build /app/app.jar app.jar
USER vestiarium
EXPOSE 8080
# Serial GC e pilha pequena: cabem em 512 MB com folga
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=65", "-XX:+UseSerialGC", "-Xss512k", "-jar", "app.jar"]
