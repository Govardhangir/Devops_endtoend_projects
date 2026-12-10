ARG TARGETPLATFORM
FROM scratch AS config
COPY Caddyfile /Caddyfile

FROM --platform=$TARGETPLATFORM caddy:2.11.9-alpine AS runtime
COPY --from=config /Caddyfile /etc/caddy/Caddyfile
