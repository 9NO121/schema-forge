package io.schemaforge.it.entity.order;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoTable;

/**
 * 表名字典序测试实体（后处理 ZZZ_TEST）。
 *
 * @author wuzijian
 */
@AutoTable(name = "ZZZ_TEST")
public class ZetaEntity {

    /**
     * 主键
     */
    @AutoColumn(primaryKey = true, length = 32)
    private String id;
}