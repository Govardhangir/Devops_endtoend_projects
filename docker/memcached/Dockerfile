ARG TARGETPLATFORM
FROM --platform=$TARGETPLATFORM memcached:1.6.46-alpine AS base

FROM base AS runtime
CMD ["memcached", "-m", "128", "-c", "1024", "-U", "0"]
