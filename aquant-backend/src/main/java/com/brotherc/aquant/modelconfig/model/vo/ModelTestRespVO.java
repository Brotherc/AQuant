package com.brotherc.aquant.modelconfig.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "模型连通性测试结果响应对象")
public class ModelTestRespVO {

    @Schema(description = "连接测试是否成功")
    private Boolean success;

    @Schema(description = "测试结果说明或错误信息")
    private String message;

    @Schema(description = "连接测试耗时(毫秒)")
    private Long latencyMs;

}
