package com.brotherc.aquant.modelconfig.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import lombok.ToString;

@Data
@Builder
@Schema(description = "内部运行时模型连接配置响应对象")
public class RuntimeModelRespVO {

    @Schema(description = "模型主键 ID")
    private Integer id;

    @Schema(description = "所属模型供应商 ID")
    private Integer providerId;

    @Schema(description = "所属模型供应商类型")
    private String providerType;

    @Schema(description = "模型服务基础地址(Base URL)")
    private String baseUrl;

    @ToString.Exclude
    @Schema(description = "AES-256-GCM 加密后的接口密钥")
    private String apiKeyEncrypted;

    @Schema(description = "供应商模型标识")
    private String modelName;

    @Schema(description = "接口协议模式: RESPONSES / CHAT_COMPLETIONS")
    private String apiMode;

    @Schema(description = "是否支持工具调用")
    private Boolean supportsToolCalling;

    @Schema(description = "是否支持结构化输出")
    private Boolean supportsStructuredOutput;

    @Schema(description = "是否支持流式输出")
    private Boolean supportsStreaming;

    @Schema(description = "是否支持深度推理")
    private Boolean supportsReasoning;

}
