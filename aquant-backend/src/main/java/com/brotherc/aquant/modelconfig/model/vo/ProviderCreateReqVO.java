package com.brotherc.aquant.modelconfig.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "创建自定义模型供应商请求对象")
public class ProviderCreateReqVO {

    @Schema(description = "自定义供应商名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "名称不能为空")
    @Size(max = 50, message = "名称不能超过50个字符")
    private String name;

    @Schema(description = "模型服务基础地址(Base URL)", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "API地址不能为空")
    @Size(max = 255, message = "API地址不能超过255个字符")
    private String baseUrl;

    @Schema(description = "模型服务接口密钥(API Key)", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "API密钥不能为空")
    @Size(max = 512, message = "API密钥不能超过512个字符")
    private String apiKey;

}
