package io.schemaforge.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * {@link AutoIndex} 的可重复标注容器，由编译器自动合成，使用者无需直接标注。
 *
 * @author wuzijian
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface AutoIndexes {

    /**
     * 同一类上重复标注的索引定义数组
     */
    AutoIndex[] value();
}