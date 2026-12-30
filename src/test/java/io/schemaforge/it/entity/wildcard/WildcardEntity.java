package io.schemaforge.it.entity.wildcard;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoTable;

/**
 * JDBC 元数据 _ 通配符回归实体：表名 T_ORDER 含下划线，
 * 库中存在 TXORDER 时 getTables/getColumns 的模式匹配会误命中，必须精确过滤。
 *
 * @author wuzijian
 */
@AutoTable(name = "T_ORDER")
public class WildcardEntity {

    /**
     * 主键
     */
    @AutoColumn(primaryKey = true, length = 32)
    private String id;

    /**
     * 名称
     */
    @AutoColumn(length = 64)
    private String name;
}