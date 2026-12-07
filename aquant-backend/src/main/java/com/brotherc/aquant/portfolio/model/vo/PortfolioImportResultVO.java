package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "交易流水导入或同步结果")
public class PortfolioImportResultVO {

    @Schema(description = "导入或同步批次ID")
    private Long batchId;

    @Schema(description = "总记录数")
    private Integer totalCount;

    @Schema(description = "成功新增记录数")
    private Integer successCount;

    @Schema(description = "重复跳过记录数")
    private Integer skipCount;

}
