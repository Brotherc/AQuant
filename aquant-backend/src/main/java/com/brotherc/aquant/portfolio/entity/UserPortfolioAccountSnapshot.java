package com.brotherc.aquant.portfolio.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户账户每日资产快照
 */
@Data
@Entity
@Table(name = "user_portfolio_account_snapshot")
public class UserPortfolioAccountSnapshot {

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
     * 快照日期
     */
    @Column(name = "snapshot_date")
    private LocalDate snapshotDate;

    /**
     * 汇总币种
     */
    @Column(name = "currency")
    private String currency;

    /**
     * 现金余额
     */
    @Column(name = "cash_amount")
    private BigDecimal cashAmount;

    /**
     * 持仓市值
     */
    @Column(name = "market_value")
    private BigDecimal marketValue;

    /**
     * 总资产
     */
    @Column(name = "total_asset")
    private BigDecimal totalAsset;

    /**
     * 持仓成本
     */
    @Column(name = "cost_amount")
    private BigDecimal costAmount;

    /**
     * 未实现盈亏
     */
    @Column(name = "unrealized_profit")
    private BigDecimal unrealizedProfit;

    /**
     * 缺少行情的资产数量
     */
    @Column(name = "unpriced_asset_count")
    private Integer unpricedAssetCount;

    /**
     * 创建时间
     */
    @Column(name = "create_time")
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        createTime = LocalDateTime.now();
    }

}
