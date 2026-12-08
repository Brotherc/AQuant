package com.brotherc.aquant.portfolio.enums;

import com.brotherc.aquant.common.exception.BusinessException;
import com.brotherc.aquant.common.exception.ExceptionEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;

/**
 * 券商账户数据同步方式
 */
@Getter
@RequiredArgsConstructor
public enum BrokerSyncMode {

    /**
     * 手动导入（文件导入或手工录入）
     */
    MANUAL("MANUAL", "手动导入"),

    /**
     * 东方财富网页交易同步
     */
    EM_WEB("EM_WEB", "东财网页同步"),

    /**
     * easytrader 客户端同步
     */
    EASYTRADER("EASYTRADER", "客户端同步");

    private final String code;
    private final String label;

    /**
     * 解析同步方式（为空时默认 MANUAL，不匹配时抛出业务异常）。
     */
    public static BrokerSyncMode parseOrDefault(String value) {
        if (StringUtils.isBlank(value)) {
            return MANUAL;
        }
        String normalized = value.trim();
        return Arrays.stream(values())
                .filter(item -> item.getCode().equalsIgnoreCase(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL, "暂不支持该账户同步方式：" + value));
    }

}
