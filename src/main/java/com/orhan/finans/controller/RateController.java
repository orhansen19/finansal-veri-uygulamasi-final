package com.orhan.finans.controller;

import com.orhan.finans.model.RateEntity;
import com.orhan.finans.service.RateCalculationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/rates")
public class RateController {

    private final RateCalculationService rateCalculationService;
    private final RedisTemplate<String, Object> redisTemplate;

    @Autowired
    public RateController(RateCalculationService rateCalculationService,
                          RedisTemplate<String, Object> redisTemplate) {
        this.rateCalculationService = rateCalculationService;
        this.redisTemplate = redisTemplate;
    }

    @GetMapping
    public Collection<RateEntity> getAllRates() {
        return rateCalculationService.getAllRates().values();
    }

    @GetMapping("/{targetRateName}")
    public Optional<RateEntity> getRateByName(@PathVariable String targetRateName) {
        Map<String, RateEntity> allRates = rateCalculationService.getAllRates();
        if (allRates.containsKey(targetRateName)) {
            return Optional.of(allRates.get(targetRateName));
        }
        return rateCalculationService.calculateRate(targetRateName);
    }

    @GetMapping("/cache/{rateName}")
    public ResponseEntity<?> getRateFromRedis(@PathVariable String rateName) {
        Optional<RateEntity> cached = rateCalculationService.getFromRedis(rateName);
        if (cached.isPresent()) {
            return ResponseEntity.ok(cached.get());
        } else {
            return ResponseEntity.status(404).body("Redis cache'te veri bulunamadı: " + rateName);
        }
    }
}
