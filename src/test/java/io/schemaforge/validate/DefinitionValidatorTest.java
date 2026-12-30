package io.schemaforge.validate;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoIndex;
import io.schemaforge.annotation.AutoTable;
import io.schemaforge.model.DatabaseTable;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.scan.EntityParser;

/**
 * 定义校验测试：索引引用不存在列、同表索引撞名、显式索引名超长、重复表 / 列、同定义去重。
 *
 * @author wuzijian
 */
public class DefinitionValidatorTest {

    private final EntityParser parser = new EntityParser();
    private final DefinitionValidator validator = new DefinitionValidator();

    /**
     * 索引引用不存在的列：报错信息指出表名与列名
     */
    @Test
    public void testIndexReferencesMissingColumn() {
        TableDefinition table = parser.parse(BadRefEntity.class);
        try {
            validator.validate(Collections.singletonList(table), Collections.emptyMap());
            Assert.fail("应抛出定义错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("BAD_REF"));
            Assert.assertTrue(e.getMessage().contains("NO_SUCH_COL"));
        }
    }

    /**
     * 索引引用库中已有但实体未声明的列：属于最终表结构，校验通过
     */
    @Test
    public void testIndexReferencesDatabaseOnlyColumn() {
        TableDefinition table = parser.parse(DbOnlyRefEntity.class);
        DatabaseTable existing = new DatabaseTable();
        existing.getColumnNames().add("LEGACY_COL");
        Map<String, DatabaseTable> existingTables = new HashMap<>();
        existingTables.put(table.getName(), existing);
        validator.validate(Collections.singletonList(table), existingTables);
    }

    /**
     * 同表索引撞名（定义不同却同名，含显式重名）：报错信息指出表名与索引名
     */
    @Test
    public void testDuplicateIndexNameDifferentDefinition() {
        TableDefinition table = parser.parse(DupIndexEntity.class);
        try {
            validator.validate(Collections.singletonList(table), Collections.emptyMap());
            Assert.fail("应抛出定义错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("DUP_INDEX"));
            Assert.assertTrue(e.getMessage().contains("SAME_NAME"));
        }
    }

    /**
     * 名称、列、唯一性完全相同的重复索引定义：去重保留一个，不报错
     */
    @Test
    public void testIdenticalIndexDefinitionsDeduplicated() {
        TableDefinition table = parser.parse(IdenticalIndexEntity.class);
        validator.validate(Collections.singletonList(table), Collections.emptyMap());
        Assert.assertEquals(1, table.getIndexes().size());
    }

    /**
     * 显式索引名超过 30 字符：报错信息指出索引名
     */
    @Test
    public void testExplicitIndexNameTooLong() {
        TableDefinition table = parser.parse(LongNameEntity.class);
        try {
            validator.validate(Collections.singletonList(table), Collections.emptyMap());
            Assert.fail("应抛出定义错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("THIS_INDEX_NAME_IS_WAY_TOO_LONG_FOR_ORACLE"));
            Assert.assertTrue(e.getMessage().contains("30"));
        }
    }

    /**
     * 多个实体映射同一张表：报错信息指出两个实体类名
     */
    @Test
    public void testDuplicateTableName() {
        TableDefinition first = parser.parse(DupTableOne.class);
        TableDefinition second = parser.parse(DupTableTwo.class);
        try {
            validator.validate(Arrays.asList(first, second), Collections.emptyMap());
            Assert.fail("应抛出定义错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("SHARED_TABLE"));
            Assert.assertTrue(e.getMessage().contains("DupTableOne"));
            Assert.assertTrue(e.getMessage().contains("DupTableTwo"));
        }
    }

    /**
     * 同表列名重复（两个字段显式指定同一列名）：报错
     */
    @Test
    public void testDuplicateColumnName() {
        TableDefinition table = parser.parse(DupColumnEntity.class);
        try {
            validator.validate(Collections.singletonList(table), Collections.emptyMap());
            Assert.fail("应抛出定义错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("DUP_COLUMN"));
            Assert.assertTrue(e.getMessage().contains("SAME_COL"));
        }
    }

    /**
     * M1 回归：索引引用数字后接大写的真实列（MD5SUM / V2FLAG）不得误报"引用不存在的列"
     */
    @Test
    public void testIndexOnDigitColumnsValidates() {
        TableDefinition table = parser.parse(DigitRefEntity.class);
        validator.validate(Collections.singletonList(table), Collections.emptyMap());
        Assert.assertEquals(Arrays.asList("MD5SUM", "V2FLAG"), table.getIndexes().get(0).getColumns());
    }

    /**
     * 索引引用不存在列的实体
     */
    @AutoTable(name = "BAD_REF")
    @AutoIndex(columns = {"NO_SUCH_COL"})
    static class BadRefEntity {
        @AutoColumn(primaryKey = true)
        private String id;
    }

    /**
     * 索引引用库中已有列的实体
     */
    @AutoTable(name = "DB_ONLY_REF")
    @AutoIndex(columns = {"LEGACY_COL"})
    static class DbOnlyRefEntity {
        @AutoColumn(primaryKey = true)
        private String id;
    }

    /**
     * 显式重名但定义不同的实体
     */
    @AutoTable(name = "DUP_INDEX")
    @AutoIndex(name = "SAME_NAME", columns = {"A_COL"})
    @AutoIndex(name = "SAME_NAME", columns = {"B_COL"})
    static class DupIndexEntity {
        @AutoColumn(primaryKey = true)
        private String id;
        private String aCol;
        private String bCol;
    }

    /**
     * 完全相同的重复索引定义实体（字段单列索引与类上显式同定义）
     */
    @AutoTable(name = "IDENTICAL_INDEX")
    @AutoIndex(name = "IDX_IDENTICAL_INDEX_A_COL", columns = {"A_COL"})
    static class IdenticalIndexEntity {
        @AutoColumn(primaryKey = true)
        private String id;
        @AutoColumn(index = true)
        private String aCol;
    }

    /**
     * 显式索引名超长实体
     */
    @AutoTable(name = "LONG_NAME")
    @AutoIndex(name = "THIS_INDEX_NAME_IS_WAY_TOO_LONG_FOR_ORACLE", columns = {"ID"})
    static class LongNameEntity {
        @AutoColumn(primaryKey = true)
        private String id;
    }

    /**
     * 重复表名实体一
     */
    @AutoTable(name = "SHARED_TABLE")
    static class DupTableOne {
        @AutoColumn(primaryKey = true)
        private String id;
    }

    /**
     * 重复表名实体二
     */
    @AutoTable(name = "SHARED_TABLE")
    static class DupTableTwo {
        @AutoColumn(primaryKey = true)
        private String id;
    }

    /**
     * 重复列名实体
     */
    @AutoTable(name = "DUP_COLUMN")
    static class DupColumnEntity {
        @AutoColumn(name = "SAME_COL", primaryKey = true)
        private String id;
        @AutoColumn(name = "SAME_COL")
        private String other;
    }

    /**
     * 索引引用数字后接大写真实列的实体
     */
    @AutoTable(name = "DIGIT_REF")
    @AutoIndex(columns = {"MD5SUM", "V2FLAG"})
    static class DigitRefEntity {
        @AutoColumn(primaryKey = true)
        private String id;
        private String md5sum;
        private String v2flag;
    }
}