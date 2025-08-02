package com.orhan.finans.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "TblRates") // Dökümana tablo adı
public class RateEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 10, nullable = false)
    private String rateName;

    @Column(precision = 10, scale = 5, nullable = false)
    private BigDecimal bid;

    @Column(precision = 10, scale = 5, nullable = false)
    private BigDecimal ask;

    private LocalDateTime rateUpdatetime;
    private LocalDateTime dbUpdatetime;



    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getRateName() {
        return rateName;
    }

    public void setRateName(String rateName) {
        this.rateName = rateName;
    }

    public BigDecimal getBid() {
        return bid;
    }

    public void setBid(BigDecimal bid) {
        this.bid = bid;
    }

    public BigDecimal getAsk() {
        return ask;
    }

    public void setAsk(BigDecimal ask) {
        this.ask = ask;
    }

    public LocalDateTime getRateUpdatetime() {
        return rateUpdatetime;
    }

    public void setRateUpdatetime(LocalDateTime rateUpdatetime) {
        this.rateUpdatetime = rateUpdatetime;
    }

    public LocalDateTime getDbUpdatetime() {
        return dbUpdatetime;
    }

    public void setDbUpdatetime(LocalDateTime dbUpdatetime) {
        this.dbUpdatetime = dbUpdatetime;
    }
}
