package io.schemaforge.scan;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 测试用仿 MyBatis-Plus 注解：简单类名同为 TableField，验证按注解类名反射识别、不引入依赖。
 *
 * @author wuzijian
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface TableField {

    /**
     * 是否为表字段，false 时不建列
     */
    boolean exist() default true;
}