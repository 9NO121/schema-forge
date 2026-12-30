package io.schemaforge.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注在字段上，覆盖列的默认映射或补充元数据。
 * <p>不写该注解时字段按默认规则映射为列。</p>
 *
 * @author wuzijian
 */
@Documented
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AutoColumn {

    /**
     * 列名，默认字段名驼峰转大写下划线
     */
    String name() default "";

    /**
     * 是否主键，默认 false；主键列强制 NOT NULL，多个字段标 true 即联合主键（列序按列名字典序）
     */
    boolean primaryKey() default false;

    /**
     * 是否可空，默认 true；false 时生成 NOT NULL，对主键列不生效（主键一律 NOT NULL）
     */
    boolean nullable() default true;

    /**
     * 字符串 / 枚举长度，默认 0（未设置，String 用默认 255、枚举用默认 64）；仅 String 与枚举生效，生成 VARCHAR(length)
     */
    int length() default 0;

    /**
     * 数值精度，默认 0（未设置，用类型默认精度并忽略 scale）；仅 BigDecimal / Double / Float 生效，
     * precision &gt; 0 时生成 DECIMAL(precision, scale)，scale 按字面值生效（含 0）
     */
    int precision() default 0;

    /**
     * 数值小数位数，默认 0；仅在 precision &gt; 0 时按字面值生效
     */
    int scale() default 0;

    /**
     * 默认值，默认空（不生成 DEFAULT）；原样拼进 SQL DEFAULT 后面的字面量，字符串要自带单引号
     */
    String defaultValue() default "";

    /**
     * 列注释，默认空（不清空库里原注释）；文本中的单引号由工具自动加倍
     */
    String comment() default "";

    /**
     * 直接指定 SQL 类型，默认空；非空时优先于一切类型映射，如 "CLOB"、"DATE"
     */
    String sqlType() default "";

    /**
     * 是否排除该字段，默认 false；true 时该字段不建列
     */
    boolean ignore() default false;

    /**
     * 是否建该列的单列普通索引，默认 false
     */
    boolean index() default false;
}