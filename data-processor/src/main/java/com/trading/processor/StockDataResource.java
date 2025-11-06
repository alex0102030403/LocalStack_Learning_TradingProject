package com.trading.processor;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.HashMap;
import java.util.Map;

@Path("/api/stocks")
public class StockDataResource {

    private static final Logger LOG = Logger.getLogger(StockDataResource.class);

    @Inject
    StockDataProcessor processor;

    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "Stock Data Processor");
        response.put("version", "1.0.0");
        return response;
    }

    @GET
    @Path("/info")
    @Produces(MediaType.APPLICATION_JSON)
    public Map<String, Object> info() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "Stock Data Processor");
        response.put("description", "Processes stock data from SQS queue and stores analysis in S3");
        response.put("features", new String[]{
                "SQS message consumption",
                "S3 data storage and retrieval",
                "Stock data analysis",
                "SNS alerts for significant price movements"
        });
        return response;
    }
}
