package com.brotherc.aquant.fund.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "基金全量同步触发结果")
public class StockFundSyncVO {

    @Schema(description = "是否成功启动本次同步任务")
    private Boolean started;

    @Schema(description = "当前同步任务是否正在运行")
    private Boolean running;

}
