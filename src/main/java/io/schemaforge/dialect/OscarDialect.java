package io.schemaforge.dialect;

/**
 * 神通 OSCAR 方言（Oracle 兼容语法）：现有注释通过 USER_ 视图读取比对。
 * <p>USER_ 视图只覆盖当前连接用户自身 schema，跨 schema 管理不在本期范围。
 * 表 / 列 / 索引的存在性通过 JDBC DatabaseMetaData 读取，各驱动通用。</p>
 *
 * @author wuzijian
 */
public final class OscarDialect {

    /**
     * 查询表注释的 SQL（入参：表名）
     */
    public static final String QUERY_TABLE_COMMENT =
            "SELECT COMMENTS FROM USER_TAB_COMMENTS WHERE TABLE_NAME = ?";

    /**
     * 查询列注释的 SQL（入参：表名；结果列：COLUMN_NAME、COMMENTS）
     */
    public static final String QUERY_COLUMN_COMMENTS =
            "SELECT COLUMN_NAME, COMMENTS FROM USER_COL_COMMENTS WHERE TABLE_NAME = ?";

    private OscarDialect() {
    }
}