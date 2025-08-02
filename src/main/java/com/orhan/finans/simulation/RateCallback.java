package com.orhan.finans.simulation;

import com.orhan.finans.model.RateEntity;

public interface RateCallback {
    void onConnect(String platformName, Boolean status);
    void onDisConnect(String platformName, Boolean status);
    void onRateAvailable(String platformName, String rateName, RateEntity rate);
    void onRateUpdate(String platformName, String rateName, RateEntity rate);
    void onRateStatus(String platformName, String rateName, String status);
}