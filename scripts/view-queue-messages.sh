#!/bin/bash

# Script to view messages in the SQS queue

QUEUE_NAME=${1:-stock-data-queue}

echo "Fetching messages from queue: $QUEUE_NAME"
echo ""

# Get queue URL
QUEUE_URL=$(aws --endpoint-url=http://localhost:4566 sqs get-queue-url --queue-name $QUEUE_NAME --query 'QueueUrl' --output text 2>/dev/null)

if [ -z "$QUEUE_URL" ]; then
    echo "Queue not found: $QUEUE_NAME"
    exit 1
fi

echo "Queue URL: $QUEUE_URL"
echo ""

# Get queue attributes
echo "=== Queue Attributes ==="
aws --endpoint-url=http://localhost:4566 sqs get-queue-attributes \
    --queue-url $QUEUE_URL \
    --attribute-names All \
    --query 'Attributes' \
    --output json | python -m json.tool

echo ""
echo "=== Messages (non-destructive peek) ==="

# Receive messages without deleting
for i in {1..5}; do
    MESSAGE=$(aws --endpoint-url=http://localhost:4566 sqs receive-message \
        --queue-url $QUEUE_URL \
        --max-number-of-messages 1 \
        --visibility-timeout 0 \
        --wait-time-seconds 1 2>/dev/null)

    if [ -z "$MESSAGE" ] || [ "$MESSAGE" == "{}" ]; then
        if [ $i -eq 1 ]; then
            echo "No messages in queue"
        fi
        break
    fi

    echo "Message $i:"
    echo "$MESSAGE" | python -m json.tool
    echo ""
done
