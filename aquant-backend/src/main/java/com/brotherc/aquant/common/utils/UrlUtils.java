package com.brotherc.aquant.common.utils;

import com.brotherc.aquant.common.exception.ExceptionEnum;
import org.apache.commons.lang3.StringUtils;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;

/**
 * URL 格式校验与规范化工具类。
 */
public final class UrlUtils {

    private UrlUtils() {
    }

    /**
     * 校验地址必须是无用户信息的公网 HTTPS URL（拦截 localhost 与内网/保留 IP 字面量），并去除末尾斜杠。
     *
     * @param value 原始 URL 字符串
     * @return 规范化后的 HTTPS URL
     */
    public static String validatePublicHttpsUrl(String value) {
        String normalized = stripTrailingSlash(value.trim());
        URI uri;
        try {
            uri = new URI(normalized);
        } catch (URISyntaxException e) {
            throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址格式无效");
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (!"https".equalsIgnoreCase(scheme) || StringUtils.isBlank(host) || uri.getRawUserInfo() != null) {
            throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址必须是无用户信息的 HTTPS 地址");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lowerHost) || lowerHost.endsWith(".localhost")) {
            throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址不能指向本机");
        }
        if (isIpLiteral(lowerHost)) {
            InetAddress address;
            try {
                address = InetAddress.getByName(lowerHost);
            } catch (UnknownHostException e) {
                throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址格式无效");
            }
            if (!isGlobalPublicAddress(address)) {
                throw ExceptionEnum.MODEL_BASE_URL_INVALID.toFormattedException("API地址不能指向内网或保留地址");
            }
        }
        return normalized;
    }

    /**
     * 去除 URL 末尾所有斜杠。
     *
     * @param url 原始 URL
     * @return 去除末尾斜杠后的字符串
     */
    public static String stripTrailingSlash(String url) {
        if (url == null) {
            return "";
        }
        return url.replaceAll("/+$", "");
    }

    /**
     * 判断给定 IP 地址是否为公网可达地址（排除回环、链路本地、内网、保留段等）。
     *
     * @param address IP 地址对象
     * @return 是否为公网地址
     */
    public static boolean isGlobalPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return false;
        }
        if (address instanceof Inet4Address) {
            byte[] b = address.getAddress();
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            int b2 = b[2] & 0xFF;
            // 0.0.0.0/8, 100.64.0.0/10 (CGNAT), 192.0.0.0/24, 192.0.2.0/24, 198.18.0.0/15 (Benchmark/Fake-IP),
            // 198.51.100.0/24, 203.0.113.0/24, 240.0.0.0/4
            if (b0 == 0 || b0 >= 240) {
                return false;
            }
            if (b0 == 100 && (b1 >= 64 && b1 <= 127)) {
                return false;
            }
            if (b0 == 192 && b1 == 0 && (b2 == 0 || b2 == 2)) {
                return false;
            }
            if (b0 == 198 && (b1 == 18 || b1 == 19)) {
                return false;
            }
            if (b0 == 198 && b1 == 51 && b2 == 100) {
                return false;
            }
            if (b0 == 203 && b1 == 0 && b2 == 113) {
                return false;
            }
            return true;
        }
        if (address instanceof Inet6Address) {
            byte[] b = address.getAddress();
            int first = b[0] & 0xFF;
            int second = b[1] & 0xFF;
            // fc00::/7 (Unique Local Address), 2001:db8::/32 (Documentation)
            if ((first & 0xFE) == 0xFC) {
                return false;
            }
            if (first == 0x20 && second == 0x01 && (b[2] & 0xFF) == 0x0D && (b[3] & 0xFF) == 0xB8) {
                return false;
            }
            return true;
        }
        return false;
    }

    private static boolean isIpLiteral(String host) {
        if (host.contains(":")) {
            return true;
        }
        return host.matches("^\\d{1,3}(\\.\\d{1,3}){3}$");
    }

}
