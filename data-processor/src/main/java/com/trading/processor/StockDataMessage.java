package com.trading.processor;

import com.fasterxml.jackson.annotation.JsonProperty;

public class StockDataMessage {

    @JsonProperty("symbol")
    private String symbol;

    @JsonProperty("timestamp")
    private String timestamp;

    @JsonProperty("current_price")
    private double currentPrice;

    @JsonProperty("s3_location")
    private String s3Location;

    @JsonProperty("message_type")
    private String messageType;

    // Constructors
    public StockDataMessage() {}

    // Getters and Setters
    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public double getCurrentPrice() {
        return currentPrice;
    }

    public void setCurrentPrice(double currentPrice) {
        this.currentPrice = currentPrice;
    }

    public String getS3Location() {
        return s3Location;
    }

    public void setS3Location(String s3Location) {
        this.s3Location = s3Location;
    }

    public String getMessageType() {
        return messageType;
    }

    public void setMessageType(String messageType) {
        this.messageType = messageType;
    }

    @Override
    public String toString() {
        return "StockDataMessage{" +
                "symbol='" + symbol + '\'' +
                ", timestamp='" + timestamp + '\'' +
                ", currentPrice=" + currentPrice +
                ", s3Location='" + s3Location + '\'' +
                ", messageType='" + messageType + '\'' +
                '}';
    }
}
