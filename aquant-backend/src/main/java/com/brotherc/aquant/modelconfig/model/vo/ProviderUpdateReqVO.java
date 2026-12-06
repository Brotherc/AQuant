package com.brotherc.aquant.modelconfig.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "更新模型供应商请求对象")
public class ProviderUpdateReqVO {

    @Schema(description = "供应商主键 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "供应商ID不能为空")
    private Integer id;

    @Schema(description = "供应商名称")
    @Size(max = 50, message = "名称不能超过50个字符")
    private String name;

    @Schema(description = "模型服务基础地址(Base URL)")
    @Size(max = 255, message = "API地址不能超过255个字符")
    private String baseUrl;

    @Schema(description = "新的接口密钥(API Key)，留空表示保留原密钥不变")
    @Size(max = 512, message = "API密钥不能超过512个字符")
    private String apiKey;

}
