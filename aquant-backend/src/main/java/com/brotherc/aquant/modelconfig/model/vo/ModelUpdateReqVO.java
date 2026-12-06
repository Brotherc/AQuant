package com.brotherc.aquant.modelconfig.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "更新 AI 模型配置请求对象")
public class ModelUpdateReqVO {

    @Schema(description = "模型主键 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "模型ID不能为空")
    private Integer id;

    @Schema(description = "供应商模型标识(如 deepseek-chat / gpt-5)", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "模型标识不能为空")
    @Size(max = 100, message = "模型标识不能超过100个字符")
    private String modelName;

}
