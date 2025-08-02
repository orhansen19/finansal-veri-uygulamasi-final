//package com.orhan.finans.simulation;
//
//import com.orhan.finans.model.RateEntity;
//
//public class TcpMain {
//    public static void main(String[] args) throws Exception {
//
//        RateCallback dummyCallback = new RateCallback() {
//            @Override
//            public void onRateUpdate(String platformName, String rateName, RateEntity rate) {
//                logger.info(" Gelen veri: " + platformName + "_" + rateName +
//                        " | Bid: " + rate.getBid() + " | Ask: " + rate.getAsk());
//            }
//        };
//
//        TcpRateProvider provider = new TcpRateProvider(8081, "PF1", dummyCallback);
//        provider.start();
//    }
//}
