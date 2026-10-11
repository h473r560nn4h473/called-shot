# syntax=docker/dockerfile:1
# 화면을 빌드해 Nginx 이미지에 담는다. Nginx 설정은 compose 가 deploy/nginx 에서 붙인다.
FROM node:24-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY . .
# 카카오 지도 JavaScript 키는 브라우저에 그대로 실리는 공개 키라 빌드 때 넣는다.
ARG VITE_KAKAO_JS_KEY
RUN npm run build

FROM nginx:1.28-alpine
COPY --from=build /src/dist /usr/share/nginx/html
