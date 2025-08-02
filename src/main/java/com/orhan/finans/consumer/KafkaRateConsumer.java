package com.orhan.finans.consumer;

import com.orhan.finans.model.RateEntity;
import com.orhan.finans.repository.RateRepository;
import com.orhan.finans.service.RateCalculationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class KafkaRateConsumer {
	private static final Logger logger = LogManager.getLogger(KafkaRateConsumer.class);
    private final RateCalculationService rateCalculationService;
    private final RateRepository rateRepository;

    public KafkaRateConsumer(RateCalculationService rateCalculationService, RateRepository rateRepository) {
        this.rateCalculationService = rateCalculationService;
        this.rateRepository = rateRepository;
    }

    @KafkaListener(topics = "rate-topic", groupId = "finansal-veri-grubu")
    public void consumeRateMessage(String message) {
        try {
            String[] parts = message.split("\\|");
            if (parts.length != 4) {
                System.err.println("Hatalı mesaj formatı: " + message);
                return;
            }

            RateEntity rate = new RateEntity();
            rate.setRateName(parts[0].trim().replaceAll("[^\\w_]", ""));
            rate.setBid(new BigDecimal(parts[1]));
            rate.setAsk(new BigDecimal(parts[2]));
            rate.setRateUpdatetime(LocalDateTime.parse(parts[3], DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            rate.setDbUpdatetime(LocalDateTime.now());

            // Cache’e ekle
            rateCalculationService.updateRate(rate);

            // DB'ye yaz
            rateRepository.save(rate);

            logger.info("Kafka mesajı işlendi ve veritabanına yazıldı: " + message);

        } catch (Exception e) {
            System.err.println("Mesaj işlenirken hata oluştu: " + message);
            e.printStackTrace();
        }
    }
}
