#!/bin/bash

echo "Initializing LocalStack AWS resources..."

# Wait for LocalStack to be ready
sleep 5

# Create S3 buckets
echo "Creating S3 buckets..."
awslocal s3 mb s3://stock-data-raw
awslocal s3 mb s3://stock-data-processed

# Create SQS queue
echo "Creating SQS queue..."
awslocal sqs create-queue --queue-name stock-data-queue

# Create SNS topic
echo "Creating SNS topic..."
awslocal sns create-topic --name stock-alerts

# Get queue ARN and topic ARN
QUEUE_URL=$(awslocal sqs get-queue-url --queue-name stock-data-queue --query 'QueueUrl' --output text)
QUEUE_ARN=$(awslocal sqs get-queue-attributes --queue-url $QUEUE_URL --attribute-names QueueArn --query 'Attributes.QueueArn' --output text)
TOPIC_ARN=$(awslocal sns list-topics --query 'Topics[?contains(TopicArn, `stock-alerts`)].TopicArn' --output text)

# Subscribe queue to SNS topic (for future use)
echo "Subscribing SQS to SNS..."
awslocal sns subscribe --topic-arn $TOPIC_ARN --protocol sqs --notification-endpoint $QUEUE_ARN

echo "LocalStack resources initialized successfully!"
echo "S3 Buckets: stock-data-raw, stock-data-processed"
echo "SQS Queue: stock-data-queue"
echo "SNS Topic: stock-alerts"
