package com.brotherc.aquant.portfolio.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户投资组合交易流水
 */
@Data
@Entity
@Table(name = "user_portfolio_trade")
public class UserPortfolioTrade {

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
     * 导入批次ID
     */
    @Column(name = "import_batch_id")
    private Long importBatchId;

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
     * 资产名称快照
     */
    @Column(name = "asset_name")
    private String assetName;

    /**
     * 流水类型
     */
    @Column(name = "trade_type")
    private String tradeType;

    /**
     * 交易时间
     */
    @Column(name = "trade_time")
    private LocalDateTime tradeTime;

    /**
     * 交收日期
     */
    @Column(name = "settlement_date")
    private LocalDate settlementDate;

    /**
     * 成交数量
     */
    @Column(name = "quantity")
    private BigDecimal quantity;

    /**
     * 成交价格
     */
    @Column(name = "price")
    private BigDecimal price;

    /**
     * 成交总额
     */
    @Column(name = "gross_amount")
    private BigDecimal grossAmount;

    /**
     * 佣金
     */
    @Column(name = "commission")
    private BigDecimal commission;

    /**
     * 印花税
     */
    @Column(name = "stamp_duty")
    private BigDecimal stampDuty;

    /**
     * 过户费
     */
    @Column(name = "transfer_fee")
    private BigDecimal transferFee;

    /**
     * 其他费用
     */
    @Column(name = "other_fee")
    private BigDecimal otherFee;

    /**
     * 对现金的净影响金额
     */
    @Column(name = "net_amount")
    private BigDecimal netAmount;

    /**
     * 币种
     */
    @Column(name = "currency")
    private String currency = "CNY";

    /**
     * 数据来源
     */
    @Column(name = "source")
    private String source;

    /**
     * 来源系统流水号
     */
    @Column(name = "source_trade_id")
    private String sourceTradeId;

    /**
     * 流水幂等摘要
     */
    @Column(name = "dedup_key")
    private String dedupKey;

    /**
     * NORMAL或REVERSED
     */
    @Column(name = "status")
    private String status = "NORMAL";

    /**
     * 备注
     */
    @Column(name = "remark")
    private String remark;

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
