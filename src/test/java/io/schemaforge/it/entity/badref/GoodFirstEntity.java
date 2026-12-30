package io.schemaforge.it.entity.badref;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoTable;

/**
 * 定义校验测试正常实体（表名字典序在前）：校验失败时本表也不得被创建。
 *
 * @author wuzijian
 */
@AutoTable(name = "AAA_GOOD")
public class GoodFirstEntity {

    /**
     * 主键
     */
    @AutoColumn(primaryKey = true, length = 32)
    private String id;
}