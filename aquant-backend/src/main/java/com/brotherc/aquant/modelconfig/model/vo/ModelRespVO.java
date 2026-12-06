package com.brotherc.aquant.modelconfig.model.vo;

import com.brotherc.aquant.common.utils.JsonUtils;
import com.brotherc.aquant.modelconfig.entity.AiModelConfig;
import com.brotherc.aquant.modelconfig.entity.AiModelProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@Schema(description = "AI 模型配置响应对象")
public class ModelRespVO {

    @Schema(description = "模型主键 ID")
    private Integer id;

    @Schema(description = "所属模型供应商 ID")
    private Integer providerId;

    @Schema(description = "所属模型供应商名称")
    private String providerName;

    @Schema(description = "所属模型供应商类型")
    private String providerType;

    @Schema(description = "供应商模型标识")
    private String modelName;

    @Schema(description = "接口协议模式: RESPONSES / CHAT_COMPLETIONS")
    private String apiMode;

    @Schema(description = "是否支持工具调用(Tool Calling)")
    private Boolean supportsToolCalling;

    @Schema(description = "是否支持结构化输出(Structured Output)")
    private Boolean supportsStructuredOutput;

    @Schema(description = "是否支持流式输出(Streaming)")
    private Boolean supportsStreaming;

    @Schema(description = "是否支持深度推理(Reasoning)")
    private Boolean supportsReasoning;

    @Schema(description = "模型扩展配置")
    private Map<String, Object> extraSettings;

    @Schema(description = "最近一次连接测试状态: SUCCESS / FAILED")
    private String lastTestStatus;

    @Schema(description = "最近一次连接测试提示或错误信息")
    private String lastTestMessage;

    @Schema(description = "最近一次连接测试时间")
    private LocalDateTime lastTestAt;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;

    public static ModelRespVO from(AiModelConfig model, AiModelProvider provider) {
        return ModelRespVO.builder()
                .id(model.getId())
                .providerId(model.getProviderId())
                .providerName(provider.getName())
                .providerType(provider.getProviderType())
                .modelName(model.getModelName())
                .apiMode(model.getApiMode())
                .supportsToolCalling(model.getSupportsToolCalling())
                .supportsStructuredOutput(model.getSupportsStructuredOutput())
                .supportsStreaming(model.getSupportsStreaming())
                .supportsReasoning(model.getSupportsReasoning())
                .extraSettings(JsonUtils.parseMap(model.getExtraSettings()))
                .lastTestStatus(model.getLastTestStatus())
                .lastTestMessage(model.getLastTestMessage())
                .lastTestAt(model.getLastTestAt())
                .createdAt(model.getCreatedAt())
                .updatedAt(model.getUpdatedAt())
                .build();
    }

}
