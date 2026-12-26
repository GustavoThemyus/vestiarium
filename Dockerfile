# Build e execucao da API no Render (plano gratuito: 512 MB de RAM)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B compile spring-boot:process-aot package -DskipTests && cp target/*.jar app.jar

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --no-create-home vestiarium
COPY --from=build /app/app.jar /tmp/app.jar
# Faster start on the free plan (about 0.1 CPU), measured locally: 65 s before, 33 s with these two together.
# 1. Spring AOT (process-aot at build time + spring.aot.enabled) resolves the configuration during the build.
# 2. The Java AOT cache: a training run, without any database, saves the classes already loaded and linked.
# Because AOT fixes the beans at build time, a new @Conditional or @Profile must hold at build time too.
RUN java -Djarmode=tools -jar /tmp/app.jar extract --destination . && rm /tmp/app.jar && \
    java -XX:AOTCacheOutput=app.aot -XX:TieredStopAtLevel=1 -XX:MaxRAMPercentage=65 -XX:+UseSerialGC -Xss512k -Dspring.aot.enabled=true -Dspring.context.exit=onRefresh \
      -Dvestiarium.flyway.skip=true -Dspring.jpa.hibernate.ddl-auto=none \
      -Dspring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect \
      -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
      -jar app.jar
USER vestiarium
EXPOSE 8080
# Serial GC and small stack fit in 512 MB with room to spare; the quick compiler only, to spend less CPU at start
ENTRYPOINT ["java", "-XX:AOTCache=app.aot", "-Dspring.aot.enabled=true", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=65", "-XX:+UseSerialGC", "-Xss512k", "-jar", "app.jar"]
