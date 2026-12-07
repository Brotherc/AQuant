package com.brotherc.aquant.portfolio.model.vo;

import com.brotherc.aquant.portfolio.entity.UserPortfolioImportBatch;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "交易导入批次信息")
public class PortfolioImportBatchVO {

    @Schema(description = "批次ID")
    private Long id;

    @Schema(description = "券商账户ID")
    private Long accountId;

    @Schema(description = "数据来源（如 MANUAL、CSV、EXCEL、EM_WEB、EASYTRADER）")
    private String source;

    @Schema(description = "来源文件名")
    private String sourceFileName;

    @Schema(description = "批次状态")
    private String status;

    @Schema(description = "总记录数")
    private Integer totalCount;

    @Schema(description = "成功数")
    private Integer successCount;

    @Schema(description = "重复跳过数")
    private Integer skipCount;

    @Schema(description = "失败数")
    private Integer failureCount;

    @Schema(description = "失败信息")
    private String errorMessage;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "完成时间")
    private LocalDateTime finishTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    public static PortfolioImportBatchVO from(UserPortfolioImportBatch batch) {
        PortfolioImportBatchVO vo = new PortfolioImportBatchVO();
        vo.setId(batch.getId());
        vo.setAccountId(batch.getAccountId());
        vo.setSource(batch.getSource());
        vo.setSourceFileName(batch.getSourceFileName());
        vo.setStatus(batch.getStatus());
        vo.setTotalCount(batch.getTotalCount());
        vo.setSuccessCount(batch.getSuccessCount());
        vo.setSkipCount(batch.getSkipCount());
        vo.setFailureCount(batch.getFailureCount());
        vo.setErrorMessage(batch.getErrorMessage());
        vo.setStartTime(batch.getStartTime());
        vo.setFinishTime(batch.getFinishTime());
        vo.setCreateTime(batch.getCreateTime());
        return vo;
    }

}
