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
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 用户模型供应商连接配置。
 */
@Data
@Entity
@Table(name = "ai_model_provider")
public class AiModelProvider {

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
     * 用户自定义的供应商名称
     */
    @Column(name = "name")
    private String name;

    /**
     * 供应商类型
     */
    @Column(name = "provider_type")
    private String providerType;

    /**
     * 模型服务基础地址
     */
    @Column(name = "base_url")
    private String baseUrl;

    /**
     * AES-256-GCM 加密后的模型 API Key
     */
    @ToString.Exclude
    @Column(name = "api_key_encrypted")
    private String apiKeyEncrypted;

    /**
     * API Key 末四位脱敏提示
     */
    @Column(name = "api_key_hint")
    private String apiKeyHint;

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
