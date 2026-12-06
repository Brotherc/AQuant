package com.brotherc.aquant.modelconfig.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户 AI 模型配置。
 */
@Data
@Entity
@Table(name = "ai_model_config")
public class AiModelConfig {

    /**
     * 主键 ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /**
     * 所属用户 ID
     */
    @Column(name = "user_id")
    private Long userId;

    /**
     * 模型供应商配置 ID
     */
    @Column(name = "provider_id")
    private Integer providerId;

    /**
     * 供应商模型标识
     */
    @Column(name = "model_name")
    private String modelName;

    /**
     * 接口协议模式
     */
    @Column(name = "api_mode")
    private String apiMode = "RESPONSES";

    /**
     * 系统识别的工具调用能力
     */
    @Column(name = "supports_tool_calling")
    private Boolean supportsToolCalling = false;

    /**
     * 系统识别的结构化输出能力
     */
    @Column(name = "supports_structured_output")
    private Boolean supportsStructuredOutput = false;

    /**
     * 系统识别的流式输出能力
     */
    @Column(name = "supports_streaming")
    private Boolean supportsStreaming = false;

    /**
     * 系统识别的推理能力
     */
    @Column(name = "supports_reasoning")
    private Boolean supportsReasoning = false;

    /**
     * 模型扩展配置（JSON 格式）
     */
    @Column(name = "extra_settings")
    private String extraSettings = "{}";

    /**
     * 最近连接测试状态
     */
    @Column(name = "last_test_status")
    private String lastTestStatus;

    /**
     * 最近连接测试信息
     */
    @Column(name = "last_test_message")
    private String lastTestMessage;

    /**
     * 最近连接测试时间
     */
    @Column(name = "last_test_at")
    private LocalDateTime lastTestAt;

    /**
     * 创建时间
     */
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

}
