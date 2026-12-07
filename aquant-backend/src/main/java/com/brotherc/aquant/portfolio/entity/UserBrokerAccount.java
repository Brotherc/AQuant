package com.brotherc.aquant.portfolio.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户券商账户
 */
@Data
@Entity
@Table(name = "user_broker_account")
public class UserBrokerAccount {

    /**
     * 主键ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 投资组合ID
     */
    @Column(name = "portfolio_id")
    private Long portfolioId;

    /**
     * 用户ID，用于直接校验账户归属
     */
    @Column(name = "user_id")
    private Long userId;

    /**
     * 账户名称
     */
    @Column(name = "account_name")
    private String accountName;

    /**
     * 券商代码
     */
    @Column(name = "broker_code")
    private String brokerCode;

    /**
     * 券商名称
     */
    @Column(name = "broker_name")
    private String brokerName;

    /**
     * 脱敏账户号码
     */
    @Column(name = "account_no_masked")
    private String accountNoMasked;

    /**
     * 用户、券商和账户号码的SHA-256摘要
     */
    @Column(name = "account_no_hash")
    private String accountNoHash;

    /**
     * 账户类型
     */
    @Column(name = "account_type")
    private String accountType = "SECURITIES";

    /**
     * 同步方式
     */
    @Column(name = "sync_mode")
    private String syncMode = "MANUAL";

    /**
     * 账户状态
     */
    @Column(name = "status")
    private String status = "ACTIVE";

    /**
     * 是否删除
     */
    @Column(name = "deleted")
    private Boolean deleted = false;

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
