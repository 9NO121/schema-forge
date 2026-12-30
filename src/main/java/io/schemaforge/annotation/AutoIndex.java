package io.schemaforge.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注在类上，声明联合索引或唯一索引，可重复标注。
 * <p>单列普通索引在字段上写 {@code @AutoColumn(index = true)} 即可。</p>
 *
 * @author wuzijian
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Repeatable(AutoIndexes.class)
public @interface AutoIndex {

    /**
     * 索引名，默认自动生成（IDX_表名_列...，超 30 字符截取加 4 位哈希）；显式指定超过 30 字符启动报错
     */
    String name() default "";

    /**
     * 索引列数组，必填；按书写顺序建联合索引，可写数据库列名或驼峰字段名（统一驼峰转大写下划线归一化）
     */
    String[] columns();

    /**
     * 是否唯一索引，默认 false；true 时生成 CREATE UNIQUE INDEX
     */
    boolean unique() default false;
}