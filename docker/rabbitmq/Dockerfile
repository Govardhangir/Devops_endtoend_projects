ARG TARGETPLATFORM
FROM scratch AS config
COPY start.sh /start.sh

FROM --platform=$TARGETPLATFORM rabbitmq:4.4.0 AS runtime
COPY --from=config --chmod=755 /start.sh /usr/local/bin/vprofile-rabbitmq
ENTRYPOINT ["vprofile-rabbitmq"]
CMD ["rabbitmq-server"]
