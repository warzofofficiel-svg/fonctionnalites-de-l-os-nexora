FROM gradle:8.14-jdk21 AS build
WORKDIR /src
COPY . .
RUN gradle --no-daemon installDist
FROM eclipse-temurin:21-jre
RUN useradd -r nexora && mkdir /data && chown nexora /data
COPY --from=build /src/build/install/nexora-cloud /app
USER nexora
ENV HOST=0.0.0.0 NEXORA_DATA=/data
VOLUME /data
EXPOSE 8080
CMD ["/app/bin/nexora-cloud"]
