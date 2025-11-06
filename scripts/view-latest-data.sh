#!/bin/bash

# Script to view the latest stock data from S3

SYMBOL=${1:-AAPL}
BUCKET=${2:-stock-data-raw}

echo "Fetching latest data for $SYMBOL from $BUCKET..."

# Get latest object key
LATEST_KEY=$(aws --endpoint-url=http://localhost:4566 s3 ls s3://$BUCKET/raw/$SYMBOL/ | sort | tail -1 | awk '{print $4}')

if [ -z "$LATEST_KEY" ]; then
    echo "No data found for $SYMBOL"
    exit 1
fi

echo "Latest file: raw/$SYMBOL/$LATEST_KEY"
echo ""

# Fetch and display the data
aws --endpoint-url=http://localhost:4566 s3 cp s3://$BUCKET/raw/$SYMBOL/$LATEST_KEY - | python -m json.tool
