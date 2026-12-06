package com.brotherc.aquant.modelconfig.model.vo;

import com.brotherc.aquant.modelconfig.entity.AiModelProvider;
import com.brotherc.aquant.modelconfig.enums.ProviderType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDateTime;

@Data
@Builder
@Schema(description = "模型供应商配置响应对象")
public class ProviderRespVO {

    @Schema(description = "供应商主键 ID")
    private Integer id;

    @Schema(description = "供应商名称")
    private String name;

    @Schema(description = "供应商类型")
    private String providerType;

    @Schema(description = "是否为系统内置供应商")
    private Boolean builtin;

    @Schema(description = "模型服务基础地址(Base URL)")
    private String baseUrl;

    @Schema(description = "是否已配置接口密钥")
    private Boolean hasApiKey;

    @Schema(description = "接口密钥末四位脱敏提示")
    private String apiKeyHint;

    @Schema(description = "该供应商下已添加的模型数量")
    private Long modelCount;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;

    public static ProviderRespVO from(AiModelProvider provider) {
        return from(provider, null);
    }

    public static ProviderRespVO from(AiModelProvider provider, Long modelCount) {
        ProviderType type = ProviderType.fromValue(provider.getProviderType());
        return ProviderRespVO.builder()
                .id(provider.getId())
                .name(provider.getName())
                .providerType(provider.getProviderType())
                .builtin(type != null && Boolean.TRUE.equals(type.getBuiltin()))
                .baseUrl(provider.getBaseUrl())
                .hasApiKey(StringUtils.isNotBlank(provider.getApiKeyEncrypted()))
                .apiKeyHint(provider.getApiKeyHint())
                .modelCount(modelCount)
                .createdAt(provider.getCreatedAt())
                .updatedAt(provider.getUpdatedAt())
                .build();
    }

}
