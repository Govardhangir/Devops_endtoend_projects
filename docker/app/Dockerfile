# syntax=docker/dockerfile:1
ARG BUILDPLATFORM
ARG TARGETPLATFORM
FROM --platform=$BUILDPLATFORM maven:3.10.2-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B verify && mkdir /out && cd /out && jar -xf /build/target/vprofile-v2.war

FROM --platform=$TARGETPLATFORM tomcat:11.0.30-jre25-temurin AS runtime
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* /usr/local/tomcat/webapps/* \
    && useradd -r -u 10001 -s /usr/sbin/nologin vprofile \
    && mkdir -p /usr/local/tomcat/tmpFiles \
    && chown -R 10001:0 /usr/local/tomcat/logs /usr/local/tomcat/temp /usr/local/tomcat/work /usr/local/tomcat/tmpFiles
COPY --from=build /out/ /usr/local/tomcat/webapps/ROOT/
COPY docker/app/context.xml /usr/local/tomcat/conf/context.xml
USER 10001
EXPOSE 8080
CMD ["catalina.sh", "run"]
