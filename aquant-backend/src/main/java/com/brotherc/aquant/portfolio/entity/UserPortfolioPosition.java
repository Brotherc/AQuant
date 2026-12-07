package com.brotherc.aquant.portfolio.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户账户当前持仓
 */
@Data
@Entity
@Table(name = "user_portfolio_position")
public class UserPortfolioPosition {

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
     * 资产类型
     */
    @Column(name = "asset_type")
    private String assetType;

    /**
     * 交易市场
     */
    @Column(name = "market")
    private String market;

    /**
     * 系统标准资产代码
     */
    @Column(name = "asset_code")
    private String assetCode;

    /**
     * 资产名称
     */
    @Column(name = "asset_name")
    private String assetName;

    /**
     * 币种
     */
    @Column(name = "currency")
    private String currency = "CNY";

    /**
     * 持仓数量
     */
    @Column(name = "quantity")
    private BigDecimal quantity;

    /**
     * 可用数量
     */
    @Column(name = "available_quantity")
    private BigDecimal availableQuantity;

    /**
     * 平均成本价
     */
    @Column(name = "cost_price")
    private BigDecimal costPrice;

    /**
     * 保本价（券商同步直取接口值）
     */
    @Column(name = "keep_cost_price")
    private BigDecimal keepCostPrice;

    /**
     * 持仓成本金额
     */
    @Column(name = "cost_amount")
    private BigDecimal costAmount;

    /**
     * 最新价格或净值
     */
    @Column(name = "latest_price")
    private BigDecimal latestPrice;

    /**
     * 最新市值
     */
    @Column(name = "market_value")
    private BigDecimal marketValue;

    /**
     * 未实现盈亏
     */
    @Column(name = "unrealized_profit")
    private BigDecimal unrealizedProfit;

    /**
     * 持仓盈亏比例(%)（券商同步直取接口值）
     */
    @Column(name = "income_rate")
    private BigDecimal incomeRate;

    /**
     * 当日盈亏（券商同步直取接口值）
     */
    @Column(name = "day_income")
    private BigDecimal dayIncome;

    /**
     * 当日盈亏比例(%)（券商同步直取接口值）
     */
    @Column(name = "day_income_rate")
    private BigDecimal dayIncomeRate;

    /**
     * 行情或净值日期
     */
    @Column(name = "quote_date")
    private LocalDate quoteDate;

    /**
     * 计算时间
     */
    @Column(name = "calculate_time")
    private LocalDateTime calculateTime;

    /**
     * 创建时间
     */
    @Column(name = "create_time")
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        createTime = now;
        updateTime = now;
    }

    @PreUpdate
    public void preUpdate() {
        updateTime = LocalDateTime.now();
    }

}
