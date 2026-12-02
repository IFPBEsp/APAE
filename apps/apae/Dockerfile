# syntax=docker/dockerfile:1.7

FROM node:22-alpine@sha256:1314fb30ec37592d5845e5a160d522c0e680972aa534549940b8d73bde88481a AS builder

WORKDIR /app

RUN npm install -g pnpm@10.33.4

COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
COPY apps/apae/package.json ./apps/apae/

RUN pnpm install --frozen-lockfile --shamefully-hoist

COPY . .

ARG NEXT_PUBLIC_API_URL=/apae-geral/api
ENV NEXT_PUBLIC_API_URL=$NEXT_PUBLIC_API_URL
ENV NEXT_TELEMETRY_DISABLED=1

RUN pnpm --filter './apps/apae' --fail-if-no-match build


FROM gcr.io/distroless/nodejs20-debian13:nonroot@sha256:c8da1b6cccb5c6cc4b8826c67353f31c5f7b2719c5517b1312d191b337d8bd99 AS runner

ARG APP_VERSION
ARG VCS_REF

LABEL org.opencontainers.image.title="APAE Geral Frontend" \
      org.opencontainers.image.description="Frontend do sistema APAE" \
      org.opencontainers.image.source="https://github.com/IFPBEsp/APAE" \
      org.opencontainers.image.licenses="MIT" \
      org.opencontainers.image.version=$APP_VERSION \
      org.opencontainers.image.revision=$VCS_REF

# Ajustamos o WORKDIR para apontar direto para dentro da pasta standalone do app apae
WORKDIR /app

ENV NODE_ENV=production
ENV NEXT_TELEMETRY_DISABLED=1
ENV PORT=3000
ENV HOSTNAME=0.0.0.0

COPY --from=builder --chown=65532:65532 /app/apps/apae/public ./apps/apae/public
COPY --from=builder --chown=65532:65532 /app/apps/apae/.next/standalone ./
COPY --from=builder --chown=65532:65532 /app/apps/apae/.next/static ./apps/apae/.next/static

USER 65532:65532

EXPOSE 3000

CMD ["apps/apae/server.js"]
