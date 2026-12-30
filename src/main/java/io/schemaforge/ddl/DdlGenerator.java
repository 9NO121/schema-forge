package io.schemaforge.ddl;

import java.util.ArrayList;
import java.util.List;

import io.schemaforge.model.ColumnDefinition;
import io.schemaforge.model.IndexDefinition;
import io.schemaforge.model.TableDefinition;

/**
 * DDL 生成器：按 OSCAR / Oracle 兼容语法生成建表、加列、建索引、注释语句。
 *
 * @author wuzijian
 */
public final class DdlGenerator {

    private DdlGenerator() {
    }

    /**
     * 生成建表语句：列按列名字典序排列（保证确定性），联合主键列序按列名字典序，主键约束内联在建表语句中。
     *
     * @param table 表定义
     * @return CREATE TABLE 语句
     */
    public static String createTable(TableDefinition table) {
        List<ColumnDefinition> sortedColumns = sortedColumns(table.getColumns());
        StringBuilder sql = new StringBuilder("CREATE TABLE ").append(table.getName()).append(" (");
        for (int i = 0; i < sortedColumns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(columnFragment(sortedColumns.get(i)));
        }
        List<String> primaryKeyColumns = new ArrayList<>();
        for (ColumnDefinition column : sortedColumns) {
            if (column.isPrimaryKey()) {
                primaryKeyColumns.add(column.getName());
            }
        }
        if (!primaryKeyColumns.isEmpty()) {
            sql.append(", PRIMARY KEY (").append(String.join(", ", primaryKeyColumns)).append(")");
        }
        return sql.append(")").toString();
    }

    /**
     * 生成加列语句：ALTER TABLE ... ADD，默认值随语句一起下发。
     *
     * @param tableName 表名
     * @param column    列定义
     * @return ALTER TABLE ADD 语句
     */
    public static String addColumn(String tableName, ColumnDefinition column) {
        return "ALTER TABLE " + tableName + " ADD (" + columnFragment(column) + ")";
    }

    /**
     * 生成建索引语句（unique 时生成 CREATE UNIQUE INDEX）。
     *
     * @param tableName 表名
     * @param index     索引定义
     * @return CREATE INDEX 语句
     */
    public static String createIndex(String tableName, IndexDefinition index) {
        return "CREATE " + (index.isUnique() ? "UNIQUE " : "") + "INDEX " + index.getName()
                + " ON " + tableName + " (" + String.join(", ", index.getColumns()) + ")";
    }

    /**
     * 生成表注释语句，注释文本单引号自动加倍。
     *
     * @param tableName 表名
     * @param comment   注释原文
     * @return COMMENT ON TABLE 语句
     */
    public static String tableComment(String tableName, String comment) {
        return "COMMENT ON TABLE " + tableName + " IS '" + escapeComment(comment) + "'";
    }

    /**
     * 生成列注释语句，注释文本单引号自动加倍。
     *
     * @param tableName  表名
     * @param columnName 列名
     * @param comment    注释原文
     * @return COMMENT ON COLUMN 语句
     */
    public static String columnComment(String tableName, String columnName, String comment) {
        return "COMMENT ON COLUMN " + tableName + "." + columnName + " IS '" + escapeComment(comment) + "'";
    }

    /**
     * 列定义片段：列名 类型 [DEFAULT 字面量] [NOT NULL]；defaultValue 原样拼接，不做转义
     */
    private static String columnFragment(ColumnDefinition column) {
        StringBuilder fragment = new StringBuilder(column.getName()).append(' ').append(column.getSqlType());
        if (!column.getDefaultValue().isEmpty()) {
            fragment.append(" DEFAULT ").append(column.getDefaultValue());
        }
        if (column.isNotNull()) {
            fragment.append(" NOT NULL");
        }
        return fragment.toString();
    }

    /**
     * 注释文本单引号自动加倍（写 it's 生成 it''s）
     */
    private static String escapeComment(String comment) {
        return comment.replace("'", "''");
    }

    /**
     * 列按列名字典序排序（返回新列表，不改动原列表）
     *
     * @param columns 原列定义列表
     * @return 按列名字典序排列的新列表
     */
    public static List<ColumnDefinition> sortedColumns(List<ColumnDefinition> columns) {
        List<ColumnDefinition> sorted = new ArrayList<>(columns);
        sorted.sort((left, right) -> left.getName().compareTo(right.getName()));
        return sorted;
    }
}