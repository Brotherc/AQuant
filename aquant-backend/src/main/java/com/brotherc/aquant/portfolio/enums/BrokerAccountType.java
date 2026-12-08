package com.brotherc.aquant.portfolio.enums;

import com.brotherc.aquant.common.exception.BusinessException;
import com.brotherc.aquant.common.exception.ExceptionEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;

/**
 * 券商账户类型
 */
@Getter
@RequiredArgsConstructor
public enum BrokerAccountType {

    /**
     * 证券账户
     */
    SECURITIES("SECURITIES", "证券账户"),

    /**
     * 基金账户
     */
    FUND("FUND", "基金账户"),

    /**
     * 现金账户
     */
    CASH("CASH", "现金账户"),

    /**
     * 信用账户（融资融券）
     */
    MARGIN("MARGIN", "信用账户"),

    /**
     * 期货账户
     */
    FUTURES("FUTURES", "期货账户");

    private final String code;
    private final String label;

    /**
     * 解析账户类型（为空时默认 SECURITIES，不匹配时抛出业务异常）。
     */
    public static BrokerAccountType parseOrDefault(String value) {
        if (StringUtils.isBlank(value)) {
            return SECURITIES;
        }
        String normalized = value.trim();
        return Arrays.stream(values())
                .filter(item -> item.getCode().equalsIgnoreCase(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL, "不支持的账户类型：" + value));
    }

}
