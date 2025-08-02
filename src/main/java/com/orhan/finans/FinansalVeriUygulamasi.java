package com.orhan.finans;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

  @SpringBootApplication
  @EnableScheduling
public class FinansalVeriUygulamasi {
    public static void main(String[] args) {
        SpringApplication.run(FinansalVeriUygulamasi.class, args);
    }
}
