package com.orhan.finans.util;

import com.orhan.finans.model.RateEntity;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.SimpleBindings;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class CalculationUtil {

    private static final ScriptEngine engine;

    static {
        // JavaScript motoru oluşturuluyor
        ScriptEngineManager manager = new ScriptEngineManager();
        engine = manager.getEngineByName("JavaScript");
        if (engine == null) {
            throw new IllegalStateException("JavaScript engine bulunamadı. Lütfen JVM'in script motoru desteğini kontrol edin.");
        }
    }

    // Temel evaluate metodu (formülü çalıştırır)
    public static BigDecimal evaluate(String formula, Map<String, BigDecimal> variables) {
        try {
            SimpleBindings bindings = new SimpleBindings();
            for (Map.Entry<String, BigDecimal> entry : variables.entrySet()) {
                bindings.put(entry.getKey(), entry.getValue());
            }
            Object result = engine.eval(formula, bindings);
            return new BigDecimal(result.toString());
        } catch (Exception e) {
            throw new RuntimeException("Formül çözümlenemedi: " + formula, e);
        }
    }

    // Formül dosyasından gelen ifadeyle hesaplama yapan yardımcı metod
    public static Optional<RateEntity> calculateWithFormula(String targetName, Map<String, RateEntity> rateCache, Map<String, String> formulas) {
        try {
            Map<String, BigDecimal> variables = new HashMap<>();

            // Cache'teki tüm verileri değişkene çevir
            for (Map.Entry<String, RateEntity> entry : rateCache.entrySet()) {
                String prefix = entry.getKey(); // Örnek: PF1_USDTRY
                RateEntity rate = entry.getValue();
                if (rate.getBid() != null) variables.put(prefix + "_bid", rate.getBid());
                if (rate.getAsk() != null) variables.put(prefix + "_ask", rate.getAsk());
            }

            // USDMID özel hesaplaması
            if (variables.containsKey("PF1_USDTRY_bid") && variables.containsKey("PF2_USDTRY_bid")
                    && variables.containsKey("PF1_USDTRY_ask") && variables.containsKey("PF2_USDTRY_ask")) {

                BigDecimal usdBidAvg = variables.get("PF1_USDTRY_bid").add(variables.get("PF2_USDTRY_bid"))
                        .divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
                BigDecimal usdAskAvg = variables.get("PF1_USDTRY_ask").add(variables.get("PF2_USDTRY_ask"))
                        .divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);
                BigDecimal usdMid = usdBidAvg.add(usdAskAvg).divide(BigDecimal.valueOf(2), 6, RoundingMode.HALF_UP);

                variables.put("USDMID", usdMid);
            }

            // Formül getir
            String bidFormula = formulas.get(targetName + "_bid");
            String askFormula = formulas.get(targetName + "_ask");

            if (bidFormula == null || askFormula == null) {
                System.err.println("Formül bulunamadı: " + targetName);
                return Optional.empty();
            }

            BigDecimal bid = evaluate(bidFormula, variables);
            BigDecimal ask = evaluate(askFormula, variables);

            RateEntity result = new RateEntity();
            result.setRateName(targetName);
            result.setBid(bid);
            result.setAsk(ask);
            result.setRateUpdatetime(LocalDateTime.now());
            result.setDbUpdatetime(LocalDateTime.now());

            return Optional.of(result);

        } catch (Exception e) {
            System.err.println("calculateWithFormula hata: " + e.getMessage());
            return Optional.empty();
        }
    }
}
