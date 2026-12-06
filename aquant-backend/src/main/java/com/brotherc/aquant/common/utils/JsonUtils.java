package com.brotherc.aquant.common.utils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 通用 JSON 序列化与反序列化工具类。
 */
public final class JsonUtils {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private JsonUtils() {
    }

    /**
     * 将对象序列化为 JSON 字符串（为 null 时序列化为空对象 "{}"）。
     *
     * @param value 待序列化对象
     * @return JSON 字符串
     */
    public static String toJson(Object value) {
        Object safeValue = value == null ? Map.of() : value;
        try {
            return OBJECT_MAPPER.writeValueAsString(safeValue);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }

    /**
     * 将 JSON 字符串反序列化为 Map，输入为空白或格式无效时返回空 LinkedHashMap。
     *
     * @param rawJson 原始 JSON 字符串
     * @return 反序列化后的 Map 对象
     */
    public static Map<String, Object> parseMap(String rawJson) {
        if (StringUtils.isBlank(rawJson)) {
            return new LinkedHashMap<>();
        }
        try {
            return OBJECT_MAPPER.readValue(rawJson, MAP_TYPE);
        } catch (JsonProcessingException e) {
            return new LinkedHashMap<>();
        }
    }

}
