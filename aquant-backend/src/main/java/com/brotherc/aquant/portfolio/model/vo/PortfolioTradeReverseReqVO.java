package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "冲正交易流水请求")
public class PortfolioTradeReverseReqVO {

    @Schema(description = "券商账户ID（可选，不传时自动校验流水归属）")
    private Long accountId;

    @Schema(description = "交易流水ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "交易流水ID不能为空")
    private Long tradeId;

}
