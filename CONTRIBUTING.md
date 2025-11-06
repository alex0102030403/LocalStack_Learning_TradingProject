# Contributing to Trading Application

Thank you for your interest in contributing! This document provides guidelines for extending the application with new microservices and features.

## Adding a New Microservice

### 1. Create Service Directory

```bash
mkdir my-new-service
cd my-new-service
```

### 2. Choose Your Technology Stack

The application supports any technology that can work with AWS SDK:
- Python (boto3)
- Java (AWS SDK for Java / Quarkus)
- Node.js (AWS SDK for JavaScript)
- Go (AWS SDK for Go)
- .NET (AWS SDK for .NET)

### 3. Implement AWS Service Integration

**Endpoint Configuration:**
```
AWS_ENDPOINT_URL=http://localstack:4566
AWS_ACCESS_KEY_ID=test
AWS_SECRET_ACCESS_KEY=test
AWS_DEFAULT_REGION=us-east-1
```

### 4. Add to Docker Compose

Edit `docker-compose.yml`:

```yaml
  my-new-service:
    build:
      context: ./my-new-service
      dockerfile: Dockerfile
    container_name: my-new-service
    environment:
      - AWS_ENDPOINT_URL=http://localstack:4566
      - AWS_ACCESS_KEY_ID=test
      - AWS_SECRET_ACCESS_KEY=test
      - AWS_DEFAULT_REGION=us-east-1
    depends_on:
      - localstack
    networks:
      - trading-network
```

### 5. Create Required AWS Resources

Edit `localstack-init/setup-resources.sh` to add any new AWS resources:

```bash
# Create new SQS queue
awslocal sqs create-queue --queue-name my-service-queue

# Create new S3 bucket
awslocal s3 mb s3://my-service-data

# Create new SNS topic
awslocal sns create-topic --name my-service-events
```

## Microservice Ideas

### Portfolio Manager
**Purpose**: Track user portfolios and holdings

**Tech Stack**: Python + FastAPI + DynamoDB

**Features**:
- User portfolio CRUD operations
- Position tracking
- Performance calculations
- REST API for frontend

**AWS Services**:
- DynamoDB: Store user portfolios
- S3: Store historical snapshots
- SNS: Publish portfolio events

### Trading Engine
**Purpose**: Execute buy/sell orders

**Tech Stack**: Java + Quarkus + SQS

**Features**:
- Order validation
- Trade execution simulation
- Order history
- Transaction logging

**AWS Services**:
- SQS: Order queue
- DynamoDB: Order history
- SNS: Trade notifications

### Notification Service
**Purpose**: Send alerts via email/SMS

**Tech Stack**: Node.js + Express + SNS/SES

**Features**:
- Email notifications
- SMS alerts
- Push notifications
- User preferences

**AWS Services**:
- SNS: Message aggregation
- SES: Email delivery
- SQS: Notification queue

### Analytics Dashboard Backend
**Purpose**: Provide data for visualization

**Tech Stack**: Python + Flask + Pandas

**Features**:
- Aggregate stock statistics
- Historical trend analysis
- Real-time metrics
- GraphQL or REST API

**AWS Services**:
- S3: Read processed data
- DynamoDB: Cache results
- ElastiCache: Real-time metrics

### ML Price Predictor
**Purpose**: Predict stock prices using ML

**Tech Stack**: Python + scikit-learn/TensorFlow

**Features**:
- Train models on historical data
- Generate predictions
- Model versioning
- Batch processing

**AWS Services**:
- S3: Model storage and data
- SQS: Prediction requests
- Lambda: Inference functions

## Best Practices

### 1. Service Design
- Follow single responsibility principle
- Use asynchronous communication (SQS/SNS)
- Implement health check endpoints
- Add proper logging

### 2. Error Handling
- Retry logic for AWS operations
- Dead letter queues for failed messages
- Graceful degradation
- Circuit breakers

### 3. Configuration
- Use environment variables
- Provide sensible defaults
- Document all configuration options

### 4. Testing
- Unit tests for business logic
- Integration tests with LocalStack
- Load testing for scalability

### 5. Documentation
- Update README.md
- Add service-specific documentation
- Document API endpoints
- Provide usage examples

## Development Workflow

### 1. Set Up Development Environment

```bash
# Start LocalStack only
docker-compose up localstack

# Run your service locally
cd my-service
python app.py  # or npm start, mvn quarkus:dev, etc.
```

### 2. Test Changes

```bash
# Use helper scripts
./scripts/view-latest-data.sh AAPL
./scripts/view-queue-messages.sh
./scripts/view-analysis.sh MSFT

# Check AWS resources
make test-aws

# View logs
docker-compose logs -f my-service
```

### 3. Build and Test with Docker

```bash
# Build your service
docker-compose build my-service

# Start all services
docker-compose up
```

## Code Style

### Python
- Follow PEP 8
- Use type hints
- Add docstrings
- Use `black` for formatting

### Java
- Follow Google Java Style Guide
- Use meaningful variable names
- Add JavaDoc comments
- Use Maven for dependency management

## Adding New AWS Services

### Example: Adding DynamoDB

**1. Update docker-compose.yml:**
```yaml
  localstack:
    environment:
      - SERVICES=s3,sqs,sns,dynamodb
```

**2. Create table in setup script:**
```bash
awslocal dynamodb create-table \
    --table-name portfolios \
    --attribute-definitions \
        AttributeName=userId,AttributeType=S \
    --key-schema \
        AttributeName=userId,KeyType=HASH \
    --billing-mode PAY_PER_REQUEST
```

**3. Use in your service:**
```python
import boto3

dynamodb = boto3.resource(
    'dynamodb',
    endpoint_url='http://localstack:4566'
)
table = dynamodb.Table('portfolios')
```

## Common Patterns

### 1. Producer Pattern (Publishing to Queue/Topic)

```python
# Publish to SQS
sqs.send_message(
    QueueUrl=queue_url,
    MessageBody=json.dumps(data)
)

# Publish to SNS
sns.publish(
    TopicArn=topic_arn,
    Message=json.dumps(data)
)
```

### 2. Consumer Pattern (Processing from Queue)

```java
// Poll SQS
ReceiveMessageRequest request = ReceiveMessageRequest.builder()
    .queueUrl(queueUrl)
    .maxNumberOfMessages(10)
    .waitTimeSeconds(5)
    .build();

List<Message> messages = sqsClient.receiveMessage(request).messages();
```

### 3. Storage Pattern (S3)

```python
# Write to S3
s3.put_object(
    Bucket=bucket_name,
    Key=key,
    Body=json.dumps(data)
)

# Read from S3
response = s3.get_object(
    Bucket=bucket_name,
    Key=key
)
data = json.loads(response['Body'].read())
```

## Troubleshooting

### Service can't connect to LocalStack
- Ensure using `http://localstack:4566` from Docker
- Use `http://localhost:4566` when running locally
- Check network configuration in docker-compose.yml

### Messages not being processed
- Check queue visibility timeout
- Verify message format
- Check service logs for errors
- Ensure queue URL is correct

### S3 operations failing
- Verify bucket exists
- Check endpoint URL configuration
- Ensure credentials are set

## Questions?

Feel free to open an issue for:
- Feature requests
- Bug reports
- Architecture questions
- Integration help

Happy coding!
