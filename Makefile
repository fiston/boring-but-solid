# ===========================================
# Boring But Solid Chat - Development Commands
# ===========================================

.PHONY: help dev dev-full dev-tools stop clean build test run logs

# Default target
help:
	@echo "Available commands:"
	@echo ""
	@echo "  Development:"
	@echo "    make dev          - Start PostgreSQL & Redis for local development"
	@echo "    make dev-tools    - Start dev services + PgAdmin & Redis Commander"
	@echo "    make dev-full     - Start all services including the app (Docker)"
	@echo "    make run          - Run Spring Boot app locally (requires dev services)"
	@echo "    make stop         - Stop all Docker services"
	@echo "    make clean        - Stop services and remove volumes"
	@echo ""
	@echo "  Build & Test:"
	@echo "    make build        - Build the application"
	@echo "    make test         - Run tests"
	@echo "    make package      - Build JAR package"
	@echo ""
	@echo "  Docker:"
	@echo "    make docker-build - Build Docker image"
	@echo "    make logs         - View app container logs"
	@echo ""
	@echo "  Database:"
	@echo "    make db-shell     - Connect to PostgreSQL shell"
	@echo "    make redis-cli    - Connect to Redis CLI"

# ===========================================
# Development
# ===========================================

# Start only PostgreSQL and Redis for local development
dev:
	@echo "Starting PostgreSQL and Redis..."
	docker-compose -f docker-compose.dev.yml up -d postgres redis
	@echo ""
	@echo "Services started! Run your app with: make run"
	@echo ""
	@echo "Connection details:"
	@echo "  PostgreSQL: localhost:5432 (user: chat, password: chat_password, db: chat)"
	@echo "  Redis:      localhost:6379"

# Start dev services with admin tools (PgAdmin, Redis Commander)
dev-tools:
	@echo "Starting dev services with admin tools..."
	docker-compose -f docker-compose.dev.yml --profile dev up -d
	@echo ""
	@echo "Services started!"
	@echo ""
	@echo "Admin tools:"
	@echo "  PgAdmin:         http://localhost:5050 (admin@chat.local / admin)"
	@echo "  Redis Commander: http://localhost:8081"

# Start all services including the app (full Docker deployment)
dev-full:
	@echo "Building and starting all services..."
	docker-compose --profile full up -d --build
	@echo ""
	@echo "All services started!"
	@echo "  App:     http://localhost:8080"
	@echo "  Swagger: http://localhost:8080/swagger-ui.html"

# Run Spring Boot app locally
run:
	./mvnw spring-boot:run

# Stop all services
stop:
	docker-compose -f docker-compose.dev.yml down
	docker-compose down

# Stop and remove volumes (clean slate)
clean:
	docker-compose -f docker-compose.dev.yml down -v
	docker-compose down -v
	@echo "All services stopped and volumes removed."

# ===========================================
# Build & Test
# ===========================================

build:
	./mvnw compile

test:
	./mvnw test

package:
	./mvnw package -DskipTests

# ===========================================
# Docker
# ===========================================

docker-build:
	docker build -t boring-but-solid-chat .

logs:
	docker-compose logs -f app

# ===========================================
# Database
# ===========================================

db-shell:
	docker exec -it chat-postgres-dev psql -U chat -d chat

redis-cli:
	docker exec -it chat-redis-dev redis-cli
