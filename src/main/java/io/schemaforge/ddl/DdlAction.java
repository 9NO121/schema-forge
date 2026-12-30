package io.schemaforge.ddl;

/**
 * 一条待执行（或 dry-run 计划）的 DDL 动作。
 *
 * @author wuzijian
 */
public class DdlAction {

    /**
     * DDL 动作类别
     */
    public enum Kind {
        /**
         * 建表
         */
        CREATE_TABLE,
        /**
         * 加列
         */
        ADD_COLUMN,
        /**
         * 建索引
         */
        CREATE_INDEX,
        /**
         * 注释（表注释 / 列注释）
         */
        COMMENT
    }

    /**
     * 动作类别（用于分类计数）
     */
    private final Kind kind;

    /**
     * 完整 SQL 语句
     */
    private final String sql;

    /**
     * 逐条日志文本（不含 [schema-forge] 前缀）
     */
    private final String logText;

    /**
     * 所属表名（大写下划线），用于脚本导出按表分段注释；无归属时为 null
     */
    private final String tableName;

    /**
     * 构造 DDL 动作（无归属表信息）。
     *
     * @param kind    动作类别
     * @param sql     完整 SQL
     * @param logText 日志文本
     */
    public DdlAction(Kind kind, String sql, String logText) {
        this(kind, sql, logText, null);
    }

    /**
     * 构造 DDL 动作。
     *
     * @param kind      动作类别
     * @param sql       完整 SQL
     * @param logText   日志文本
     * @param tableName 所属表名（大写下划线），可为 null
     */
    public DdlAction(Kind kind, String sql, String logText, String tableName) {
        this.kind = kind;
        this.sql = sql;
        this.logText = logText;
        this.tableName = tableName;
    }

    public Kind getKind() {
        return kind;
    }

    public String getSql() {
        return sql;
    }

    public String getLogText() {
        return logText;
    }

    public String getTableName() {
        return tableName;
    }
}