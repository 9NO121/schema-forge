package io.schemaforge.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注在实体类上，声明该类对应的表由 SchemaForge 管理。
 * <p>标了才纳入管理，不标完全不管；字段默认全部成为列。</p>
 *
 * @author wuzijian
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface AutoTable {

    /**
     * 表名，默认类名驼峰转大写下划线
     */
    String name() default "";

    /**
     * 表注释，默认空（不写或写空字符串效果相同，不清空库里原注释）
     */
    String comment() default "";
}