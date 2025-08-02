package com.orhan.finans.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orhan.finans.model.RateEntity;
import com.orhan.finans.util.CalculationUtil;
import jakarta.annotation.PostConstruct;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class RateCalculationService {

    private static final Logger logger = LogManager.getLogger(RateCalculationService.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final Map<String, RateEntity> rateCache = new HashMap<>();
    private final Map<String, String> formulas = new HashMap<>();

    @Value("${rate.cache.ttl.seconds:20}")
    private int cacheTtlSeconds;

    @Autowired
    public RateCalculationService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void updateRate(RateEntity rate) {
        rateCache.put(rate.getRateName(), rate);
        try {
            redisTemplate.opsForValue().set(
                    rate.getRateName(),
                    rate,
                    Duration.ofSeconds(cacheTtlSeconds)
            );
            logger.info("Redis cache yazıldı (TTL {}s): {}", cacheTtlSeconds, rate.getRateName());
        } catch (Exception e) {
            logger.error("Redis cache yazılamadı: {}", rate.getRateName(), e);
        }
    }

    public Optional<RateEntity> getFromRedis(String key) {
        try {
            RateEntity rate = (RateEntity) redisTemplate.opsForValue().get(key);
            if (rate != null) {
                logger.info("Redis'ten alındı: {}", key);
                return Optional.of(rate);
            } else {
                logger.warn("Redis'te yok (süresi dolmuş olabilir): {}", key);
                // Bellekten al ve Redis'e tekrar yaz
                RateEntity fallback = rateCache.get(key);
                if (fallback != null) {
                    redisTemplate.opsForValue().set(key, fallback, Duration.ofSeconds(cacheTtlSeconds));
                    logger.info("Bellekten alındı ve Redis'e tekrar yazıldı: {}", key);
                    return Optional.of(fallback);
                } else {
                    logger.warn("Bellekte de yok: {}", key);
                }
            }
        } catch (Exception e) {
            logger.error("Redis okuma hatası: {}", key, e);
        }
        return Optional.empty();
    }

    @PostConstruct
    public void loadFormulas() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            InputStream input = getClass().getClassLoader().getResourceAsStream("formulas.json");
            if (input != null) {
                Map<String, String> loaded = mapper.readValue(input, new TypeReference<>() {});
                formulas.putAll(loaded);
                logger.info("Formüller yüklendi: {}", formulas.keySet());
            } else {
                throw new RuntimeException("formulas.json bulunamadı (null)");
            }
        } catch (Exception e) {
            throw new RuntimeException("formulas.json okunamadı", e);
        }
    }

    public Optional<RateEntity> calculateRate(String targetName) {
        try {
            Map<String, BigDecimal> variables = new HashMap<>();

            for (Map.Entry<String, RateEntity> entry : rateCache.entrySet()) {
                String prefix = entry.getKey();
                RateEntity rate = entry.getValue();

                if (rate.getBid() != null && rate.getAsk() != null) {
                    variables.put(prefix + "_bid", rate.getBid());
                    variables.put(prefix + "_ask", rate.getAsk());
                } else {
                    logger.warn("Eksik bid/ask verisi: {}", prefix);
                }
            }

            // USDMID hesapla
            if (variables.containsKey("PF1_USDTRY_bid") && variables.containsKey("PF2_USDTRY_bid")
                    && variables.containsKey("PF1_USDTRY_ask") && variables.containsKey("PF2_USDTRY_ask")) {

                BigDecimal usdBidAvg = variables.get("PF1_USDTRY_bid").add(variables.get("PF2_USDTRY_bid"))
                        .divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
                BigDecimal usdAskAvg = variables.get("PF1_USDTRY_ask").add(variables.get("PF2_USDTRY_ask"))
                        .divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
                BigDecimal usdMid = usdBidAvg.add(usdAskAvg).divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
                variables.put("USDMID", usdMid);
                logger.info("USDMID hesaplandı: {}", usdMid);
            } else {
                logger.warn("USDMID hesaplanamıyor, USDTRY verileri eksik");
            }

            String bidFormula = formulas.get(targetName + "_bid");
            String askFormula = formulas.get(targetName + "_ask");

            if (bidFormula == null || askFormula == null) {
                logger.warn("Formül bulunamadı: {}", targetName);
                return Optional.empty();
            }

            BigDecimal bid = CalculationUtil.evaluate(bidFormula, variables);
            BigDecimal ask = CalculationUtil.evaluate(askFormula, variables);

            RateEntity result = new RateEntity();
            result.setRateName(targetName);
            result.setBid(bid);
            result.setAsk(ask);
            result.setRateUpdatetime(LocalDateTime.now());
            result.setDbUpdatetime(LocalDateTime.now());

            return Optional.of(result);

        } catch (Exception e) {
            logger.error("Dinamik hesaplama hatası: {}", targetName, e);
            return Optional.empty();
        }
    }

    public Map<String, RateEntity> getAllRates() {
        return rateCache;
    }
}





































//package com.orhan.finans.service;
//import java.time.Duration;
//import com.fasterxml.jackson.core.type.TypeReference;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.orhan.finans.model.RateEntity;
//import com.orhan.finans.util.CalculationUtil;
//import jakarta.annotation.PostConstruct;
//import org.springframework.stereotype.Service;
//import org.springframework.data.redis.core.RedisTemplate;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.apache.logging.log4j.LogManager;
//import org.apache.logging.log4j.Logger;
//
//import java.io.InputStream;
//import java.math.BigDecimal;
//import java.math.RoundingMode;
//import java.time.LocalDateTime;
//import java.util.*;
//
//@Service
//public class RateCalculationService {
//	private static final Logger logger = LogManager.getLogger(RateCalculationService.class);
//    private final RedisTemplate<String, Object> redisTemplate;
//
//    @Autowired
//    public RateCalculationService(RedisTemplate<String, Object> redisTemplate) {
//        this.redisTemplate = redisTemplate;
//    }
//
//    @Value("${rate.cache.ttl.seconds:20}")
//    private int cacheTtlSeconds;
//    
//    private final Map<String, RateEntity> rateCache = new HashMap<>();
//    private final Map<String, String> formulas = new HashMap<>();
//    
//    
//
//    public void updateRate(RateEntity rate) {
//        rateCache.put(rate.getRateName(), rate);
//
//        try {
//        	redisTemplate.opsForValue().set(rate.getRateName(), rate, Duration.ofSeconds(cacheTtlSeconds));
//            logger.info(" Redis cache yazıldı (TTL 20s): " + rate.getRateName());
//        } catch (Exception e) {
//            System.err.println(" Redis cache yazılamadı: " + rate.getRateName());
//            e.printStackTrace();
//        }
//    }
//
//    
//    
//    
//    public Optional<RateEntity> getFromRedis(String key) {
//        try {
//            RateEntity rate = (RateEntity) redisTemplate.opsForValue().get(key);
//            if (rate != null) {
//                logger.info(" Redis'ten alındı: " + key);
//            } else {
//                logger.info(" Redis'te yok (süresi dolmuş olabilir): " + key);
//            }
//            return Optional.ofNullable(rate);
//        } catch (Exception e) {
//            System.err.println(" Redis okuma hatası: " + e.getMessage());
//            return Optional.empty();
//        }
//    }
//    @PostConstruct
//    public void loadFormulas() {
//        try {
//            ObjectMapper mapper = new ObjectMapper();
//            InputStream input = getClass().getClassLoader().getResourceAsStream("formulas.json");
//            if (input != null) {
//                Map<String, String> loaded = mapper.readValue(input, new TypeReference<>() {});
//                formulas.putAll(loaded);
//                logger.info(" Formüller yüklendi: " + formulas.keySet());
//            } else {
//                throw new RuntimeException("formulas.json bulunamadı (null)");
//            }
//        } catch (Exception e) {
//            throw new RuntimeException("formulas.json okunamadı", e);
//        }
//    }
//
//    public Optional<RateEntity> calculateRate(String targetName) {
//        try {
//            Map<String, BigDecimal> variables = new HashMap<>();
//
//            for (Map.Entry<String, RateEntity> entry : rateCache.entrySet()) {
//                String prefix = entry.getKey();
//                RateEntity rate = entry.getValue();
//
//                if (rate.getBid() != null && rate.getAsk() != null) {
//                    variables.put(prefix + "_bid", rate.getBid());
//                    variables.put(prefix + "_ask", rate.getAsk());
//                } else {
//                    System.err.println("Eksik bid/ask verisi: " + prefix);
//                }
//            }
//
//            // USDMID hesapla
//            if (variables.containsKey("PF1_USDTRY_bid") && variables.containsKey("PF2_USDTRY_bid")
//                    && variables.containsKey("PF1_USDTRY_ask") && variables.containsKey("PF2_USDTRY_ask")) {
//
//                BigDecimal usdBidAvg = variables.get("PF1_USDTRY_bid").add(variables.get("PF2_USDTRY_bid"))
//                        .divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
//                BigDecimal usdAskAvg = variables.get("PF1_USDTRY_ask").add(variables.get("PF2_USDTRY_ask"))
//                        .divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
//                BigDecimal usdMid = usdBidAvg.add(usdAskAvg).divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
//                variables.put("USDMID", usdMid);
//                logger.info("USDMID hesaplandı: " + usdMid);
//            } else {
//                System.err.println("USDMID hesaplanamıyor, USDTRY verileri eksik");
//            }
//
//            String bidFormula = formulas.get(targetName + "_bid");
//            String askFormula = formulas.get(targetName + "_ask");
//
//            if (bidFormula == null || askFormula == null) {
//                System.err.println("Formül bulunamadı: " + targetName);
//                return Optional.empty();
//            }
//
//            BigDecimal bid = CalculationUtil.evaluate(bidFormula, variables);
//            BigDecimal ask = CalculationUtil.evaluate(askFormula, variables);
//
//            RateEntity result = new RateEntity();
//            result.setRateName(targetName);
//            result.setBid(bid);
//            result.setAsk(ask);
//            result.setRateUpdatetime(LocalDateTime.now());
//            result.setDbUpdatetime(LocalDateTime.now());
//
//            return Optional.of(result);
//
//        } catch (Exception e) {
//            System.err.println("Dinamik hesaplama hatası: " + targetName + " → " + e.getMessage());
//            e.printStackTrace();
//            return Optional.empty();
//        }
//    }
//
//    public Map<String, RateEntity> getAllRates() {
//        return rateCache;
//    }
//}
