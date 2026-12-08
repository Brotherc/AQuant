package com.brotherc.aquant.portfolio.model.vo;

import com.brotherc.aquant.portfolio.enums.BrokerAccountType;
import com.brotherc.aquant.portfolio.enums.BrokerSyncMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "创建券商账户请求")
public class BrokerAccountCreateReqVO {

    @Schema(description = "投资组合ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "投资组合ID不能为空")
    private Long portfolioId;

    @Schema(description = "券商代码（如 EM、CMS、HTSC 等）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "券商代码不能为空")
    @Size(max = 50, message = "券商代码不能超过50个字符")
    private String brokerCode;

    @Schema(description = "账户类型（如 SECURITIES、FUND）", defaultValue = "SECURITIES")
    @Size(max = 30, message = "账户类型不能超过30个字符")
    private String accountType = BrokerAccountType.SECURITIES.getCode();

    @Schema(description = "同步方式（MANUAL=手动导入，EM_WEB=东财网页同步，EASYTRADER=客户端同步）", defaultValue = "MANUAL")
    @Size(max = 30, message = "同步方式不能超过30个字符")
    private String syncMode = BrokerSyncMode.MANUAL.getCode();

}
