FROM node:24-alpine
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --omit=dev --no-audit --no-fund && npm cache clean --force
COPY config.env ./
COPY src/ src/
USER node
EXPOSE 1234
CMD ["node", "--env-file=config.env", "src/server.js"]
