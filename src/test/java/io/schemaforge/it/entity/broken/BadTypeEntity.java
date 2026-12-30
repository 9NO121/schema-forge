package io.schemaforge.it.entity.broken;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoTable;

/**
 * DDL 必失败实体：sqlType 为非法语法，建表语句下发即报错（表名字典序在前）。
 *
 * @author wuzijian
 */
@AutoTable(name = "AAA_BAD")
public class BadTypeEntity {

    /**
     * 非法类型列（故意构造语法错误）
     */
    @AutoColumn(sqlType = "VARCHAR(", primaryKey = true)
    private String id;
}