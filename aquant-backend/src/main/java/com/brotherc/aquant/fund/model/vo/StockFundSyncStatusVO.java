package com.brotherc.aquant.fund.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "基金全量同步状态")
public class StockFundSyncStatusVO {

    @Schema(description = "当前同步任务是否正在运行")
    private Boolean running;

}
