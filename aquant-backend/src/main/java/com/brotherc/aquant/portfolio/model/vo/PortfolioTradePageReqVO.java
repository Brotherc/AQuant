package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "分页查询交易流水请求")
public class PortfolioTradePageReqVO {

    @Schema(description = "投资组合ID（与券商账户ID至少传一个）")
    private Long portfolioId;

    @Schema(description = "券商账户ID（与投资组合ID至少传一个）")
    private Long accountId;

    @Schema(description = "导入批次ID（可选，按导入批次筛选）")
    private Long importBatchId;

}
