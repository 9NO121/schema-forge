package io.schemaforge.diff;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

import io.schemaforge.ddl.DdlAction;
import io.schemaforge.it.entity.sample.FundsWorkHours;
import io.schemaforge.model.DatabaseTable;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.scan.EntityParser;

/**
 * 差分逻辑测试：缺表 / 缺列 / 缺索引 / 注释更新 / 已有列不改 / 幂等 / 表内动作顺序。
 *
 * @author wuzijian
 */
public class SchemaDifferTest {

    private final EntityParser parser = new EntityParser();
    private final SchemaDiffer differ = new SchemaDiffer();

    /**
     * 缺表：建表 → 建索引 → 注释（先表后列、列名字典序），共 6 条（契约 4.2 口径）
     */
    @Test
    public void testNewTableActionOrderAndCount() {
        TableDefinition table = parser.parse(FundsWorkHours.class);
        List<DdlAction> actions = differ.diff(table, null);
        Assert.assertEquals(6, actions.size());
        Assert.assertEquals(DdlAction.Kind.CREATE_TABLE, actions.get(0).getKind());
        Assert.assertEquals(DdlAction.Kind.CREATE_INDEX, actions.get(1).getKind());
        Assert.assertEquals(DdlAction.Kind.COMMENT, actions.get(2).getKind());
        Assert.assertEquals("COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'", actions.get(2).getSql());
        Assert.assertEquals("COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'",
                actions.get(3).getSql());
        Assert.assertEquals("COMMENT ON COLUMN FUNDS_WORK_HOURS.ID IS '主键'", actions.get(4).getSql());
        Assert.assertEquals("COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'", actions.get(5).getSql());
        Assert.assertTrue(actions.get(0).getLogText().startsWith("表 FUNDS_WORK_HOURS 不存在 -> CREATE TABLE"));
    }

    /**
     * 幂等：结构 / 注释完全一致时无任何动作
     */
    @Test
    public void testIdempotentWhenStructureMatches() {
        TableDefinition table = parser.parse(FundsWorkHours.class);
        DatabaseTable existing = existingSnapshot();
        existing.getColumnComments().put("ID", "主键");
        existing.getColumnComments().put("TENANT_ID", "租户ID");
        existing.getColumnComments().put("APPLY_DEPT_NAME", "申请部门名称");
        existing.setTableComment("工时申请主表");
        Assert.assertTrue(differ.diff(table, existing).isEmpty());
    }

    /**
     * 缺列：只补缺失列且按列名字典序；已有列即使类型 / 长度不一致也不产生动作
     */
    @Test
    public void testMissingColumnsSortedAndExistingUntouched() {
        TableDefinition table = parser.parse(FundsWorkHours.class);
        DatabaseTable existing = new DatabaseTable();
        // 库里 ID 长度与注解不同，也不改
        existing.getColumnNames().add("ID");
        existing.setTableComment("工时申请主表");
        existing.getColumnComments().put("ID", "主键");
        List<DdlAction> actions = differ.diff(table, existing);
        // 加列 2（字典序 APPLY_DEPT_NAME、TENANT_ID）+ 建索引 1 + 列注释 2
        Assert.assertEquals(5, actions.size());
        Assert.assertEquals("ALTER TABLE FUNDS_WORK_HOURS ADD (APPLY_DEPT_NAME VARCHAR(128))",
                actions.get(0).getSql());
        Assert.assertEquals("ALTER TABLE FUNDS_WORK_HOURS ADD (TENANT_ID VARCHAR(64) NOT NULL)",
                actions.get(1).getSql());
        Assert.assertEquals(DdlAction.Kind.CREATE_INDEX, actions.get(2).getKind());
        Assert.assertEquals(DdlAction.Kind.COMMENT, actions.get(3).getKind());
        Assert.assertEquals(DdlAction.Kind.COMMENT, actions.get(4).getKind());
    }

    /**
     * 缺索引：库里已有同名索引跳过（不核对列）；不同名则新建
     */
    @Test
    public void testIndexComparedByNameOnly() {
        TableDefinition table = parser.parse(FundsWorkHours.class);
        DatabaseTable existing = existingSnapshot();
        // 同名但列不同的索引：跳过，不产生 CREATE INDEX
        existing.getIndexNames().add("IDX_FUNDS_WORK_HOURS_TENA_F82C");
        List<DdlAction> actions = differ.diff(table, existing);
        for (DdlAction action : actions) {
            Assert.assertNotEquals(DdlAction.Kind.CREATE_INDEX, action.getKind());
        }
    }

    /**
     * 注释更新：不一致才更新；注解不写 comment（空）不管库里原注释、不清空
     */
    @Test
    public void testCommentUpdateRules() {
        TableDefinition table = parser.parse(FundsWorkHours.class);
        DatabaseTable existing = existingSnapshot();
        existing.setTableComment("旧表注释");
        existing.getColumnComments().put("ID", "主键");
        existing.getColumnComments().put("TENANT_ID", "旧租户注释");
        // APPLY_DEPT_NAME 库里无注释 → 补写
        List<DdlAction> actions = differ.diff(table, existing);
        Assert.assertEquals(3, actions.size());
        Assert.assertEquals("COMMENT ON TABLE FUNDS_WORK_HOURS IS '工时申请主表'", actions.get(0).getSql());
        Assert.assertEquals("COMMENT ON COLUMN FUNDS_WORK_HOURS.APPLY_DEPT_NAME IS '申请部门名称'",
                actions.get(1).getSql());
        Assert.assertEquals("COMMENT ON COLUMN FUNDS_WORK_HOURS.TENANT_ID IS '租户ID'", actions.get(2).getSql());

        // 注解表注释置空：库里原注释保留，不产生表注释动作
        table.setComment("");
        DatabaseTable same = existingSnapshot();
        same.setTableComment("随便什么原注释");
        same.getColumnComments().put("ID", "主键");
        same.getColumnComments().put("TENANT_ID", "租户ID");
        same.getColumnComments().put("APPLY_DEPT_NAME", "申请部门名称");
        Assert.assertTrue(differ.diff(table, same).isEmpty());
    }

    /**
     * 与契约 4.2 示例一致的现有结构快照（列齐、索引齐、注释另设；库中索引名按读取器口径为大写）
     */
    private DatabaseTable existingSnapshot() {
        DatabaseTable existing = new DatabaseTable();
        existing.setColumnNames(new HashSet<>(Arrays.asList("ID", "TENANT_ID", "APPLY_DEPT_NAME")));
        existing.getIndexNames().add("IDX_FUNDS_WORK_HOURS_TENA_F82C");
        return existing;
    }
}