#!/bin/bash

# Script to view processed stock analysis from S3

SYMBOL=${1:-AAPL}
BUCKET="stock-data-processed"

echo "Fetching latest analysis for $SYMBOL from $BUCKET..."

# Get latest object key
LATEST_KEY=$(aws --endpoint-url=http://localhost:4566 s3 ls s3://$BUCKET/processed/$SYMBOL/ | sort | tail -1 | awk '{print $4}')

if [ -z "$LATEST_KEY" ]; then
    echo "No analysis found for $SYMBOL"
    echo "This might mean:"
    echo "  1. Data hasn't been processed yet"
    echo "  2. The stock symbol is incorrect"
    echo "  3. The services haven't started running"
    exit 1
fi

echo "Latest analysis: processed/$SYMBOL/$LATEST_KEY"
echo ""

# Fetch and display the analysis
aws --endpoint-url=http://localhost:4566 s3 cp s3://$BUCKET/processed/$SYMBOL/$LATEST_KEY - | python -m json.tool

echo ""
echo "=== Analysis Summary ==="
DATA=$(aws --endpoint-url=http://localhost:4566 s3 cp s3://$BUCKET/processed/$SYMBOL/$LATEST_KEY -)

PRICE=$(echo $DATA | python -c "import sys, json; data=json.load(sys.stdin); print(f\"{data.get('current_price', 0):.2f}\")")
CHANGE=$(echo $DATA | python -c "import sys, json; data=json.load(sys.stdin); print(f\"{data.get('price_change_percent', 0):.2f}\")")
TREND=$(echo $DATA | python -c "import sys, json; data=json.load(sys.stdin); print(data.get('trend', 'N/A'))")
VOLATILITY=$(echo $DATA | python -c "import sys, json; data=json.load(sys.stdin); print(f\"{data.get('volatility_percent', 0):.2f}\")")

echo "Symbol: $SYMBOL"
echo "Current Price: \$$PRICE"
echo "Price Change: $CHANGE%"
echo "Trend: $TREND"
echo "Volatility: $VOLATILITY%"
