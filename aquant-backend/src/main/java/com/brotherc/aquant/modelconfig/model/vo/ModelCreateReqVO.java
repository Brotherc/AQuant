package com.brotherc.aquant.modelconfig.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "创建 AI 模型配置请求对象")
public class ModelCreateReqVO {

    @Schema(description = "所属模型供应商 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "所属供应商不能为空")
    private Integer providerId;

    @Schema(description = "供应商模型标识(如 deepseek-chat / gpt-5)", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "模型标识不能为空")
    @Size(max = 100, message = "模型标识不能超过100个字符")
    private String modelName;

}
