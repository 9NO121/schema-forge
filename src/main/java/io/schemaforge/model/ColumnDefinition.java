package io.schemaforge.model;

/**
 * 列定义元模型：注解解析后的最终列结构（类型、可空性均已按规则解析完成）。
 *
 * @author wuzijian
 */
public class ColumnDefinition {

    /**
     * 列名（大写下划线）
     */
    private String name;

    /**
     * 最终 SQL 类型串，如 VARCHAR(64)、DECIMAL(10,0)、CLOB
     */
    private String sqlType;

    /**
     * 是否主键列
     */
    private boolean primaryKey;

    /**
     * 是否生成 NOT NULL（主键列强制为 true）
     */
    private boolean notNull;

    /**
     * 默认值字面量，原样拼进 DEFAULT 后面；空字符串表示不生成 DEFAULT
     */
    private String defaultValue = "";

    /**
     * 列注释原文（未转义）；空字符串表示不写注释、不管库里原注释
     */
    private String comment = "";

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSqlType() {
        return sqlType;
    }

    public void setSqlType(String sqlType) {
        this.sqlType = sqlType;
    }

    public boolean isPrimaryKey() {
        return primaryKey;
    }

    public void setPrimaryKey(boolean primaryKey) {
        this.primaryKey = primaryKey;
    }

    public boolean isNotNull() {
        return notNull;
    }

    public void setNotNull(boolean notNull) {
        this.notNull = notNull;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}