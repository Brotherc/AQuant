package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "查询交易导入批次请求")
public class PortfolioBatchListReqVO {

    @Schema(description = "投资组合ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "投资组合ID不能为空")
    private Long portfolioId;

    @Schema(description = "券商账户ID（可选，不传时查询组合下全部账户的批次）")
    private Long accountId;

}
