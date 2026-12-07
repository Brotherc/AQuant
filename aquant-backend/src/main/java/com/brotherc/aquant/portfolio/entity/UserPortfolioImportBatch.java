package com.brotherc.aquant.portfolio.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 持仓交易导入批次
 */
@Data
@Entity
@Table(name = "user_portfolio_import_batch")
public class UserPortfolioImportBatch {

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
     * 数据来源
     */
    @Column(name = "source")
    private String source;

    /**
     * 来源文件名
     */
    @Column(name = "source_file_name")
    private String sourceFileName;

    /**
     * 来源文件摘要
     */
    @Column(name = "source_file_hash")
    private String sourceFileHash;

    /**
     * 批次状态
     */
    @Column(name = "status")
    private String status;

    /**
     * 总记录数
     */
    @Column(name = "total_count")
    private Integer totalCount = 0;

    /**
     * 成功数
     */
    @Column(name = "success_count")
    private Integer successCount = 0;

    /**
     * 重复跳过数
     */
    @Column(name = "skip_count")
    private Integer skipCount = 0;

    /**
     * 失败数
     */
    @Column(name = "failure_count")
    private Integer failureCount = 0;

    /**
     * 失败信息
     */
    @Column(name = "error_message")
    private String errorMessage;

    /**
     * 开始时间
     */
    @Column(name = "start_time")
    private LocalDateTime startTime;

    /**
     * 完成时间
     */
    @Column(name = "finish_time")
    private LocalDateTime finishTime;

    /**
     * 创建时间
     */
    @Column(name = "create_time")
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (startTime == null) {
            startTime = now;
        }
        createTime = now;
    }

}
