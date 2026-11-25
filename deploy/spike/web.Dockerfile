FROM node:24-bookworm-slim AS build
WORKDIR /src
COPY --from=frontend /package.json /package-lock.json ./
RUN npm ci
COPY --from=frontend /index.html /tsconfig.json /tsconfig.app.json /tsconfig.node.json /vite.config.ts ./
COPY --from=frontend /public ./public
COPY --from=frontend /src ./src
ENV VITE_API_URL=/api
RUN npm run build

FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist /usr/share/nginx/html
