# ---------- Etapa 1: compilar con Maven ----------
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- Etapa 2: imagen liviana solo con el JRE ----------
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/streamnova-*.jar app.jar
# Render define la variable PORT; en local la app usa 8098
ENV JAVA_OPTS="-Xmx384m"
EXPOSE 8098
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
