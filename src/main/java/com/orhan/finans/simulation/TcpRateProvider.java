package com.orhan.finans.simulation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orhan.finans.confing.TcpRateProviderConfig;
import com.orhan.finans.model.RateEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

public class TcpRateProvider implements RateProvider {
    private final Set<String> activeStatusSet = ConcurrentHashMap.newKeySet();
    private final int port;
    private final String platformName;
    private final RateCallback callback;
    private final Map<String, ScheduledFuture<?>> subscriptions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(5);

    private TcpRateProviderConfig config;
    private static final Logger logger = LogManager.getLogger(TcpRateProvider.class);

    public TcpRateProvider(int port, String platformName, RateCallback callback) {
        this.port = port;
        this.platformName = platformName;
        this.callback = callback;
        loadConfig();
    }

    private void loadConfig() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            InputStream is = getClass().getClassLoader().getResourceAsStream("tcp_config.json");
            if (is != null) {
                config = mapper.readValue(is, TcpRateProviderConfig.class);
                logger.info("tcp_config.json başarıyla yüklendi.");
            } else {
                throw new RuntimeException("tcp_config.json bulunamadı!");
            }
        } catch (Exception e) {
            logger.error("tcp_config.json okunamadı: {}", e.getMessage(), e);
            throw new RuntimeException("tcp_config.json okunamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public void connect(String platformName, String userId, String password) {
        logger.info("Bağlantı kuruldu: {}, {}", platformName, userId);
        callback.onConnect(platformName, true);
    }

    @Override
    public void disConnect(String platformName, String userId, String password) {
        logger.info("Bağlantı kesildi: {}, {}", platformName, userId);
        callback.onDisConnect(platformName, true);
        subscriptions.keySet().forEach(this::stopPublishing);
        subscriptions.clear();
    }

    @Override
    public void subscribe(String platformName, String rateName) {
        String fullRateName = platformName + "_" + rateName;
        startPublishing(fullRateName, new PrintWriter(System.out, true));
    }

    @Override
    public void unSubscribe(String platformName, String rateName) {
        String fullRateName = platformName + "_" + rateName;
        stopPublishing(fullRateName);
    }

    public void start() throws Exception {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            logger.info("TCP Rate Provider başlatıldı, port: {}", port);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                logger.info("Yeni bağlantı alındı: {}", clientSocket.getRemoteSocketAddress());
                handleClient(clientSocket);
            }
        }
    }

    private void handleClient(Socket socket) {
        new Thread(() -> {
            try (
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true)
            ) {
                String line;
                while ((line = in.readLine()) != null) {
                    logger.debug("Komut alındı: {}", line);

                    if (line.startsWith("subscribe|")) {
                        String[] parts = line.split("\\|");
                        if (parts.length > 1 && !parts[1].isBlank()) {
                            String cleanPair = parts[1].trim().replaceFirst("^" + platformName + "_", "").replaceAll("[^A-Za-z0-9]", "");
                            if (!cleanPair.isBlank()) {
                                String fullRateName = platformName + "_" + cleanPair;
                                startPublishing(fullRateName, out);
                                out.println("Subscribed to " + fullRateName);
                            } else {
                                out.println("ERROR|RateName geçersiz karakterler içeriyor");
                                logger.warn("RateName geçersiz karakterler içeriyor: {}", parts[1]);
                            }
                        } else {
                            out.println("ERROR|RateName boş ya da hatalı");
                            logger.warn("RateName boş ya da hatalı");
                        }
                    } else if (line.startsWith("unsubscribe|")) {
                        String[] parts = line.split("\\|");
                        if (parts.length > 1 && !parts[1].isBlank()) {
                            String cleanPair = parts[1].trim().replaceFirst("^" + platformName + "_", "").replaceAll("[^A-Za-z0-9]", "");
                            String fullRateName = platformName + "_" + cleanPair;
                            stopPublishing(fullRateName);
                            out.println("Unsubscribed from " + fullRateName);
                        } else {
                            out.println("ERROR|RateName boş ya da hatalı");
                            logger.warn("RateName boş ya da hatalı");
                        }
                    } else {
                        out.println("ERROR|Invalid request format");
                        logger.warn("Geçersiz komut formatı alındı: {}", line);
                    }
                }
            } catch (Exception e) {
                logger.error("Client işlenirken hata oluştu", e);
            }
        }).start();
    }

    private void startPublishing(String rateName, PrintWriter out) {
        if (subscriptions.containsKey(rateName)) return;

        ScheduledFuture<?> task = scheduler.scheduleAtFixedRate(() -> {
            BigDecimal bid = randomDecimal(config.minPrice, config.maxPrice);
            BigDecimal ask = bid.add(BigDecimal.valueOf(0.5));
            LocalDateTime now = LocalDateTime.now();

            RateEntity rate = new RateEntity();
            rate.setRateName(rateName);
            rate.setBid(bid);
            rate.setAsk(ask);
            rate.setRateUpdatetime(now);
            rate.setDbUpdatetime(now);

            if (!activeStatusSet.contains(rateName)) {
                callback.onRateAvailable(platformName, rateName, rate);
                callback.onRateStatus(platformName, rateName, "ACTIVE");
                activeStatusSet.add(rateName);
                logger.info("İlk defa veri gönderiliyor (TCP): {}", rateName);
            }

            callback.onRateUpdate(platformName, rateName, rate);
            logger.debug("Veri güncellendi ve Kafka'ya gönderildi (TCP): {}", rateName);
            out.println(rateName + "|22:number:" + bid + "|25:number:" + ask + "|5:timestamp:" + now);
        }, 0, config.intervalSeconds, TimeUnit.SECONDS);

        subscriptions.put(rateName, task);
    }

    private void stopPublishing(String rateName) {
        ScheduledFuture<?> task = subscriptions.remove(rateName);
        if (task != null) {
            task.cancel(true);
        }
    }

    private BigDecimal randomDecimal(double min, double max) {
        double random = min + new Random().nextDouble() * (max - min);
        return BigDecimal.valueOf(random).setScale(6, RoundingMode.HALF_UP);
    }
}
