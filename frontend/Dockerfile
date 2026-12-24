# Build the React application in Node.js.
FROM node:22 AS build
WORKDIR /app

# Install the exact locked dependencies.
COPY package.json package-lock.json ./
RUN npm ci

# Create the production files in /app/dist.
COPY . .
RUN npm run build

# Serve the production files with Nginx.
FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
