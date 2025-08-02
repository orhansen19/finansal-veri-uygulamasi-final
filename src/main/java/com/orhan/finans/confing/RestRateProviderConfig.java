package com.orhan.finans.confing;

import java.util.List;

public class RestRateProviderConfig {
    public int intervalSeconds;
    public double minPrice;
    public double maxPrice;
    public List<String> symbols;
}