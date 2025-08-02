package com.orhan.finans.service;

import com.orhan.finans.model.RateEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.opensearch.action.index.IndexRequest;
import org.opensearch.client.RequestOptions;
import org.opensearch.client.RestHighLevelClient;
import org.opensearch.client.indices.CreateIndexRequest;
import org.opensearch.client.indices.CreateIndexResponse;
import org.opensearch.client.indices.GetIndexRequest;
import org.opensearch.common.xcontent.XContentType;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Service
public class OpenSearchService {

    private static final Logger log = LoggerFactory.getLogger(OpenSearchService.class);
    private static final String INDEX_NAME = "rates_logs"; // ✅ AWS için önerilen sade isim

    private final RestHighLevelClient client;
    private final ObjectMapper objectMapper;

    public OpenSearchService(RestHighLevelClient client, ObjectMapper objectMapper) {
        this.client = client;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void createIndexIfNotExists() {
        try {
            GetIndexRequest request = new GetIndexRequest(INDEX_NAME);
            boolean exists = client.indices().exists(request, RequestOptions.DEFAULT);
            if (!exists) {
                CreateIndexRequest createRequest = new CreateIndexRequest(INDEX_NAME);
                createRequest.mapping(getMapping());
                CreateIndexResponse response = client.indices().create(createRequest, RequestOptions.DEFAULT);
                log.info("OpenSearch index created: {}", response.isAcknowledged());
            } else {
                log.info("OpenSearch index already exists: {}", INDEX_NAME);
            }
        } catch (IOException e) {
            log.error("Error creating OpenSearch index", e);
        }
    }

    public void indexRate(RateEntity rate) {
        try {
            Map<String, Object> jsonMap = new HashMap<>();
            jsonMap.put("rateName", rate.getRateName());
            jsonMap.put("bid", rate.getBid());
            jsonMap.put("ask", rate.getAsk());
            jsonMap.put("rateUpdatetime", rate.getRateUpdatetime());
            jsonMap.put("dbUpdatetime", rate.getDbUpdatetime());

            IndexRequest request = new IndexRequest(INDEX_NAME)
                    .source(jsonMap, XContentType.JSON);

            client.index(request, RequestOptions.DEFAULT);
            log.debug("Rate indexed to OpenSearch: {}", jsonMap);
        } catch (IOException e) {
            log.error("Error indexing rate to OpenSearch", e);
        }
    }

    private Map<String, Object> getMapping() {
        Map<String, Object> properties = new HashMap<>();

        Map<String, Object> field = new HashMap<>();
        field.put("type", "keyword"); // ✅ Filtreleme için 'keyword' daha iyi
        properties.put("rateName", field);

        field = new HashMap<>();
        field.put("type", "double");
        properties.put("bid", field);

        field = new HashMap<>();
        field.put("type", "double");
        properties.put("ask", field);

        field = new HashMap<>();
        field.put("type", "date");
        field.put("format", "strict_date_optional_time||yyyy-MM-dd'T'HH:mm:ss.SSSSSSS");
        properties.put("rateUpdatetime", field);

        field = new HashMap<>();
        field.put("type", "date");
        field.put("format", "strict_date_optional_time||yyyy-MM-dd'T'HH:mm:ss.SSSSSSS");
        properties.put("dbUpdatetime", field);

        Map<String, Object> mapping = new HashMap<>();
        mapping.put("properties", properties);

        return mapping;
    }
}
