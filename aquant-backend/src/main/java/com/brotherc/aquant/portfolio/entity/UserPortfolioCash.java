package com.brotherc.aquant.portfolio.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户账户当前现金
 */
@Data
@Entity
@Table(name = "user_portfolio_cash")
public class UserPortfolioCash {

    /**
     * 主键ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 券商账户ID
     */
    @Column(name = "account_id")
    private Long accountId;

    /**
     * 币种
     */
    @Column(name = "currency")
    private String currency;

    /**
     * 现金总余额
     */
    @Column(name = "total_balance")
    private BigDecimal totalBalance;

    /**
     * 可用余额
     */
    @Column(name = "available_balance")
    private BigDecimal availableBalance;

    /**
     * 可取余额
     */
    @Column(name = "withdrawable_balance")
    private BigDecimal withdrawableBalance;

    /**
     * 冻结余额
     */
    @Column(name = "frozen_balance")
    private BigDecimal frozenBalance;

    /**
     * 更新时间
     */
    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @PrePersist
    @PreUpdate
    public void preSave() {
        updateTime = LocalDateTime.now();
    }

}
