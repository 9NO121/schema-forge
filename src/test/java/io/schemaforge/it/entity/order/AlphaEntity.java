package io.schemaforge.it.entity.order;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoTable;

/**
 * 表名字典序测试实体（先处理 AAA_TEST）。
 *
 * @author wuzijian
 */
@AutoTable(name = "AAA_TEST")
public class AlphaEntity {

    /**
     * 主键
     */
    @AutoColumn(primaryKey = true, length = 32)
    private String id;
}