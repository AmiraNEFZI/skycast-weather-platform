FROM eclipse-temurin:17
EXPOSE 9082
ADD target/irrigation-service-0.0.1-SNAPSHOT.jar irrigation.jar
ENTRYPOINT ["java", "-jar", "irrigation.jar"]
