package com.orhan.finans.simulation;

public interface RateProvider {
    void connect(String platformName, String userId, String password);
    void disConnect(String platformName, String userId, String password);
    void subscribe(String platformName, String rateName);
    void unSubscribe(String platformName, String rateName);
}