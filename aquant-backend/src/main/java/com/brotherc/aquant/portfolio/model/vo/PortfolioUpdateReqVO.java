package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "修改投资组合请求")
public class PortfolioUpdateReqVO {

    @Schema(description = "投资组合ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "投资组合ID不能为空")
    private Long id;

    @Schema(description = "投资组合名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "投资组合名称不能为空")
    @Size(max = 30, message = "投资组合名称不能超过30个字符")
    private String name;

    @Schema(description = "业绩比较基准代码（如 sh000300、HSI、SPX）")
    @Size(max = 20, message = "基准指数代码不能超过20个字符")
    private String benchmarkCode;

}
