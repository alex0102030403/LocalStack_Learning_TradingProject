.PHONY: help build up down logs clean test-aws check-health

help:
	@echo "Trading Application - Make Commands"
	@echo ""
	@echo "  make build        - Build all Docker images"
	@echo "  make up           - Start all services"
	@echo "  make down         - Stop all services"
	@echo "  make logs         - View all logs"
	@echo "  make clean        - Clean up containers and volumes"
	@echo "  make test-aws     - Test LocalStack AWS services"
	@echo "  make check-health - Check service health"
	@echo ""

build:
	@echo "Building all services..."
	docker-compose build

up:
	@echo "Starting all services..."
	docker-compose up -d
	@echo "Services started. Use 'make logs' to view logs"

down:
	@echo "Stopping all services..."
	docker-compose down

logs:
	docker-compose logs -f

clean:
	@echo "Cleaning up..."
	docker-compose down -v
	rm -rf localstack-data/

test-aws:
	@echo "Testing LocalStack AWS services..."
	@echo "\n=== S3 Buckets ==="
	aws --endpoint-url=http://localhost:4566 s3 ls
	@echo "\n=== SQS Queues ==="
	aws --endpoint-url=http://localhost:4566 sqs list-queues
	@echo "\n=== SNS Topics ==="
	aws --endpoint-url=http://localhost:4566 sns list-topics
	@echo "\n=== S3 Raw Data Objects (sample) ==="
	aws --endpoint-url=http://localhost:4566 s3 ls s3://stock-data-raw/raw/ --recursive | head -10
	@echo "\n=== S3 Processed Data Objects (sample) ==="
	aws --endpoint-url=http://localhost:4566 s3 ls s3://stock-data-processed/processed/ --recursive | head -10

check-health:
	@echo "Checking service health..."
	@echo "\n=== LocalStack ==="
	@curl -s http://localhost:4566/_localstack/health | python -m json.tool || echo "LocalStack not ready"
	@echo "\n=== Data Processor Health ==="
	@curl -s http://localhost:8080/api/stocks/health | python -m json.tool || echo "Data Processor not ready"
	@echo "\n=== Docker Services ==="
	@docker-compose ps
