package com.brotherc.aquant.common.utils;

import com.brotherc.aquant.common.exception.BusinessException;
import com.brotherc.aquant.common.exception.ExceptionEnum;
import org.apache.commons.lang3.StringUtils;

/**
 * 通用参数校验与规范化工具类。
 */
public final class ParamUtils {

    private ParamUtils() {
    }

    /**
     * 校验必填文本非空并去除首尾空白，为空时抛出参数校验业务异常。
     *
     * @param raw     原始文本
     * @param message 为空时的错误提示信息
     * @return 去除首尾空白后的文本
     */
    public static String normalizeRequiredText(String raw, String message) {
        if (StringUtils.isBlank(raw)) {
            throw new BusinessException(ExceptionEnum.SYS_CHECK_ERROR, message);
        }
        return raw.trim();
    }

}
