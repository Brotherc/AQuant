package com.brotherc.aquant.fund.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 基金同步范围枚举（ALL 与其他选项互斥，其余选项可多选并集）
 */
@Getter
@RequiredArgsConstructor
public enum FundSyncScopeEnum {

    ALL("全部"),
    OVERSEAS("海外"),
    WATCHLIST("自选"),
    PORTFOLIO("持仓");

    private final String label;

    /**
     * 归一化同步范围：
     * - 为空时返回默认 [OVERSEAS]
     * - 包含 ALL 时强制归一为 [ALL]（与其他选项互斥）
     * - 其余场景去重并保持声明顺序
     */
    public static List<FundSyncScopeEnum> normalize(Collection<FundSyncScopeEnum> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            return List.of(OVERSEAS);
        }
        Set<FundSyncScopeEnum> set = EnumSet.noneOf(FundSyncScopeEnum.class);
        for (FundSyncScopeEnum scope : scopes) {
            if (scope != null) {
                set.add(scope);
            }
        }
        if (set.isEmpty()) {
            return List.of(OVERSEAS);
        }
        if (set.contains(ALL)) {
            return List.of(ALL);
        }
        return new ArrayList<>(set);
    }

    /**
     * 从逗号分隔字符串解析范围列表（支持校验非法值）
     */
    public static List<FundSyncScopeEnum> parseStrict(String rawValue) {
        if (StringUtils.isBlank(rawValue)) {
            throw new IllegalArgumentException("基金同步范围不能为空");
        }
        List<FundSyncScopeEnum> parsed = new ArrayList<>();
        for (String token : rawValue.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                parsed.add(FundSyncScopeEnum.valueOf(trimmed.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("不支持的基金同步范围: " + trimmed);
            }
        }
        if (parsed.isEmpty()) {
            throw new IllegalArgumentException("基金同步范围不能为空");
        }
        return normalize(parsed);
    }

    /**
     * 容错解析（用于读取数据库历史配置，解析失败回退默认 [OVERSEAS]）
     */
    public static List<FundSyncScopeEnum> parseOrDefault(String rawValue) {
        if (StringUtils.isBlank(rawValue)) {
            return List.of(OVERSEAS);
        }
        List<FundSyncScopeEnum> parsed = new ArrayList<>();
        for (String token : rawValue.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                parsed.add(FundSyncScopeEnum.valueOf(trimmed.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // 忽略非法配置项
            }
        }
        return normalize(parsed);
    }

    public static String format(Collection<FundSyncScopeEnum> scopes) {
        return normalize(scopes).stream()
                .map(Enum::name)
                .collect(Collectors.joining(","));
    }

}
