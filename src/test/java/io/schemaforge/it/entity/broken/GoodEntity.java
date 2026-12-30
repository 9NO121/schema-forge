package io.schemaforge.it.entity.broken;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoTable;

/**
 * 正常实体（表名字典序在后）：验证 fail-fast=false 时前表失败后本表仍被创建。
 *
 * @author wuzijian
 */
@AutoTable(name = "ZZZ_GOOD")
public class GoodEntity {

    /**
     * 主键
     */
    @AutoColumn(primaryKey = true, length = 32)
    private String id;
}