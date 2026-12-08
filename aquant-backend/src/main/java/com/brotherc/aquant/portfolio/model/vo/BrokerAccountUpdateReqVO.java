package com.brotherc.aquant.portfolio.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "修改券商账户请求")
public class BrokerAccountUpdateReqVO {

    @Schema(description = "券商账户ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "券商账户ID不能为空")
    private Long id;

    @Schema(description = "同步方式（MANUAL=手动导入，EM_WEB=东财网页同步，EASYTRADER=客户端同步）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "同步方式不能为空")
    @Size(max = 30, message = "同步方式不能超过30个字符")
    private String syncMode;

}
