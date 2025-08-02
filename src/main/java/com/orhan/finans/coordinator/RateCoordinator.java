package com.orhan.finans.coordinator;

import com.orhan.finans.model.RateEntity;
import com.orhan.finans.producer.RateProducer;
import com.orhan.finans.simulation.RateCallback;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

@Component
public class RateCoordinator implements RateCallback {

    private static final Logger logger = LogManager.getLogger(RateCoordinator.class);
    private final RateProducer rateProducer;

    public RateCoordinator(RateProducer rateProducer) {
        this.rateProducer = rateProducer;
    }

    @Override
    public void onConnect(String platformName, Boolean status) {
        logger.info(" Bağlantı kuruldu: {} → {}", platformName, status);
    }

    @Override
    public void onDisConnect(String platformName, Boolean status) {
        logger.warn(" Bağlantı kesildi: {} → {}", platformName, status);
    }

    @Override
    public void onRateAvailable(String platformName, String rateName, RateEntity rate) {
        logger.info(" İlk defa veri geldi: {} → {}", rateName, platformName);
    }

    @Override
    public void onRateStatus(String platformName, String rateName, String status) {
        logger.info("Veri durumu değişti: {} → {} → {}", platformName, rateName, status);
    }

    @Override
    public void onRateUpdate(String platformName, String rateName, RateEntity rate) {
        String message = String.format("%s|%s|%s|%s",
                rateName,
                rate.getBid(),
                rate.getAsk(),
                rate.getRateUpdatetime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        );
        logger.debug(" Rate güncellendi: {} = {}", rateName, message);
        rateProducer.sendRate(message);
    }
}
