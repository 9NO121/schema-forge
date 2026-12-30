package io.schemaforge.util;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;

import io.schemaforge.SchemaForgeException;

/**
 * 命名工具：驼峰转大写下划线、索引名自动生成与超长截取哈希。
 *
 * @author wuzijian
 */
public final class NamingUtils {

    /**
     * 索引名长度上限（Oracle 兼容标识符长度限制）
     */
    public static final int INDEX_NAME_MAX_LENGTH = 30;

    /**
     * 超长截取时保留的全名前缀长度
     */
    private static final int TRUNCATED_PREFIX_LENGTH = 25;

    /**
     * 超长截取时附加的哈希位数
     */
    private static final int HASH_LENGTH = 4;

    /**
     * 十六进制字符表（小写）
     */
    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

    private NamingUtils() {
    }

    /**
     * 驼峰转大写下划线：tenantId → TENANT_ID；已是大写下划线的名称经转换不变。
     *
     * @param name 字段名或列名
     * @return 大写下划线名称
     */
    public static String toUpperUnderscore(String name) {
        StringBuilder builder = new StringBuilder(name.length() + 8);
        for (int i = 0; i < name.length(); i++) {
            char current = name.charAt(i);
            if (Character.isUpperCase(current) && i > 0 && needSeparator(name, i)) {
                builder.append('_');
            }
            builder.append(Character.toUpperCase(current));
        }
        return builder.toString();
    }

    /**
     * 判断大写字符前是否需要补下划线：前一字符是小写或数字，或连续大写后接小写（如 URLValue → URL_VALUE）
     */
    private static boolean needSeparator(String name, int index) {
        char previous = name.charAt(index - 1);
        if (Character.isLowerCase(previous) || Character.isDigit(previous)) {
            return true;
        }
        return Character.isUpperCase(previous)
                && index + 1 < name.length()
                && Character.isLowerCase(name.charAt(index + 1));
    }

    /**
     * 生成索引名：全名 IDX_表名_列1_列2...（列按书写顺序、下划线连接）；
     * 全名不超过 30 字符直接使用，超过时取全名前 25 字符 + "_" + 全名 UTF-8 MD5 十六进制小写前 4 位。
     *
     * @param tableName 表名（大写）
     * @param columns   索引列名列表（大写，按书写顺序）
     * @return 最终索引名（不超过 30 字符，确定可复现）
     */
    public static String generateIndexName(String tableName, List<String> columns) {
        StringBuilder fullName = new StringBuilder("IDX_").append(tableName);
        for (String column : columns) {
            fullName.append('_').append(column);
        }
        String name = fullName.toString();
        if (name.length() <= INDEX_NAME_MAX_LENGTH) {
            return name;
        }
        return name.substring(0, TRUNCATED_PREFIX_LENGTH) + "_" + md5Hex(name).substring(0, HASH_LENGTH);
    }

    /**
     * 计算字符串 UTF-8 字节的 MD5 十六进制小写表示
     */
    private static String md5Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8.name()));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(HEX_DIGITS[(b >> 4) & 0x0F]).append(HEX_DIGITS[b & 0x0F]);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException | UnsupportedEncodingException e) {
            // JDK 必备算法与字符集，正常环境不会发生
            throw new SchemaForgeException("计算索引名哈希失败：" + e.getMessage(), e);
        }
    }

    /**
     * 名称统一按大写处理（不带引号、大小写不敏感）
     *
     * @param name 原始名称
     * @return 去除首尾空白后的大写名称
     */
    public static String normalizeName(String name) {
        return name.trim().toUpperCase(Locale.ROOT);
    }
}