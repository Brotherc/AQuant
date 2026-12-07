package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "创建或修改投资组合请求")
public class PortfolioSaveReqVO {

    @Schema(description = "投资组合ID（为空时表示新建，非空时表示修改）")
    private Long id;

    @Schema(description = "投资组合名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "投资组合名称不能为空")
    @Size(max = 100, message = "投资组合名称不能超过100个字符")
    private String name;

    @Schema(description = "组合基础币种（如 CNY、USD、HKD，创建后不可修改）", defaultValue = "CNY")
    @Size(max = 10, message = "基础币种不能超过10个字符")
    private String baseCurrency = "CNY";

    @Schema(description = "业绩比较基准代码（如 sh000300、HSI、SPX）")
    @Size(max = 20, message = "基准指数代码不能超过20个字符")
    private String benchmarkCode;

    @Schema(description = "是否为默认组合", defaultValue = "false")
    private Boolean defaultPortfolio = false;

}
