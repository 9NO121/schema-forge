package io.schemaforge.ddl;

import java.math.BigDecimal;

import org.junit.Assert;
import org.junit.Test;

import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoIndex;
import io.schemaforge.annotation.AutoTable;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.scan.EntityParser;

/**
 * DDL 生成测试：建表列序与联合主键列序、DEFAULT 拼接、NOT NULL、注释转义、唯一索引。
 *
 * @author wuzijian
 */
public class DdlGeneratorTest {

    private final EntityParser parser = new EntityParser();

    /**
     * 建表：列按列名字典序，联合主键列序按列名字典序（与字段声明顺序无关），主键强制 NOT NULL
     */
    @Test
    public void testCreateTableSortedColumnsAndCompositePk() {
        TableDefinition table = parser.parse(CreateTableEntity.class);
        String sql = DdlGenerator.createTable(table);
        Assert.assertEquals("CREATE TABLE GEN_TEST ("
                + "APPLE_KEY VARCHAR(32) NOT NULL, "
                + "PLAIN_COL VARCHAR(255), "
                + "ZEBRA_KEY VARCHAR(32) NOT NULL, "
                + "PRIMARY KEY (APPLE_KEY, ZEBRA_KEY))", sql);
    }

    /**
     * 默认值原样拼接（字符串自带单引号、单引号写两遍），DEFAULT 在 NOT NULL 之前
     */
    @Test
    public void testDefaultValueRawConcatenation() {
        TableDefinition table = parser.parse(DefaultEntity.class);
        String sql = DdlGenerator.createTable(table);
        Assert.assertTrue(sql.contains("STATUS VARCHAR(255) DEFAULT '待审批' NOT NULL"));
        Assert.assertTrue(sql.contains("AMOUNT DECIMAL(10,0) DEFAULT 0.00"));
        Assert.assertTrue(sql.contains("QUOTE_TEXT VARCHAR(255) DEFAULT 'it''s'"));
        // 不设默认值不生成 DEFAULT
        Assert.assertTrue(sql.contains("NO_DEFAULT VARCHAR(255),"));
    }

    /**
     * 加列语句：ALTER TABLE ADD，默认值随语句下发
     */
    @Test
    public void testAddColumn() {
        TableDefinition table = parser.parse(DefaultEntity.class);
        String sql = DdlGenerator.addColumn("GEN_TEST", table.getColumns().get(0));
        Assert.assertEquals("ALTER TABLE GEN_TEST ADD (AMOUNT DECIMAL(10,0) DEFAULT 0.00)", sql);
    }

    /**
     * 注释单引号自动加倍（it's → it''s），与 defaultValue 的原样拼接不同
     */
    @Test
    public void testCommentEscaping() {
        Assert.assertEquals("COMMENT ON TABLE T IS 'it''s'", DdlGenerator.tableComment("T", "it's"));
        Assert.assertEquals("COMMENT ON COLUMN T.C IS 'it''s ok'",
                DdlGenerator.columnComment("T", "C", "it's ok"));
    }

    /**
     * 唯一索引生成 CREATE UNIQUE INDEX，列按书写顺序；字段单列索引为普通索引
     */
    @Test
    public void testCreateIndex() {
        TableDefinition table = parser.parse(IndexEntity.class);
        String plain = DdlGenerator.createIndex("GEN_IDX", table.getIndexes().get(0));
        Assert.assertEquals("CREATE INDEX IDX_GEN_IDX_A_COL ON GEN_IDX (A_COL)", plain);
        String unique = DdlGenerator.createIndex("GEN_IDX", table.getIndexes().get(1));
        Assert.assertEquals("CREATE UNIQUE INDEX MY_IDX ON GEN_IDX (B_COL, A_COL)", unique);
    }

    /**
     * 建表实体：联合主键声明顺序与字典序相反
     */
    @AutoTable(name = "GEN_TEST")
    static class CreateTableEntity {
        @AutoColumn(primaryKey = true, length = 32)
        private String zebraKey;
        private String plainCol;
        @AutoColumn(primaryKey = true, length = 32)
        private String appleKey;
    }

    /**
     * 默认值实体
     */
    @AutoTable(name = "GEN_TEST")
    static class DefaultEntity {
        @AutoColumn(precision = 10, defaultValue = "0.00")
        private BigDecimal amount;
        @AutoColumn(defaultValue = "'it''s'")
        private String quoteText;
        private String noDefault;
        @AutoColumn(defaultValue = "'待审批'", nullable = false)
        private String status;
    }

    /**
     * 索引实体
     */
    @AutoTable(name = "GEN_IDX")
    @AutoIndex(name = "MY_IDX", columns = {"B_COL", "A_COL"}, unique = true)
    static class IndexEntity {
        @AutoColumn(index = true)
        private String aCol;
        private String bCol;
    }
}