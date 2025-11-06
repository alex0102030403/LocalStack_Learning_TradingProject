package com.trading.processor;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.scheduler.Scheduled;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.*;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class StockDataProcessor {

    private static final Logger LOG = Logger.getLogger(StockDataProcessor.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();

    @Inject
    S3Client s3Client;

    @Inject
    SqsClient sqsClient;

    @Inject
    SnsClient snsClient;

    @ConfigProperty(name = "sqs.queue.name")
    String queueName;

    @ConfigProperty(name = "s3.bucket.processed")
    String processedBucket;

    @ConfigProperty(name = "sns.topic.name")
    String topicName;

    private String queueUrl;
    private String topicArn;

    @Scheduled(every = "10s", delayed = "15s")
    public void pollMessages() {
        try {
            if (queueUrl == null) {
                initializeQueue();
            }

            if (topicArn == null) {
                initializeTopic();
            }

            ReceiveMessageRequest receiveRequest = ReceiveMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .maxNumberOfMessages(10)
                    .waitTimeSeconds(5)
                    .messageAttributeNames("All")
                    .build();

            ReceiveMessageResponse response = sqsClient.receiveMessage(receiveRequest);
            List<Message> messages = response.messages();

            if (!messages.isEmpty()) {
                LOG.infof("Received %d messages from queue", messages.size());

                for (Message message : messages) {
                    processMessage(message);
                }
            }

        } catch (Exception e) {
            LOG.error("Error polling messages", e);
        }
    }

    private void initializeQueue() {
        try {
            GetQueueUrlRequest getQueueRequest = GetQueueUrlRequest.builder()
                    .queueName(queueName)
                    .build();

            GetQueueUrlResponse response = sqsClient.getQueueUrl(getQueueRequest);
            queueUrl = response.queueUrl();
            LOG.infof("Initialized queue URL: %s", queueUrl);
        } catch (Exception e) {
            LOG.error("Error initializing queue", e);
        }
    }

    private void initializeTopic() {
        try {
            var topics = snsClient.listTopics();
            topicArn = topics.topics().stream()
                    .filter(topic -> topic.topicArn().contains(topicName))
                    .findFirst()
                    .map(software.amazon.awssdk.services.sns.model.Topic::topicArn)
                    .orElse(null);

            if (topicArn != null) {
                LOG.infof("Initialized topic ARN: %s", topicArn);
            }
        } catch (Exception e) {
            LOG.error("Error initializing topic", e);
        }
    }

    private void processMessage(Message message) {
        try {
            LOG.infof("Processing message: %s", message.messageId());

            // Parse message
            StockDataMessage dataMessage = objectMapper.readValue(message.body(), StockDataMessage.class);
            LOG.infof("Parsed message: %s", dataMessage);

            // Fetch raw data from S3
            StockData stockData = fetchRawData(dataMessage);

            if (stockData != null) {
                // Process and analyze data
                Map<String, Object> processedData = analyzeStockData(stockData);

                // Store processed data
                storeProcessedData(processedData);

                // Check for alerts
                checkAndSendAlerts(processedData);

                // Delete message from queue
                deleteMessage(message);
            }

        } catch (Exception e) {
            LOG.error("Error processing message", e);
        }
    }

    private StockData fetchRawData(StockDataMessage message) {
        try {
            // Parse S3 location (format: s3://bucket/key)
            String s3Location = message.getS3Location();
            String[] parts = s3Location.replace("s3://", "").split("/", 2);
            String bucket = parts[0];
            String key = parts[1];

            LOG.infof("Fetching raw data from S3: %s/%s", bucket, key);

            GetObjectRequest getRequest = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();

            byte[] data = s3Client.getObject(getRequest).readAllBytes();
            return objectMapper.readValue(data, StockData.class);

        } catch (Exception e) {
            LOG.error("Error fetching raw data", e);
            return null;
        }
    }

    private Map<String, Object> analyzeStockData(StockData stockData) {
        Map<String, Object> analysis = new HashMap<>();

        // Basic data
        analysis.put("symbol", stockData.getSymbol());
        analysis.put("timestamp", stockData.getTimestamp());
        analysis.put("current_price", stockData.getCurrentPrice());
        analysis.put("company_name", stockData.getCompanyName());
        analysis.put("sector", stockData.getSector());

        // Price analysis
        double priceChange = stockData.getCurrentPrice() - stockData.getOpen();
        double priceChangePercent = (priceChange / stockData.getOpen()) * 100;

        analysis.put("price_change", priceChange);
        analysis.put("price_change_percent", priceChangePercent);
        analysis.put("day_range", stockData.getHigh() - stockData.getLow());

        // Volatility indicator
        double volatility = ((stockData.getHigh() - stockData.getLow()) / stockData.getOpen()) * 100;
        analysis.put("volatility_percent", volatility);

        // Volume analysis
        analysis.put("volume", stockData.getVolume());
        analysis.put("market_cap", stockData.getMarketCap());
        analysis.put("pe_ratio", stockData.getPeRatio());

        // Trend indicators
        if (priceChangePercent > 2) {
            analysis.put("trend", "STRONG_UPWARD");
        } else if (priceChangePercent > 0) {
            analysis.put("trend", "UPWARD");
        } else if (priceChangePercent < -2) {
            analysis.put("trend", "STRONG_DOWNWARD");
        } else if (priceChangePercent < 0) {
            analysis.put("trend", "DOWNWARD");
        } else {
            analysis.put("trend", "NEUTRAL");
        }

        LOG.infof("Analysis for %s: Price Change: %.2f%%, Trend: %s, Volatility: %.2f%%",
                stockData.getSymbol(), priceChangePercent, analysis.get("trend"), volatility);

        return analysis;
    }

    private void storeProcessedData(Map<String, Object> processedData) {
        try {
            String symbol = (String) processedData.get("symbol");
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String key = String.format("processed/%s/%s.json", symbol, timestamp);

            String jsonData = objectMapper.writeValueAsString(processedData);

            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(processedBucket)
                    .key(key)
                    .contentType("application/json")
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromString(jsonData));

            LOG.infof("Stored processed data to S3: %s", key);

        } catch (Exception e) {
            LOG.error("Error storing processed data", e);
        }
    }

    private void checkAndSendAlerts(Map<String, Object> processedData) {
        try {
            String trend = (String) processedData.get("trend");
            double priceChangePercent = (double) processedData.get("price_change_percent");
            double volatility = (double) processedData.get("volatility_percent");

            boolean shouldAlert = false;
            String alertReason = "";

            // Alert conditions
            if (Math.abs(priceChangePercent) > 5) {
                shouldAlert = true;
                alertReason = String.format("Significant price change: %.2f%%", priceChangePercent);
            } else if (volatility > 3) {
                shouldAlert = true;
                alertReason = String.format("High volatility: %.2f%%", volatility);
            }

            if (shouldAlert && topicArn != null) {
                Map<String, Object> alert = new HashMap<>();
                alert.put("symbol", processedData.get("symbol"));
                alert.put("alert_type", "PRICE_ALERT");
                alert.put("reason", alertReason);
                alert.put("current_price", processedData.get("current_price"));
                alert.put("trend", trend);
                alert.put("timestamp", processedData.get("timestamp"));

                String message = objectMapper.writeValueAsString(alert);

                PublishRequest publishRequest = PublishRequest.builder()
                        .topicArn(topicArn)
                        .message(message)
                        .subject("Stock Alert: " + processedData.get("symbol"))
                        .build();

                snsClient.publish(publishRequest);

                LOG.infof("Sent alert for %s: %s", processedData.get("symbol"), alertReason);
            }

        } catch (Exception e) {
            LOG.error("Error sending alerts", e);
        }
    }

    private void deleteMessage(Message message) {
        try {
            DeleteMessageRequest deleteRequest = DeleteMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .receiptHandle(message.receiptHandle())
                    .build();

            sqsClient.deleteMessage(deleteRequest);
            LOG.debugf("Deleted message: %s", message.messageId());

        } catch (Exception e) {
            LOG.error("Error deleting message", e);
        }
    }
}
