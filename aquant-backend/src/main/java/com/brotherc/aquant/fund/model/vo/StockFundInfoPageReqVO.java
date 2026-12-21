package com.brotherc.aquant.fund.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "股票基金数据分页查询入参")
public class StockFundInfoPageReqVO {

    @Schema(description = "关键字（基金代码、简称或拼音模糊匹配）")
    private String keyword;

    @Schema(description = "基金代码")
    private String fundCode;

    @Schema(description = "基金名称")
    private String fundName;

    @Schema(description = "基金类型")
    private String fundType;

    @Schema(description = "是否包含美股")
    private Boolean includeUsStock;

    @Schema(description = "是否仅看纳斯达克相关基金")
    private Boolean includeNasdaq;

}
