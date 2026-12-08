package com.brotherc.aquant.portfolio.enums;

import com.brotherc.aquant.common.exception.BusinessException;
import com.brotherc.aquant.common.exception.ExceptionEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.List;

/**
 * 支持的券商及基金平台枚举
 */
@Getter
@AllArgsConstructor
public enum BrokerInstitution {

    EM("EM", "东方财富证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.EM_WEB,
            List.of(BrokerSyncMode.EM_WEB, BrokerSyncMode.EASYTRADER, BrokerSyncMode.MANUAL),
            List.of("EASTMONEY")),

    CMS("CMS", "招商证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    HTSC("HTSC", "华泰证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    CITICS("CITICS", "中信证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    GTJA("GTJA", "国泰海通", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    GF("GF", "广发证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    YINHE("YINHE", "中国银河证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    PINGAN("PINGAN", "平安证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    GUOSEN("GUOSEN", "国信证券", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    CSC("CSC", "中信建投", "证券公司",
            BrokerAccountType.SECURITIES,
            List.of(BrokerAccountType.SECURITIES, BrokerAccountType.MARGIN, BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL, BrokerSyncMode.EASYTRADER),
            List.of()),

    TIANTIAN("TIANTIAN", "天天基金", "场外基金平台",
            BrokerAccountType.FUND,
            List.of(BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL),
            List.of()),

    ALIPAY("ALIPAY", "支付宝基金", "场外基金平台",
            BrokerAccountType.FUND,
            List.of(BrokerAccountType.FUND),
            BrokerSyncMode.MANUAL,
            List.of(BrokerSyncMode.MANUAL),
            List.of());

    private final String code;
    private final String name;
    private final String category;
    private final BrokerAccountType defaultAccountType;
    private final List<BrokerAccountType> accountTypes;
    private final BrokerSyncMode defaultSyncMode;
    private final List<BrokerSyncMode> syncModes;
    private final List<String> aliases;

    /**
     * 根据券商代码或别名解析机构枚举，不存在时抛出业务异常。
     */
    public static BrokerInstitution ofCode(String code) {
        if (StringUtils.isBlank(code)) {
            throw new BusinessException(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL, "券商代码不能为空");
        }
        String normalized = code.trim().toUpperCase();
        return Arrays.stream(values())
                .filter(item -> item.code.equals(normalized) || item.aliases.contains(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ExceptionEnum.PORTFOLIO_TRADE_PARAMS_ILLEGAL, "不支持的券商代码：" + code));
    }

}
