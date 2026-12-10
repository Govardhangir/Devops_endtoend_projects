ARG TARGETPLATFORM
FROM scratch AS config
COPY setup.sh start.sh /scripts/

FROM --platform=$TARGETPLATFORM alpine:3.24.4 AS setup
RUN apk add --no-cache curl
COPY --from=config --chmod=755 /scripts/setup.sh /usr/local/bin/vprofile-elasticsearch-setup
USER 10001
ENTRYPOINT ["/usr/local/bin/vprofile-elasticsearch-setup"]

FROM --platform=$TARGETPLATFORM docker.elastic.co/elasticsearch/elasticsearch:9.6.0 AS runtime
COPY --from=config --chmod=755 /scripts/start.sh /usr/local/bin/vprofile-elasticsearch
ENTRYPOINT ["/usr/local/bin/vprofile-elasticsearch"]
CMD ["eswrapper"]
