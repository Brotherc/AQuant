package com.brotherc.aquant.modelconfig.enums;

/**
 * 模型调用使用的 OpenAI 兼容 API 协议模式。
 */
public enum ApiMode {

    /**
     * OpenAI Responses API 模式（{@code POST /responses}），适用于 OpenAI 官方新接口协议。
     */
    RESPONSES,

    /**
     * OpenAI Chat Completions API 模式（{@code POST /chat/completions}），适用于主流 OpenAI 兼容厂商与自定义接口。
     */
    CHAT_COMPLETIONS;

}
