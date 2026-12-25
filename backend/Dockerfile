FROM eclipse-temurin:21-jre-alpine
COPY target/gateway-0.1.jar /app.jar
RUN mkdir -p /data && chown 10001:10001 /data
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=4s CMD wget -qO- http://127.0.0.1:8080/health || exit 1
ENTRYPOINT ["java","-XX:MaxRAMPercentage=65","-jar","/app.jar"]
