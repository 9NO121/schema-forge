package io.schemaforge.schema;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import io.schemaforge.dialect.OscarDialect;
import io.schemaforge.model.DatabaseTable;
import io.schemaforge.util.NamingUtils;

/**
 * 库中现有结构读取器：表 / 列 / 索引走 JDBC 元数据，注释走 OSCAR 的 USER_ 注释视图。
 *
 * @author wuzijian
 */
public class DatabaseSchemaReader {

    /**
     * JDBC 元数据对象类型：表
     */
    private static final String[] TABLE_TYPES = {"TABLE"};

    /**
     * 读取指定表的现有结构快照。
     *
     * @param connection 数据库连接
     * @param tableName  表名（大写）
     * @return 现有结构；表不存在返回 null
     * @throws SQLException 读取失败时抛出（由上层包装为启动错误）
     */
    public DatabaseTable read(Connection connection, String tableName) throws SQLException {
        DatabaseMetaData metaData = connection.getMetaData();
        String catalog = connection.getCatalog();
        String schema = resolveSchema(connection);
        if (!tableExists(metaData, catalog, schema, tableName)) {
            return null;
        }
        DatabaseTable table = new DatabaseTable();
        // tableNamePattern 按 JDBC 规范把 _ 当单字符通配符（T_ORDER 会命中 TXORDER），
        // 结果行必须按归一化大写表名精确过滤后才能采信
        try (ResultSet resultSet = metaData.getColumns(catalog, schema, tableName, "%")) {
            while (resultSet.next()) {
                if (!tableName.equals(NamingUtils.normalizeName(resultSet.getString("TABLE_NAME")))) {
                    continue;
                }
                table.getColumnNames().add(NamingUtils.normalizeName(resultSet.getString("COLUMN_NAME")));
            }
        }
        // approximate=true：不要求驱动为统计索引实时计算精确基数
        try (ResultSet resultSet = metaData.getIndexInfo(catalog, schema, tableName, false, true)) {
            while (resultSet.next()) {
                String indexName = resultSet.getString("INDEX_NAME");
                // 表索引统计行（tableIndexStatistic）无索引名，跳过
                if (indexName != null) {
                    table.getIndexNames().add(NamingUtils.normalizeName(indexName));
                }
            }
        }
        readComments(connection, tableName, table);
        return table;
    }

    /**
     * 读取当前 schema；老驱动按 JDBC 4.0 实现时 getSchema 会抛 AbstractMethodError（非 SQLException），
     * 捕获 Throwable 后回退 null（不按 schema 过滤），H2 等完整实现行为不变。
     *
     * @param connection 数据库连接
     * @return 当前 schema；驱动未提供或异常时返回 null
     */
    public String resolveSchema(Connection connection) {
        try {
            return connection.getSchema();
        } catch (Throwable e) {
            return null;
        }
    }

    /**
     * 判断表是否存在：getTables 的 tableNamePattern 含 _ 通配语义，逐行按大写表名精确比对
     */
    private boolean tableExists(DatabaseMetaData metaData, String catalog, String schema, String tableName)
            throws SQLException {
        try (ResultSet resultSet = metaData.getTables(catalog, schema, tableName, TABLE_TYPES)) {
            while (resultSet.next()) {
                if (tableName.equals(NamingUtils.normalizeName(resultSet.getString("TABLE_NAME")))) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * 通过 USER_TAB_COMMENTS / USER_COL_COMMENTS 读取现有表注释与列注释
     */
    private void readComments(Connection connection, String tableName, DatabaseTable table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(OscarDialect.QUERY_TABLE_COMMENT)) {
            statement.setString(1, tableName);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    table.setTableComment(resultSet.getString("COMMENTS"));
                }
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(OscarDialect.QUERY_COLUMN_COMMENTS)) {
            statement.setString(1, tableName);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String columnName = NamingUtils.normalizeName(resultSet.getString("COLUMN_NAME"));
                    table.getColumnComments().put(columnName, resultSet.getString("COMMENTS"));
                }
            }
        }
    }
}