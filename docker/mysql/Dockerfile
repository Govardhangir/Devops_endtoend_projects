ARG TARGETPLATFORM
FROM scratch AS config
COPY schema.sql /schema.sql

FROM --platform=$TARGETPLATFORM mysql:9.7.4.1 AS runtime
COPY --from=config /schema.sql /docker-entrypoint-initdb.d/01-schema.sql
