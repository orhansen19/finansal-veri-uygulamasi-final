package com.orhan.finans.simulation.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orhan.finans.confing.RestRateProviderConfig;
import com.orhan.finans.coordinator.RateCoordinator;
import com.orhan.finans.model.RateEntity;
import com.orhan.finans.simulation.RateCallback;
import com.orhan.finans.simulation.RateProvider;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

@Component
public class RestRateProvider implements RateProvider {

    private static final Logger logger = LogManager.getLogger(RestRateProvider.class);

    private final RateCallback callback;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private RestRateProviderConfig config;
    private final Set<String> activeStatusSet = ConcurrentHashMap.newKeySet();
    private final Map<String, BigDecimal> lastBidMap = new ConcurrentHashMap<>();

    public RestRateProvider(RateCoordinator coordinator) {
        this.callback = coordinator;
    }

    @PostConstruct
    public void start() {
        loadConfig();

        logger.info("rest_config.json yüklendi: interval={}s, min={}, max={}",
                config.intervalSeconds, config.minPrice, config.maxPrice);

        scheduler.scheduleAtFixedRate(this::fetchAndSendRates, 0, config.intervalSeconds, TimeUnit.SECONDS);
    }

    private void fetchAndSendRates() {
        for (String symbol : config.symbols) {
            String rateName = "PF2_" + symbol;

            BigDecimal bid = realisticDecimal(rateName, config.minPrice, config.maxPrice);
            BigDecimal ask = bid.add(BigDecimal.valueOf(0.5));
            LocalDateTime now = LocalDateTime.now();

            RateEntity rate = new RateEntity();
            rate.setRateName(rateName);
            rate.setBid(bid);
            rate.setAsk(ask);
            rate.setRateUpdatetime(now);
            rate.setDbUpdatetime(now);

            if (activeStatusSet.add(rateName)) {
                callback.onRateAvailable("PF2", rateName, rate);
                callback.onRateStatus("PF2", rateName, "ACTIVE");
                logger.info("İlk defa veri üretildi: {}", rateName);
            }

            callback.onRateUpdate("PF2", rateName, rate);
            logger.debug("Veri güncellendi ve Kafka'ya gönderildi: {}", rateName);
        }
    }

    private BigDecimal realisticDecimal(String rateName, double min, double max) {
        Random rand = new Random();
        BigDecimal last = lastBidMap.getOrDefault(rateName, BigDecimal.valueOf((min + max) / 2));
        BigDecimal delta = BigDecimal.valueOf((rand.nextDouble() - 0.5) * 0.1); // ±0.05
        BigDecimal newBid = last.add(delta).max(BigDecimal.valueOf(min)).min(BigDecimal.valueOf(max));
        lastBidMap.put(rateName, newBid);
        return newBid.setScale(6, RoundingMode.HALF_UP);
    }

    private void loadConfig() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            InputStream is = getClass().getClassLoader().getResourceAsStream("rest_config.json");
            if (is != null) {
                this.config = mapper.readValue(is, RestRateProviderConfig.class);
            } else {
                logger.error("rest_config.json bulunamadı!");
                throw new RuntimeException("rest_config.json bulunamadı!");
            }
        } catch (Exception e) {
            logger.error("rest_config.json okunamadı: {}", e.getMessage(), e);
            throw new RuntimeException("rest_config.json okunamadı: " + e.getMessage(), e);
        }
    }

    // ------------------------------- RateProvider Interface -------------------------------

    @Override
    public void connect(String platformName, String userId, String password) {
        logger.info("REST Provider connect() çağrıldı → Platform: {}, User: {}", platformName, userId);
        callback.onConnect(platformName, true);
    }

    @Override
    public void disConnect(String platformName, String userId, String password) {
        logger.info("REST Provider disConnect() çağrıldı → Platform: {}, User: {}", platformName, userId);
        callback.onDisConnect(platformName, true);
    }

    @Override
    public void subscribe(String platformName, String rateName) {
        logger.info("REST Provider subscribe() → {}_{}", platformName, rateName);
    }

    @Override
    public void unSubscribe(String platformName, String rateName) {
        logger.info("REST Provider unSubscribe() → {}_{}", platformName, rateName);
    }
}





































































//package com.orhan.finans.simulation.rest;
//
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.orhan.finans.confing.RestRateProviderConfig;
//import com.orhan.finans.coordinator.RateCoordinator;
//import com.orhan.finans.model.RateEntity;
//import com.orhan.finans.simulation.RateCallback;
//import com.orhan.finans.simulation.RateProvider;
//import jakarta.annotation.PostConstruct;
//import org.springframework.stereotype.Component;
//import org.springframework.web.bind.annotation.*;
//import org.springframework.web.client.RestTemplate;
//
//import java.io.InputStream;
//import java.math.BigDecimal;
//import java.time.LocalDateTime;
//import java.util.Random;
//import java.util.concurrent.Executors;
//import java.util.concurrent.ScheduledExecutorService;
//import java.util.concurrent.TimeUnit;
//
//@RestController
//@RequestMapping("/rest-provider/api/rates")
//@Component
//public class RestRateProvider implements RateProvider {
//
//    private final RateCallback callback;
//    private final RestTemplate restTemplate = new RestTemplate();
//    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
//    private RestRateProviderConfig config;
//
//    public RestRateProvider(RateCoordinator coordinator) {
//        this.callback = coordinator;
//    }
//
//    @PostConstruct
//    public void start() {
//        loadConfig();
//
//        logger.info(" rest_config.json yüklendi: interval=" +
//                config.intervalSeconds + ", min=" + config.minPrice + ", max=" + config.maxPrice);
//
//        scheduler.scheduleAtFixedRate(this::fetchAndSendRates, 0, config.intervalSeconds, TimeUnit.SECONDS);
//    }
//
//    private void fetchAndSendRates() {
//        for (String symbol : config.symbols) {
//            fetchAndSend("PF2_" + symbol);
//        }
//    }
//
//    private void fetchAndSend(String rateName) {
//        try {
//            String url = "http://localhost:8080/rest-provider/api/rates/" + rateName;
//            RateEntity rate = restTemplate.getForObject(url, RateEntity.class);
//            if (rate != null) {
//                callback.onRateUpdate("PF2", rateName, rate);
//                logger.info("REST verisi alındı ve Kafka'ya gönderildi: " + rateName);
//            }
//        } catch (Exception e) {
//            System.err.println("REST verisi alınamadı: " + rateName + " → " + e.getMessage());
//        }
//    }
//
//    @GetMapping("/{rateName}")
//    public RateEntity getRate(@PathVariable String rateName) {
//        BigDecimal bid = randomDecimal(config.minPrice, config.maxPrice);
//        BigDecimal ask = bid.add(BigDecimal.valueOf(0.5));
//
//        RateEntity rate = new RateEntity();
//        rate.setRateName(rateName);
//        rate.setBid(bid);
//        rate.setAsk(ask);
//        rate.setRateUpdatetime(LocalDateTime.now());
//        rate.setDbUpdatetime(LocalDateTime.now());
//
//        return rate;
//    }
//
//    private void loadConfig() {
//        try {
//            ObjectMapper mapper = new ObjectMapper();
//            InputStream is = getClass().getClassLoader().getResourceAsStream("rest_config.json");
//            if (is != null) {
//                this.config = mapper.readValue(is, RestRateProviderConfig.class);
//            } else {
//                throw new RuntimeException("rest_config.json bulunamadı!");
//            }
//        } catch (Exception e) {
//            throw new RuntimeException("rest_config.json okunamadı: " + e.getMessage(), e);
//        }
//    }
//
//    private BigDecimal randomDecimal(double min, double max) {
//        double random = min + new Random().nextDouble() * (max - min);
//        return BigDecimal.valueOf(random).setScale(6, BigDecimal.ROUND_HALF_UP);
//    }
//
//    // -------------------------------
//    // RateProvider interface metodları
//    // -------------------------------
//
//    @Override
//    public void connect(String platformName, String userId, String password) {
//        logger.info("REST Provider connect() çağrıldı: " + platformName + ", user=" + userId);
//    }
//
//    @Override
//    public void disConnect(String platformName, String userId, String password) {
//        logger.info("REST Provider disConnect() çağrıldı: " + platformName + ", user=" + userId);
//    }
//
//    @Override
//    public void subscribe(String platformName, String rateName) {
//        logger.info("REST Provider subscribe(): " + platformName + "_" + rateName);
//    }
//
//    @Override
//    public void unSubscribe(String platformName, String rateName) {
//        logger.info("REST Provider unSubscribe(): " + platformName + "_" + rateName);
//    }
//}
