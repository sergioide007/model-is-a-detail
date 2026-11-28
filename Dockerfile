# The image packages the jar that ./mvnw package built and tested; it does not build it again.
# Layers go from least to most changed, so a code change ships only the last one.

FROM eclipse-temurin:25-jre AS layers
WORKDIR /layers
COPY target/model-is-a-detail-1.0.0-SNAPSHOT.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home bank
WORKDIR /app
COPY --from=layers /layers/extracted/dependencies/ ./
COPY --from=layers /layers/extracted/spring-boot-loader/ ./
COPY --from=layers /layers/extracted/snapshot-dependencies/ ./
COPY --from=layers /layers/extracted/application/ ./
USER 10001
EXPOSE 8080 8081

# The heap is a share of the container limit, never a fixed -Xmx: the rest of the limit is for
# metaspace, code cache, thread stacks and buffers. Running out of heap ends the process so the
# orchestrator restarts it, instead of leaving a zombie that answers health checks.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:InitialRAMPercentage=30 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
