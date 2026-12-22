FROM node:22-bookworm-slim
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY astro.config.mjs tsconfig.json ./
COPY public public
COPY src src
CMD ["npm", "run", "dev", "--", "--host", "0.0.0.0", "--port", "4321"]
