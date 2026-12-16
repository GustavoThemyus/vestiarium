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
COPY --from=build /app/app.jar /tmp/app.jar
# Faster start on the free plan (about 0.1 CPU): the jar is unpacked and a training run records the classes it
# loads (class data sharing), without touching any database.
RUN java -Djarmode=tools -jar /tmp/app.jar extract --destination . && rm /tmp/app.jar && \
    java -XX:ArchiveClassesAtExit=classes.jsa -XX:+UseSerialGC -Xss512k -Dspring.context.exit=onRefresh \
      -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -jar app.jar
USER vestiarium
EXPOSE 8080
# Serial GC and small stack fit in 512 MB with room to spare; the quick compiler only, to spend less CPU at start
ENTRYPOINT ["java", "-XX:SharedArchiveFile=classes.jsa", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=65", "-XX:+UseSerialGC", "-Xss512k", "-jar", "app.jar"]
