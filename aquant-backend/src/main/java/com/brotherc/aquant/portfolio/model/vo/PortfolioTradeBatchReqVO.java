package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "批量保存交易流水请求")
public class PortfolioTradeBatchReqVO {

    @Schema(description = "券商账户ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "券商账户ID不能为空")
    private Long accountId;

    @Schema(description = "数据来源（如 MANUAL、CSV、EXCEL、EM_WEB、EASYTRADER）", defaultValue = "MANUAL")
    private String source = "MANUAL";

    @Schema(description = "来源文件名")
    private String sourceFileName;

    @Schema(description = "来源文件摘要（SHA-256）")
    private String sourceFileHash;

    @Schema(description = "交易流水明细列表", requiredMode = Schema.RequiredMode.REQUIRED)
    @Valid
    @NotEmpty(message = "交易流水不能为空")
    private List<PortfolioTradeSaveReqVO> trades;

}
