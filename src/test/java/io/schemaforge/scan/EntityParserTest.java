package io.schemaforge.scan;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoIndex;
import io.schemaforge.annotation.AutoTable;
import io.schemaforge.model.ColumnDefinition;
import io.schemaforge.model.IndexDefinition;
import io.schemaforge.model.TableDefinition;

/**
 * 注解解析测试：类型映射、precision/scale 边界、字段跳过、主键规则、索引归一化。
 *
 * @author wuzijian
 */
public class EntityParserTest {

    private final EntityParser parser = new EntityParser();

    /**
     * 契约 6.1 全部默认类型映射
     */
    @Test
    public void testDefaultTypeMapping() {
        Map<String, String> types = columnTypes(parser.parse(TypeMappingEntity.class));
        Assert.assertEquals("VARCHAR(255)", types.get("PLAIN_STRING"));
        Assert.assertEquals("VARCHAR(64)", types.get("SIZED_STRING"));
        Assert.assertEquals("INTEGER", types.get("INT_BOXED"));
        Assert.assertEquals("INTEGER", types.get("INT_PRIMITIVE"));
        Assert.assertEquals("NUMBER(19)", types.get("LONG_VALUE"));
        Assert.assertEquals("NUMBER(5)", types.get("SHORT_VALUE"));
        Assert.assertEquals("NUMBER(3)", types.get("BYTE_VALUE"));
        Assert.assertEquals("DECIMAL(18,2)", types.get("BIG_DECIMAL"));
        Assert.assertEquals("DECIMAL(18,4)", types.get("DOUBLE_VALUE"));
        Assert.assertEquals("DECIMAL(18,4)", types.get("FLOAT_VALUE"));
        Assert.assertEquals("NUMBER(1)", types.get("BOOL_VALUE"));
        Assert.assertEquals("TIMESTAMP", types.get("UTIL_DATE"));
        Assert.assertEquals("TIMESTAMP", types.get("SQL_DATE"));
        Assert.assertEquals("TIMESTAMP", types.get("TIMESTAMP_VALUE"));
        Assert.assertEquals("TIMESTAMP", types.get("LOCAL_DATE"));
        Assert.assertEquals("TIMESTAMP", types.get("LOCAL_DATE_TIME"));
        Assert.assertEquals("BLOB", types.get("BYTES"));
    }

    /**
     * precision/scale 边界：precision=0 用默认并忽略 scale；precision>0 时 scale 按字面值含 0（DECIMAL(10,0)）
     */
    @Test
    public void testPrecisionScaleBoundary() {
        Map<String, String> types = columnTypes(parser.parse(PrecisionEntity.class));
        Assert.assertEquals("DECIMAL(10,0)", types.get("SCALE_ZERO"));
        Assert.assertEquals("DECIMAL(10,2)", types.get("SCALE_TWO"));
        Assert.assertEquals("DECIMAL(18,2)", types.get("SCALE_IGNORED"));
        Assert.assertEquals("DECIMAL(8,3)", types.get("DOUBLE_PRECISION"));
        Assert.assertEquals("DECIMAL(18,4)", types.get("DOUBLE_DEFAULT"));
    }

    /**
     * sqlType 优先于一切类型映射（length / precision 均不生效）
     */
    @Test
    public void testSqlTypeOverridesEverything() {
        Map<String, String> types = columnTypes(parser.parse(SqlTypeEntity.class));
        Assert.assertEquals("CLOB", types.get("AS_CLOB"));
        Assert.assertEquals("DATE", types.get("AS_DATE"));
    }

    /**
     * 字段跳过规则：static / transient / @TableField(exist=false) / @AutoColumn(ignore=true)；
     * @TableField(exist=true) 不跳过
     */
    @Test
    public void testSkipRules() {
        Map<String, String> types = columnTypes(parser.parse(SkipEntity.class));
        Assert.assertFalse(types.containsKey("SERIAL_VERSION_UID"));
        Assert.assertFalse(types.containsKey("TRANSIENT_FLAG"));
        Assert.assertFalse(types.containsKey("DISPLAY_NAME"));
        Assert.assertFalse(types.containsKey("TEMP_FLAG"));
        Assert.assertTrue(types.containsKey("REAL_FIELD"));
        Assert.assertTrue(types.containsKey("TABLE_FIELD_TRUE"));
        Assert.assertEquals(2, types.size());
    }

    /**
     * 主键强制 NOT NULL（nullable=true 不生效），普通列 nullable=false 生成 NOT NULL
     */
    @Test
    public void testPrimaryKeyForcesNotNull() {
        TableDefinition table = parser.parse(PkEntity.class);
        ColumnDefinition zebra = findColumn(table, "ZEBRA_KEY");
        ColumnDefinition apple = findColumn(table, "APPLE_KEY");
        Assert.assertTrue(zebra.isPrimaryKey());
        Assert.assertTrue(zebra.isNotNull());
        Assert.assertTrue(apple.isNotNull());
        Assert.assertFalse(findColumn(table, "NULLABLE_COL").isNotNull());
        Assert.assertTrue(findColumn(table, "NOT_NULL_COL").isNotNull());
    }

    /**
     * 表名 / 列名默认驼峰转大写下划线，显式名称大小写不敏感统一大写
     */
    @Test
    public void testNamingDefaultsAndExplicit() {
        TableDefinition table = parser.parse(NamingEntity.class);
        Assert.assertEquals("NAMING_ENTITY", table.getName());
        Assert.assertEquals("TENANT_ID", table.getColumns().get(0).getName());
        TableDefinition explicit = parser.parse(ExplicitNameEntity.class);
        Assert.assertEquals("MY_TABLE", explicit.getName());
        Assert.assertEquals("MY_COL", explicit.getColumns().get(0).getName());
    }

    /**
     * defaultValue 原样保留（含自带单引号），comment 原文保留（转义在生成阶段）
     */
    @Test
    public void testDefaultValueAndCommentRaw() {
        TableDefinition table = parser.parse(DefaultCommentEntity.class);
        ColumnDefinition column = table.getColumns().get(0);
        Assert.assertEquals("'it''s'", column.getDefaultValue());
        Assert.assertEquals("it's", column.getComment());
    }

    /**
     * 索引解析：字段单列索引、@AutoIndex 可重复、columns 驼峰 / 大写两种写法等价、unique 与显式名
     */
    @Test
    public void testIndexParsing() {
        TableDefinition table = parser.parse(IndexEntity.class);
        Assert.assertEquals(3, table.getIndexes().size());
        IndexDefinition single = table.getIndexes().get(0);
        Assert.assertEquals("IDX_INDEX_ENTITY_TENANT_ID", single.getName());
        Assert.assertFalse(single.isUnique());

        IndexDefinition composite = table.getIndexes().get(1);
        // 全名 IDX_INDEX_ENTITY_TENANT_ID_APPLY_DEPT_NAME 超 30 字符，截取为前 25 字符 + "_" + 4 位哈希
        Assert.assertEquals(30, composite.getName().length());
        Assert.assertTrue(composite.getName().startsWith("IDX_INDEX_ENTITY_TENANT_I_"));
        // 驼峰 tenantId 与大写 APPLY_DEPT_NAME 均归一化为大写下划线
        Assert.assertEquals("TENANT_ID", composite.getColumns().get(0));
        Assert.assertEquals("APPLY_DEPT_NAME", composite.getColumns().get(1));
        Assert.assertTrue(composite.isUnique());

        IndexDefinition explicit = table.getIndexes().get(2);
        Assert.assertEquals("MY_EXPLICIT_IDX", explicit.getName());
        Assert.assertTrue(explicit.isExplicitName());
    }

    /**
     * 无默认映射且未指定 sqlType 的类型：解析即报错，信息指出实体与字段
     */
    @Test
    public void testUnknownTypeFails() {
        try {
            parser.parse(UnknownTypeEntity.class);
            Assert.fail("应抛出定义错误");
        } catch (SchemaForgeException e) {
            Assert.assertTrue(e.getMessage().contains("UnknownTypeEntity"));
            Assert.assertTrue(e.getMessage().contains("mystery"));
        }
    }

    /**
     * 父类字段一并纳入列
     */
    @Test
    public void testSuperclassFieldsIncluded() {
        Map<String, String> types = columnTypes(parser.parse(ChildEntity.class));
        Assert.assertTrue(types.containsKey("BASE_COL"));
        Assert.assertTrue(types.containsKey("CHILD_COL"));
    }

    /**
     * M1 回归：已是大写下划线的列名（含数字后接大写）经归一化不变——
     * MD5SUM / V2FLAG 不被误转为 MD5_SUM / V2_FLAG；line1Name 类驼峰字段默认映射不受影响
     */
    @Test
    public void testUpperUnderscoreColumnsWithDigitsUnchanged() {
        TableDefinition table = parser.parse(DigitColumnEntity.class);
        Map<String, String> types = columnTypes(table);
        Assert.assertTrue(types.containsKey("MD5SUM"));
        Assert.assertTrue(types.containsKey("V2FLAG"));
        // 驼峰字段默认映射仍按数字后插下划线规则（toUpperUnderscore 本身不动）
        Assert.assertTrue(types.containsKey("LINE1_NAME"));
        IndexDefinition index = table.getIndexes().get(0);
        Assert.assertEquals(Arrays.asList("MD5SUM", "V2FLAG"), index.getColumns());
    }

    private Map<String, String> columnTypes(TableDefinition table) {
        Map<String, String> types = new HashMap<>();
        for (ColumnDefinition column : table.getColumns()) {
            types.put(column.getName(), column.getSqlType());
        }
        return types;
    }

    private ColumnDefinition findColumn(TableDefinition table, String name) {
        for (ColumnDefinition column : table.getColumns()) {
            if (column.getName().equals(name)) {
                return column;
            }
        }
        throw new AssertionError("未找到列 " + name);
    }

    /**
     * 类型映射覆盖实体
     */
    @AutoTable
    static class TypeMappingEntity {
        private String plainString;
        @AutoColumn(length = 64)
        private String sizedString;
        private Integer intBoxed;
        private int intPrimitive;
        private Long longValue;
        private Short shortValue;
        private Byte byteValue;
        private BigDecimal bigDecimal;
        private Double doubleValue;
        private Float floatValue;
        private Boolean boolValue;
        private Date utilDate;
        private java.sql.Date sqlDate;
        private Timestamp timestampValue;
        private LocalDate localDate;
        private LocalDateTime localDateTime;
        private byte[] bytes;
    }

    /**
     * precision / scale 边界实体
     */
    @AutoTable
    static class PrecisionEntity {
        @AutoColumn(precision = 10)
        private BigDecimal scaleZero;
        @AutoColumn(precision = 10, scale = 2)
        private BigDecimal scaleTwo;
        @AutoColumn(scale = 5)
        private BigDecimal scaleIgnored;
        @AutoColumn(precision = 8, scale = 3)
        private Double doublePrecision;
        private Double doubleDefault;
    }

    /**
     * sqlType 优先实体
     */
    @AutoTable
    static class SqlTypeEntity {
        @AutoColumn(sqlType = "CLOB", length = 100)
        private String asClob;
        @AutoColumn(sqlType = "DATE")
        private LocalDateTime asDate;
    }

    /**
     * 字段跳过实体
     */
    @AutoTable
    static class SkipEntity {
        private static final long serialVersionUID = 1L;
        private transient String transientFlag;
        @TableField(exist = false)
        private String displayName;
        @AutoColumn(ignore = true)
        private String tempFlag;
        @TableField(exist = true)
        private String tableFieldTrue;
        private String realField;
    }

    /**
     * 主键规则实体：联合主键字段声明顺序与列名字典序相反
     */
    @AutoTable
    static class PkEntity {
        @AutoColumn(primaryKey = true)
        private String zebraKey;
        @AutoColumn(primaryKey = true)
        private String appleKey;
        private String nullableCol;
        @AutoColumn(nullable = false)
        private String notNullCol;
    }

    /**
     * 默认命名实体
     */
    @AutoTable
    static class NamingEntity {
        private String tenantId;
    }

    /**
     * 显式小写名称实体（统一按大写处理）
     */
    @AutoTable(name = "my_table")
    static class ExplicitNameEntity {
        @AutoColumn(name = "my_col")
        private String whatever;
    }

    /**
     * 默认值与注释原文实体
     */
    @AutoTable
    static class DefaultCommentEntity {
        @AutoColumn(defaultValue = "'it''s'", comment = "it's")
        private String text;
    }

    /**
     * 索引解析实体：单列索引 + 重复 @AutoIndex（驼峰 / 大写混写、唯一、显式名）
     */
    @AutoTable
    @AutoIndex(columns = {"tenantId", "APPLY_DEPT_NAME"}, unique = true)
    @AutoIndex(name = "MY_EXPLICIT_IDX", columns = {"REAL_COL"})
    static class IndexEntity {
        @AutoColumn(index = true)
        private String tenantId;
        private String applyDeptName;
        private String realCol;
    }

    /**
     * 无映射类型实体
     */
    @AutoTable
    static class UnknownTypeEntity {
        private Object mystery;
    }

    /**
     * 父类实体
     */
    static class BaseEntity {
        private String baseCol;
    }

    /**
     * 继承父类字段的子实体
     */
    @AutoTable
    static class ChildEntity extends BaseEntity {
        private String childCol;
    }

    /**
     * 数字后接大写的真实列名实体：索引引用 MD5SUM / V2FLAG 不得被误转
     */
    @AutoTable
    @AutoIndex(columns = {"MD5SUM", "V2FLAG"})
    static class DigitColumnEntity {
        private String md5sum;
        private String v2flag;
        private String line1Name;
    }
}