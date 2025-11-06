import os
import json
import time
import logging
from datetime import datetime
from typing import List, Dict
import yfinance as yf
import boto3
from botocore.config import Config

# Configure logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)


class StockDataFetcher:
    def __init__(self):
        self.aws_endpoint = os.getenv('AWS_ENDPOINT_URL', 'http://localhost:4566')
        self.region = os.getenv('AWS_DEFAULT_REGION', 'us-east-1')
        self.queue_name = os.getenv('SQS_QUEUE_NAME', 'stock-data-queue')
        self.bucket_name = os.getenv('S3_BUCKET_NAME', 'stock-data-raw')
        self.fetch_interval = int(os.getenv('FETCH_INTERVAL', '60'))
        self.stock_symbols = os.getenv('STOCK_SYMBOLS', 'AAPL,GOOGL,MSFT').split(',')

        # Initialize AWS clients with LocalStack endpoint
        config = Config(
            region_name=self.region,
            signature_version='s3v4',
            retries={'max_attempts': 3}
        )

        self.s3_client = boto3.client(
            's3',
            endpoint_url=self.aws_endpoint,
            config=config
        )

        self.sqs_client = boto3.client(
            'sqs',
            endpoint_url=self.aws_endpoint,
            config=config
        )

        self.queue_url = None
        logger.info(f"Initialized StockDataFetcher for symbols: {self.stock_symbols}")

    def get_queue_url(self):
        """Get SQS queue URL"""
        if not self.queue_url:
            try:
                response = self.sqs_client.get_queue_url(QueueName=self.queue_name)
                self.queue_url = response['QueueUrl']
                logger.info(f"Got queue URL: {self.queue_url}")
            except Exception as e:
                logger.error(f"Error getting queue URL: {e}")
                raise
        return self.queue_url

    def fetch_stock_data(self, symbol: str) -> Dict:
        """Fetch stock data from Yahoo Finance"""
        try:
            logger.info(f"Fetching data for {symbol}")
            ticker = yf.Ticker(symbol)

            # Get current data
            info = ticker.info
            hist = ticker.history(period="1d", interval="1m")

            if hist.empty:
                logger.warning(f"No historical data for {symbol}")
                return None

            latest = hist.iloc[-1]

            stock_data = {
                'symbol': symbol,
                'timestamp': datetime.now().isoformat(),
                'current_price': float(latest['Close']),
                'open': float(latest['Open']),
                'high': float(latest['High']),
                'low': float(latest['Low']),
                'volume': int(latest['Volume']),
                'market_cap': info.get('marketCap', 0),
                'pe_ratio': info.get('trailingPE', 0),
                'company_name': info.get('shortName', symbol),
                'sector': info.get('sector', 'Unknown'),
            }

            logger.info(f"Successfully fetched data for {symbol}: ${stock_data['current_price']}")
            return stock_data

        except Exception as e:
            logger.error(f"Error fetching data for {symbol}: {e}")
            return None

    def store_to_s3(self, stock_data: Dict):
        """Store raw stock data to S3"""
        try:
            timestamp = datetime.now().strftime('%Y%m%d_%H%M%S')
            key = f"raw/{stock_data['symbol']}/{timestamp}.json"

            self.s3_client.put_object(
                Bucket=self.bucket_name,
                Key=key,
                Body=json.dumps(stock_data),
                ContentType='application/json'
            )

            logger.info(f"Stored data to S3: {key}")
            return key

        except Exception as e:
            logger.error(f"Error storing to S3: {e}")
            raise

    def send_to_queue(self, stock_data: Dict, s3_key: str):
        """Send stock data notification to SQS"""
        try:
            message = {
                'symbol': stock_data['symbol'],
                'timestamp': stock_data['timestamp'],
                'current_price': stock_data['current_price'],
                's3_location': f"s3://{self.bucket_name}/{s3_key}",
                'message_type': 'STOCK_DATA_UPDATE'
            }

            queue_url = self.get_queue_url()

            response = self.sqs_client.send_message(
                QueueUrl=queue_url,
                MessageBody=json.dumps(message),
                MessageAttributes={
                    'Symbol': {'StringValue': stock_data['symbol'], 'DataType': 'String'},
                    'MessageType': {'StringValue': 'STOCK_DATA_UPDATE', 'DataType': 'String'}
                }
            )

            logger.info(f"Sent message to SQS: {response['MessageId']}")

        except Exception as e:
            logger.error(f"Error sending to SQS: {e}")
            raise

    def process_stock(self, symbol: str):
        """Fetch, store, and queue stock data"""
        try:
            # Fetch data
            stock_data = self.fetch_stock_data(symbol)
            if not stock_data:
                return

            # Store to S3
            s3_key = self.store_to_s3(stock_data)

            # Send to SQS
            self.send_to_queue(stock_data, s3_key)

            logger.info(f"Successfully processed {symbol}")

        except Exception as e:
            logger.error(f"Error processing {symbol}: {e}")

    def run(self):
        """Main loop to fetch stock data periodically"""
        logger.info("Starting Stock Data Fetcher...")
        logger.info(f"Fetch interval: {self.fetch_interval} seconds")

        # Wait for LocalStack to be ready
        time.sleep(10)

        while True:
            try:
                logger.info(f"Fetching data for {len(self.stock_symbols)} symbols...")

                for symbol in self.stock_symbols:
                    self.process_stock(symbol.strip())

                logger.info(f"Batch complete. Waiting {self.fetch_interval} seconds...")
                time.sleep(self.fetch_interval)

            except KeyboardInterrupt:
                logger.info("Shutting down...")
                break
            except Exception as e:
                logger.error(f"Error in main loop: {e}")
                time.sleep(5)


if __name__ == '__main__':
    fetcher = StockDataFetcher()
    fetcher.run()
