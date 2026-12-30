package io.schemaforge.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 表定义元模型：一个 {@code @AutoTable} 实体类解析出的表、列、索引、注释定义。
 *
 * @author wuzijian
 */
public class TableDefinition {

    /**
     * 表名（大写下划线）
     */
    private String name;

    /**
     * 表注释原文（未转义）；空字符串表示不写注释、不管库里原注释
     */
    private String comment = "";

    /**
     * 来源实体类全限定名（用于错误信息定位）
     */
    private String entityClassName;

    /**
     * 列定义列表
     */
    private List<ColumnDefinition> columns = new ArrayList<>();

    /**
     * 索引定义列表（含字段单列索引与类上联合 / 唯一索引）
     */
    private List<IndexDefinition> indexes = new ArrayList<>();

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getEntityClassName() {
        return entityClassName;
    }

    public void setEntityClassName(String entityClassName) {
        this.entityClassName = entityClassName;
    }

    public List<ColumnDefinition> getColumns() {
        return columns;
    }

    public void setColumns(List<ColumnDefinition> columns) {
        this.columns = columns;
    }

    public List<IndexDefinition> getIndexes() {
        return indexes;
    }

    public void setIndexes(List<IndexDefinition> indexes) {
        this.indexes = indexes;
    }
}