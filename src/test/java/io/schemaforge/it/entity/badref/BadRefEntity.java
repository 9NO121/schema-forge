package io.schemaforge.it.entity.badref;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoIndex;
import io.schemaforge.annotation.AutoTable;

/**
 * 定义校验测试错误实体：索引引用不存在的列，应在任何 DDL 之前报错。
 *
 * @author wuzijian
 */
@AutoTable(name = "ZZZ_BADREF")
@AutoIndex(columns = {"NO_SUCH_COL"})
public class BadRefEntity {

    /**
     * 主键
     */
    @AutoColumn(primaryKey = true, length = 32)
    private String id;
}