# Trading Application - AWS LocalStack Microservices

A cloud-native trading application built with microservices architecture using AWS services (S3, SQS, SNS) running locally with LocalStack. This project demonstrates modern cloud-native development patterns with Python and Java/Quarkus.

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         Trading System                           │
├─────────────────────────────────────────────────────────────────┤
│                                                                   │
│  ┌──────────────────┐         ┌────────────────────┐            │
│  │  Stock Data      │         │  Data Processor    │            │
│  │  Fetcher         │         │  (Java/Quarkus)    │            │
│  │  (Python)        │         │                    │            │
│  └────────┬─────────┘         └─────────┬──────────┘            │
│           │                              │                       │
│           │  Publish                     │  Consume              │
│           │                              │                       │
│           ▼                              ▼                       │
│  ┌─────────────────────────────────────────────────────┐        │
│  │              LocalStack (AWS Services)              │        │
│  │  ┌──────────┐  ┌──────────┐  ┌──────────┐          │        │
│  │  │   SQS    │  │    S3    │  │   SNS    │          │        │
│  │  │  Queue   │  │ Buckets  │  │  Topics  │          │        │
│  │  └──────────┘  └──────────┘  └──────────┘          │        │
│  └─────────────────────────────────────────────────────┘        │
│                                                                   │
└─────────────────────────────────────────────────────────────────┘
```

## Services

### 1. Stock Data Fetcher (Python)
- **Purpose**: Fetches real-time stock data from Yahoo Finance API
- **Technology**: Python 3.11
- **AWS Services Used**:
  - **S3**: Stores raw stock data
  - **SQS**: Publishes stock data events
- **Features**:
  - Fetches data for configurable stock symbols
  - Runs on configurable intervals
  - Stores raw JSON data to S3
  - Sends notifications via SQS

### 2. Data Processor (Java/Quarkus)
- **Purpose**: Processes stock data, performs analysis, and generates alerts
- **Technology**: Java 17 + Quarkus
- **AWS Services Used**:
  - **SQS**: Consumes stock data events
  - **S3**: Retrieves raw data and stores processed analysis
  - **SNS**: Publishes alerts for significant price movements
- **Features**:
  - Scheduled SQS message polling
  - Stock data analysis (price changes, volatility, trends)
  - Automatic alert generation
  - REST API for health checks and service info

### 3. LocalStack
- **Purpose**: Local AWS cloud stack for development
- **Services Enabled**: S3, SQS, SNS
- **Resources Created**:
  - S3 Buckets: `stock-data-raw`, `stock-data-processed`
  - SQS Queue: `stock-data-queue`
  - SNS Topic: `stock-alerts`

## Prerequisites

- Docker and Docker Compose
- 8GB+ RAM recommended
- Ports available: 4566, 8080

## Quick Start

### 1. Clone and Navigate

```bash
cd LocalStack_Learning_TradingProject
```

### 2. Start the Application

```bash
docker-compose up --build
```

This will:
1. Start LocalStack and initialize AWS resources
2. Build and start the Python Stock Data Fetcher
3. Build and start the Java/Quarkus Data Processor

### 3. Verify Services

**Check LocalStack:**
```bash
docker logs localstack
```

**Check Stock Data Fetcher:**
```bash
docker logs stock-data-fetcher
```

**Check Data Processor:**
```bash
docker logs data-processor
```

**Health Check API:**
```bash
curl http://localhost:8080/api/stocks/health
curl http://localhost:8080/api/stocks/info
```

## Configuration

### Environment Variables

#### Stock Data Fetcher
- `STOCK_SYMBOLS`: Comma-separated stock symbols (default: `AAPL,GOOGL,MSFT,AMZN,TSLA`)
- `FETCH_INTERVAL`: Fetch interval in seconds (default: `60`)
- `SQS_QUEUE_NAME`: SQS queue name (default: `stock-data-queue`)
- `S3_BUCKET_NAME`: S3 bucket for raw data (default: `stock-data-raw`)

#### Data Processor
- `SQS_QUEUE_NAME`: SQS queue name (default: `stock-data-queue`)
- `S3_BUCKET_PROCESSED`: S3 bucket for processed data (default: `stock-data-processed`)
- `SNS_TOPIC_NAME`: SNS topic name (default: `stock-alerts`)

### Customizing Stock Symbols

Edit `docker-compose.yml`:

```yaml
services:
  stock-data-fetcher:
    environment:
      - STOCK_SYMBOLS=AAPL,GOOGL,MSFT,AMZN,TSLA,NVDA,META
      - FETCH_INTERVAL=30  # Fetch every 30 seconds
```

## AWS Services Integration

### Working with LocalStack

**List S3 Buckets:**
```bash
aws --endpoint-url=http://localhost:4566 s3 ls
```

**List Objects in Bucket:**
```bash
aws --endpoint-url=http://localhost:4566 s3 ls s3://stock-data-raw/ --recursive
```

**Read an Object:**
```bash
aws --endpoint-url=http://localhost:4566 s3 cp s3://stock-data-raw/raw/AAPL/20240101_120000.json -
```

**Check SQS Queue:**
```bash
aws --endpoint-url=http://localhost:4566 sqs list-queues
```

**Receive Messages:**
```bash
QUEUE_URL=$(aws --endpoint-url=http://localhost:4566 sqs get-queue-url --queue-name stock-data-queue --query 'QueueUrl' --output text)
aws --endpoint-url=http://localhost:4566 sqs receive-message --queue-url $QUEUE_URL
```

**List SNS Topics:**
```bash
aws --endpoint-url=http://localhost:4566 sns list-topics
```

## Data Flow

1. **Stock Data Fetcher** fetches stock data from Yahoo Finance API every 60 seconds
2. Raw data is stored in S3 bucket `stock-data-raw` at path `raw/{symbol}/{timestamp}.json`
3. A message is published to SQS queue `stock-data-queue` with metadata
4. **Data Processor** polls the SQS queue every 10 seconds
5. For each message, it:
   - Fetches raw data from S3
   - Analyzes the data (price changes, volatility, trends)
   - Stores processed analysis in S3 bucket `stock-data-processed`
   - Publishes alerts to SNS topic `stock-alerts` if significant changes detected
   - Deletes the processed message from SQS

## Alert Conditions

The Data Processor generates alerts when:
- Price change > 5% (up or down)
- Volatility > 3%

## Sample Data

### Raw Stock Data (S3)
```json
{
  "symbol": "AAPL",
  "timestamp": "2024-01-15T10:30:00",
  "current_price": 185.50,
  "open": 183.20,
  "high": 186.00,
  "low": 182.80,
  "volume": 52340000,
  "market_cap": 2850000000000,
  "pe_ratio": 28.5,
  "company_name": "Apple Inc.",
  "sector": "Technology"
}
```

### Processed Analysis (S3)
```json
{
  "symbol": "AAPL",
  "timestamp": "2024-01-15T10:30:00",
  "current_price": 185.50,
  "company_name": "Apple Inc.",
  "sector": "Technology",
  "price_change": 2.30,
  "price_change_percent": 1.26,
  "day_range": 3.20,
  "volatility_percent": 1.75,
  "volume": 52340000,
  "market_cap": 2850000000000,
  "pe_ratio": 28.5,
  "trend": "UPWARD"
}
```

### SQS Message
```json
{
  "symbol": "AAPL",
  "timestamp": "2024-01-15T10:30:00",
  "current_price": 185.50,
  "s3_location": "s3://stock-data-raw/raw/AAPL/20240115_103000.json",
  "message_type": "STOCK_DATA_UPDATE"
}
```

## Development

### Running Services Individually

**LocalStack only:**
```bash
docker-compose up localstack
```

**Stock Data Fetcher only:**
```bash
cd stock-data-fetcher
pip install -r requirements.txt
export AWS_ENDPOINT_URL=http://localhost:4566
python app.py
```

**Data Processor only:**
```bash
cd data-processor
mvn clean package
java -jar target/quarkus-app/quarkus-run.jar
```

### Building for Production

For the Data Processor, you can build a native image with Quarkus:

```bash
cd data-processor
mvn package -Pnative
```

## Monitoring and Logs

**View all logs:**
```bash
docker-compose logs -f
```

**View specific service logs:**
```bash
docker-compose logs -f stock-data-fetcher
docker-compose logs -f data-processor
docker-compose logs -f localstack
```

## Stopping the Application

```bash
docker-compose down
```

**Clean up volumes:**
```bash
docker-compose down -v
```

## Extending the Application

This architecture is designed to be extensible. You can add:

### New Microservices
- **Portfolio Manager**: Track user stock portfolios
- **Trading Engine**: Execute buy/sell orders
- **Notification Service**: Send email/SMS alerts
- **Analytics Dashboard**: Visualize stock trends
- **ML Predictor**: Price prediction using machine learning

### New AWS Services
- **DynamoDB**: Store user data and portfolios
- **Lambda**: Serverless functions for event processing
- **API Gateway**: RESTful API management
- **EventBridge**: Complex event routing
- **CloudWatch**: Metrics and monitoring

### Example: Adding a New Service

1. Create a new directory for your service
2. Add service to `docker-compose.yml`
3. Connect to existing queues/topics or create new ones
4. Update `localstack-init/setup-resources.sh` with new AWS resources

## Troubleshooting

### Services not starting
- Ensure Docker has enough memory (8GB+ recommended)
- Check if ports 4566 and 8080 are available
- Verify Docker Compose version: `docker-compose --version`

### No data flowing
- Check if LocalStack is ready: `docker logs localstack`
- Verify AWS resources are created: `aws --endpoint-url=http://localhost:4566 s3 ls`
- Check Stock Data Fetcher logs for API errors

### Quarkus build errors
- Ensure Java 17 is available in the container
- Check Maven dependencies are downloaded
- Increase Docker build timeout if needed

## Resources

- [LocalStack Documentation](https://docs.localstack.cloud/)
- [Quarkus Documentation](https://quarkus.io/)
- [AWS SDK for Python (Boto3)](https://boto3.amazonaws.com/v1/documentation/api/latest/index.html)
- [yfinance Documentation](https://pypi.org/project/yfinance/)

## License

This project is for educational purposes.

## Next Steps

Consider implementing:
- [ ] User authentication and portfolios
- [ ] WebSocket for real-time updates
- [ ] Trading strategy backtesting
- [ ] Machine learning price predictions
- [ ] Web dashboard for visualization
- [ ] Mobile app integration
- [ ] Historical data analysis
- [ ] Options and derivatives support
