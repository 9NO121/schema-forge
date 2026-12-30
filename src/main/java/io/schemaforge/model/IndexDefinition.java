package io.schemaforge.model;

import java.util.List;

/**
 * 索引定义元模型：名称已按生成 / 截取规则解析完成，列名已归一化为大写下划线。
 *
 * @author wuzijian
 */
public class IndexDefinition {

    /**
     * 最终索引名（大写，不超过 30 字符；显式名超长由定义校验报错）
     */
    private String name;

    /**
     * 索引列名列表（大写，按 columns 书写顺序）
     */
    private List<String> columns;

    /**
     * 是否唯一索引
     */
    private boolean unique;

    /**
     * 名称是否来自显式指定（用于校验显式名超长）
     */
    private boolean explicitName;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getColumns() {
        return columns;
    }

    public void setColumns(List<String> columns) {
        this.columns = columns;
    }

    public boolean isUnique() {
        return unique;
    }

    public void setUnique(boolean unique) {
        this.unique = unique;
    }

    public boolean isExplicitName() {
        return explicitName;
    }

    public void setExplicitName(boolean explicitName) {
        this.explicitName = explicitName;
    }

    /**
     * 判断两个索引定义是否完全相同（列序与唯一性一致），用于同定义去重
     *
     * @param other 另一个索引定义
     * @return 定义相同返回 true
     */
    public boolean sameDefinition(IndexDefinition other) {
        return unique == other.unique && columns.equals(other.columns);
    }
}