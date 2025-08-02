package com.orhan.finans.consumer;

import com.orhan.finans.model.RateEntity;
import com.orhan.finans.service.OpenSearchService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class OpenSearchRateConsumer {
    private static final Logger logger = LogManager.getLogger(OpenSearchRateConsumer.class);
    private final OpenSearchService openSearchService;

    public OpenSearchRateConsumer(OpenSearchService openSearchService) {
        this.openSearchService = openSearchService;
    }

    @KafkaListener(topics = "rate-topic", groupId = "opensearch-logger-grubu")
    public void consumeForOpenSearch(String message) {
        try {
            String[] parts = message.split("\\|");
            if (parts.length != 4) {
                logger.warn("Hatalı mesaj formatı (OpenSearch Consumer): " + message);
                return;
            }

            RateEntity rate = new RateEntity();
            rate.setRateName(parts[0].trim().replaceAll("[^\\w_]", ""));
            rate.setBid(new BigDecimal(parts[1]));
            rate.setAsk(new BigDecimal(parts[2]));
            rate.setRateUpdatetime(LocalDateTime.parse(parts[3], DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            rate.setDbUpdatetime(LocalDateTime.now());

            openSearchService.indexRate(rate);
            logger.info("Veri OpenSearch'e yazıldı: " + message);
        } catch (Exception e) {
            logger.error("OpenSearch'e yazarken hata oluştu: " + message, e);
        }
    }
}
