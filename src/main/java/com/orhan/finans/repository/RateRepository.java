package com.orhan.finans.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.orhan.finans.model.RateEntity;

public interface RateRepository extends JpaRepository<RateEntity, Long> {
   
}