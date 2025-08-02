package com.orhan.finans.confing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orhan.finans.coordinator.RateCoordinator;
import com.orhan.finans.simulation.RateCallback;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

@Configuration
public class AppConfig {
	private static final Logger logger = LogManager.getLogger(AppConfig.class);
    private final RateCoordinator rateCoordinator;

    public AppConfig(RateCoordinator rateCoordinator) {
        this.rateCoordinator = rateCoordinator;
    }

    @PostConstruct
    public void startDynamicProviders() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            InputStream is = getClass().getClassLoader().getResourceAsStream("providers_config.json");

            if (is == null) {
                throw new RuntimeException("providers_config.json bulunamadı!");
            }

            ProviderConfig[] configs = mapper.readValue(is, ProviderConfig[].class);

            for (ProviderConfig cfg : configs) {
                if (!cfg.isEnabled()) continue;

                Class<?> clazz = Class.forName(cfg.getClassName());

                if (cfg.getType().equalsIgnoreCase("tcp")) {
                    // TCP constructor: TcpRateProvider(int port, String platformName, RateCallback callback)
                    Constructor<?> ctor = clazz.getConstructor(int.class, String.class, RateCallback.class);
                    Object instance = ctor.newInstance(cfg.getPort(), cfg.getPlatformName(), rateCoordinator);

                    Method startMethod = clazz.getMethod("start");
                    new Thread(() -> {
                        try {
                            logger.info("  Provide ryüklendi " + cfg.getPlatformName());
                            startMethod.invoke(instance);
                        } catch (Exception e) {
                        	 logger.error("TCP başlatma hatası: " + cfg.getPlatformName(), e);
                            e.printStackTrace();
                        }
                    }).start();

                } else if (cfg.getType().equalsIgnoreCase("rest")) {
                    // REST provider'lar Spring tarafından otomatik yönetiliyor
                    logger.info(" REST Provider yüklendi: " + cfg.getClassName());
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}





























//
//package com.orhan.finans.confing;
//
//import com.orhan.finans.coordinator.RateCoordinator;
//import com.orhan.finans.simulation.TcpRateProvider;
//import jakarta.annotation.PostConstruct;
//import org.springframework.context.annotation.Configuration;
//
//@Configuration
//public class AppConfig {
//
//   private final RateCoordinator rateCoordinator;
//
//   public AppConfig(RateCoordinator rateCoordinator) {
//        this.rateCoordinator = rateCoordinator;
//   }
//
//    @PostConstruct
//    public void startTcpProvider() {
//        new Thread(() -> {
//           try {
//              TcpRateProvider provider = new TcpRateProvider(8081, "PF1", rateCoordinator);
//              provider.start();
//          } catch (Exception e) {
//               e.printStackTrace();
//          }      }).start();
//    }
//}