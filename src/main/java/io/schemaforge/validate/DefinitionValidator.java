package io.schemaforge.validate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.model.ColumnDefinition;
import io.schemaforge.model.DatabaseTable;
import io.schemaforge.model.IndexDefinition;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.util.NamingUtils;

/**
 * 定义校验器：在执行任何 DDL 之前校验全部表定义，发现错误立即报错终止启动（不受 fail-fast 控制）。
 * <p>校验项：索引引用不存在的列、同表索引撞名（定义不同却同名）、显式索引名超 30 字符、
 * 同表列名重复、多个实体映射同一张表。</p>
 *
 * @author wuzijian
 */
public class DefinitionValidator {

    /**
     * 校验全部表定义；同定义重复索引（名称、列、唯一性完全相同）去重保留一个。
     *
     * @param tables        表定义列表
     * @param existingTables 库中现有结构映射（表名 → 结构快照，表不存在则无条目）
     */
    public void validate(List<TableDefinition> tables, Map<String, DatabaseTable> existingTables) {
        Map<String, String> tableNameOwners = new HashMap<>(tables.size());
        for (TableDefinition table : tables) {
            String previousOwner = tableNameOwners.put(table.getName(), table.getEntityClassName());
            if (previousOwner != null) {
                throw new SchemaForgeException("表 " + table.getName() + " 被多个实体重复定义："
                        + previousOwner + " 与 " + table.getEntityClassName());
            }
            validateColumns(table);
            validateIndexes(table, existingTables.get(table.getName()));
        }
    }

    /**
     * 校验同表列名不重复
     */
    private void validateColumns(TableDefinition table) {
        Set<String> columnNames = new HashSet<>();
        for (ColumnDefinition column : table.getColumns()) {
            if (!columnNames.add(column.getName())) {
                throw new SchemaForgeException("表 " + table.getName() + "（实体 " + table.getEntityClassName()
                        + "）存在重复列名 " + column.getName());
            }
        }
    }

    /**
     * 校验索引：引用列必须存在于最终表结构（注解列 ∪ 库中已有列）、显式名不超长、同表不撞名
     */
    private void validateIndexes(TableDefinition table, DatabaseTable existing) {
        Set<String> finalColumns = new HashSet<>();
        for (ColumnDefinition column : table.getColumns()) {
            finalColumns.add(column.getName());
        }
        if (existing != null) {
            finalColumns.addAll(existing.getColumnNames());
        }
        Map<String, IndexDefinition> nameRegistry = new HashMap<>();
        List<IndexDefinition> distinctIndexes = new ArrayList<>();
        for (IndexDefinition index : table.getIndexes()) {
            for (String column : index.getColumns()) {
                if (!finalColumns.contains(column)) {
                    throw new SchemaForgeException("表 " + table.getName() + " 的索引 " + index.getName()
                            + " 引用了不存在的列 " + column + "（实体 " + table.getEntityClassName() + "）");
                }
            }
            if (index.isExplicitName() && index.getName().length() > NamingUtils.INDEX_NAME_MAX_LENGTH) {
                throw new SchemaForgeException("表 " + table.getName() + " 的显式索引名 " + index.getName()
                        + " 超过 " + NamingUtils.INDEX_NAME_MAX_LENGTH + " 字符上限（实体 "
                        + table.getEntityClassName() + "）");
            }
            // 撞名按大写比对（自动名哈希段为小写，显式名大小写不敏感）
            String registryKey = NamingUtils.normalizeName(index.getName());
            IndexDefinition registered = nameRegistry.get(registryKey);
            if (registered == null) {
                nameRegistry.put(registryKey, index);
                distinctIndexes.add(index);
            } else if (!registered.sameDefinition(index)) {
                throw new SchemaForgeException("表 " + table.getName() + " 内索引撞名：" + index.getName()
                        + " 被两个定义不同的索引使用（列 " + registered.getColumns() + " 与 " + index.getColumns()
                        + "），请显式指定不同的索引名（实体 " + table.getEntityClassName() + "）");
            }
        }
        table.setIndexes(distinctIndexes);
    }
}