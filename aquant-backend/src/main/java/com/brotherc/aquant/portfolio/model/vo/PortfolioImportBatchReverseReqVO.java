package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "撤销交易导入批次请求")
public class PortfolioImportBatchReverseReqVO {

    @Schema(description = "券商账户ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "券商账户ID不能为空")
    private Long accountId;

    @Schema(description = "导入批次ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "导入批次ID不能为空")
    private Long batchId;

}
