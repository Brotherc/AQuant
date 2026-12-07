package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Schema(description = "单笔交易流水明细")
public class PortfolioTradeSaveReqVO {

    @Schema(description = "资产类型（STOCK=股票、FUND=基金、CASH=现金等）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "资产类型不能为空")
    private String assetType;

    @Schema(description = "交易市场（如 SH、SZ、HK、US）")
    private String market;

    @Schema(description = "系统标准资产代码")
    @Size(max = 30, message = "资产代码不能超过30个字符")
    private String assetCode;

    @Schema(description = "资产名称快照")
    @Size(max = 100, message = "资产名称不能超过100个字符")
    private String assetName;

    @Schema(description = "流水类型（BUY=买入、SELL=卖出、DIVIDEND=分红、CASH_DEPOSIT=银证转入、CASH_WITHDRAW=银证转出、INTEREST=利息归本等）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "交易类型不能为空")
    private String tradeType;

    @Schema(description = "交易时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "交易时间不能为空")
    private LocalDateTime tradeTime;

    @Schema(description = "交收日期")
    private LocalDate settlementDate;

    @Schema(description = "成交数量")
    @DecimalMin(value = "0", inclusive = false, message = "交易数量必须大于0")
    private BigDecimal quantity;

    @Schema(description = "成交价格")
    @DecimalMin(value = "0", message = "交易价格不能小于0")
    private BigDecimal price;

    @Schema(description = "成交总额")
    private BigDecimal grossAmount;

    @Schema(description = "佣金")
    @DecimalMin(value = "0", message = "佣金不能小于0")
    private BigDecimal commission;

    @Schema(description = "印花税")
    @DecimalMin(value = "0", message = "印花税不能小于0")
    private BigDecimal stampDuty;

    @Schema(description = "过户费")
    @DecimalMin(value = "0", message = "过户费不能小于0")
    private BigDecimal transferFee;

    @Schema(description = "其他费用")
    @DecimalMin(value = "0", message = "其他费用不能小于0")
    private BigDecimal otherFee;

    @Schema(description = "对现金的净影响金额")
    private BigDecimal netAmount;

    @Schema(description = "币种", defaultValue = "CNY")
    private String currency = "CNY";

    @Schema(description = "来源系统流水号")
    private String sourceTradeId;

    @Schema(description = "备注")
    @Size(max = 500, message = "备注不能超过500个字符")
    private String remark;

}
