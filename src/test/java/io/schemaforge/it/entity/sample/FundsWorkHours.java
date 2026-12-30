package io.schemaforge.it.entity.sample;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoIndex;
import io.schemaforge.annotation.AutoTable;

/**
 * 契约 4.1 最小示例实体：首次建表应产生 6 条 DDL（建表 1、建索引 1、注释 4）。
 *
 * @author wuzijian
 */
@AutoTable(name = "FUNDS_WORK_HOURS", comment = "工时申请主表")
@AutoIndex(columns = {"TENANT_ID", "APPLY_DEPT_NAME"})
public class FundsWorkHours {

    /**
     * 主键
     */
    @AutoColumn(primaryKey = true, length = 64, comment = "主键")
    private String id;

    /**
     * 租户ID
     */
    @AutoColumn(length = 64, nullable = false, comment = "租户ID")
    private String tenantId;

    /**
     * 申请部门名称
     */
    @AutoColumn(length = 128, comment = "申请部门名称")
    private String applyDeptName;
}