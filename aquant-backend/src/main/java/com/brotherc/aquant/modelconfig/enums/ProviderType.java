package com.brotherc.aquant.modelconfig.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.List;

/**
 * 系统支持的模型供应商类型及其默认接入配置。
 */
@Getter
@RequiredArgsConstructor
public enum ProviderType {

    OPENAI("OpenAI", "https://api.openai.com/v1", ApiMode.RESPONSES, true),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com", ApiMode.CHAT_COMPLETIONS, true),
    QWEN("通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", ApiMode.CHAT_COMPLETIONS, true),
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai/", ApiMode.CHAT_COMPLETIONS, true),
    MOONSHOT("Moonshot", "https://api.moonshot.cn/v1", ApiMode.CHAT_COMPLETIONS, true),
    ZHIPU("智谱 AI", "https://open.bigmodel.cn/api/paas/v4", ApiMode.CHAT_COMPLETIONS, true),
    OPENAI_COMPATIBLE("自定义兼容接口", null, ApiMode.CHAT_COMPLETIONS, false);

    /**
     * 系统内置的默认供应商类型列表（按界面展示顺序排列）
     */
    public static final List<ProviderType> BUILTIN_TYPES = Arrays.stream(values())
            .filter(t -> Boolean.TRUE.equals(t.getBuiltin()))
            .toList();

    /**
     * 供应商默认展示名称（内置供应商的固定名称，自定义供应商不可重名占用）
     */
    private final String displayName;

    /**
     * 供应商官方默认接口基础地址（Base URL），自定义兼容接口为 null
     */
    private final String defaultBaseUrl;

    /**
     * 供应商默认使用的模型接口协议模式（RESPONSES / CHAT_COMPLETIONS）
     */
    private final ApiMode defaultApiMode;

    /**
     * 是否为系统内置默认供应商（true：系统自动初始化且名称与地址固定；false：用户自定义兼容接口）
     */
    private final Boolean builtin;

    public static ProviderType fromValue(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        for (ProviderType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("不支持的供应商类型: " + value);
    }

    public static boolean isReservedBuiltinName(String name) {
        if (StringUtils.isBlank(name)) {
            return false;
        }
        String trimmed = name.trim();
        return BUILTIN_TYPES.stream().anyMatch(t -> t.displayName.equalsIgnoreCase(trimmed));
    }

}
