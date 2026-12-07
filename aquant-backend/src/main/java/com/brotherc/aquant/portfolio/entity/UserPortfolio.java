package com.brotherc.aquant.portfolio.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户投资组合
 */
@Data
@Entity
@Table(name = "user_portfolio")
public class UserPortfolio {

    /**
     * 主键ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 用户ID
     */
    @Column(name = "user_id")
    private Long userId;

    /**
     * 投资组合名称
     */
    @Column(name = "name")
    private String name;

    /**
     * 组合基础币种
     */
    @Column(name = "base_currency")
    private String baseCurrency = "CNY";

    /**
     * 业绩比较基准代码
     */
    @Column(name = "benchmark_code")
    private String benchmarkCode;

    /**
     * 是否为默认组合
     */
    @Column(name = "is_default")
    private Boolean defaultPortfolio = false;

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
