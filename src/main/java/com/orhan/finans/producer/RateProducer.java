package com.orhan.finans.producer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class RateProducer {
	private static final Logger logger = LogManager.getLogger(RateProducer.class);
    private final KafkaTemplate<String, String> kafkaTemplate;

    public RateProducer(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void sendRate(String rateMessage) {
        kafkaTemplate.send("rate-topic", rateMessage);
        logger.info("Kafka'ya gönderildi: " + rateMessage);
    }
}
