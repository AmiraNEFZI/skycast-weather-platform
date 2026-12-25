# syntax=docker/dockerfile:1
# Site Angular (contexte de build : Frontend). Rien n'est ajoute dans le dossier Frontend.
FROM node:24-slim AS builder
WORKDIR /app
ENV NG_CLI_ANALYTICS=false
COPY package*.json ./
RUN if [ -f package-lock.json ]; then npm ci --no-audit --no-fund; else npm install --no-audit --no-fund; fi
COPY . .
RUN npx ng build

FROM nginx:1.29-alpine
COPY --from=builder /app/dist/skycast-frontend/browser /usr/share/nginx/html
# Toutes les adresses inconnues renvoient index.html (routes Angular)
COPY <<'EOF' /etc/nginx/conf.d/default.conf
server {
    listen 80;
    root /usr/share/nginx/html;
    location / {
        try_files $uri $uri/ /index.html;
    }
}
EOF
