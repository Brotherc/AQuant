package com.brotherc.aquant.fund.model.vo;

import com.brotherc.aquant.fund.enums.FundSyncScopeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "更新基金同步范围配置请求")
public class StockFundSyncReqVO {

    @Schema(description = "同步范围列表（ALL 与其他互斥，OVERSEAS / WATCHLIST / PORTFOLIO 可多选）")
    private List<FundSyncScopeEnum> scopes;

}
