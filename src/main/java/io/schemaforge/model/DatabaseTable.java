package io.schemaforge.model;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 库中现有表结构快照：列名、索引名与现有注释（通过 JDBC 元数据与 OSCAR 注释视图读取）。
 *
 * @author wuzijian
 */
public class DatabaseTable {

    /**
     * 现有列名集合（大写）
     */
    private Set<String> columnNames = new HashSet<>();

    /**
     * 现有索引名集合（大写，比对只按索引名）
     */
    private Set<String> indexNames = new HashSet<>();

    /**
     * 现有表注释，库里无注释时为 null
     */
    private String tableComment;

    /**
     * 现有列注释映射（列名 → 注释），库里无注释的列不在映射中或值为 null
     */
    private Map<String, String> columnComments = new HashMap<>();

    public Set<String> getColumnNames() {
        return columnNames;
    }

    public void setColumnNames(Set<String> columnNames) {
        this.columnNames = columnNames;
    }

    public Set<String> getIndexNames() {
        return indexNames;
    }

    public void setIndexNames(Set<String> indexNames) {
        this.indexNames = indexNames;
    }

    public String getTableComment() {
        return tableComment;
    }

    public void setTableComment(String tableComment) {
        this.tableComment = tableComment;
    }

    public Map<String, String> getColumnComments() {
        return columnComments;
    }

    public void setColumnComments(Map<String, String> columnComments) {
        this.columnComments = columnComments;
    }
}