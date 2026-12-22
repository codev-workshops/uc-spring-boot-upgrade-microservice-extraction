# syntax=docker/dockerfile:1
FROM node:16 AS deps
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

FROM node:16 AS build
WORKDIR /app
# Optional: inlined into the browser bundle at build time. Leave unset to use the
# same-origin `/api` prefix, which lets one image run in every environment.
ARG NEXT_PUBLIC_API_URL=
ARG NEXT_PUBLIC_DEFAULT_PROFILE_IMAGE=
ARG NEXT_PUBLIC_DEFAULT_LIMIT=
ENV NEXT_PUBLIC_API_URL=$NEXT_PUBLIC_API_URL \
    NEXT_PUBLIC_DEFAULT_PROFILE_IMAGE=$NEXT_PUBLIC_DEFAULT_PROFILE_IMAGE \
    NEXT_PUBLIC_DEFAULT_LIMIT=$NEXT_PUBLIC_DEFAULT_LIMIT \
    NEXT_TELEMETRY_DISABLED=1
COPY --from=deps /app/node_modules ./node_modules
COPY . .
RUN npm run build && npm prune --production

FROM node:16-slim AS runtime
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    PORT=3000
COPY --from=build --chown=node:node /app/package.json ./
COPY --from=build --chown=node:node /app/node_modules ./node_modules
COPY --from=build --chown=node:node /app/public ./public
COPY --from=build --chown=node:node /app/.next ./.next
USER node
EXPOSE 3000
CMD ["sh", "-c", "exec node_modules/.bin/next start -p ${PORT}"]
