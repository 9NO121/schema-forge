package io.schemaforge.diff;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.schemaforge.ddl.DdlAction;
import io.schemaforge.ddl.DdlGenerator;
import io.schemaforge.model.ColumnDefinition;
import io.schemaforge.model.DatabaseTable;
import io.schemaforge.model.IndexDefinition;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.util.NamingUtils;

/**
 * 差分器：比对注解定义与库中现有结构，产出只增不删的 DDL 动作序列。
 * <p>表内顺序写死：建表 → 加列（列名字典序）→ 建索引（索引名字典序）→ 注释（先表后列、列名字典序）。
 * 已有列不改（注释除外）；索引比对只按名；新建对象的注释统一在注释阶段。</p>
 *
 * @author wuzijian
 */
public class SchemaDiffer {

    /**
     * 计算单张表的差异动作。
     *
     * @param definition 注解表定义
     * @param existing   库中现有结构，表不存在传 null
     * @return 按契约顺序排列的 DDL 动作列表，无差异返回空列表
     */
    public List<DdlAction> diff(TableDefinition definition, DatabaseTable existing) {
        List<DdlAction> actions = new ArrayList<>();
        boolean newTable = existing == null;
        if (newTable) {
            String sql = DdlGenerator.createTable(definition);
            actions.add(new DdlAction(DdlAction.Kind.CREATE_TABLE, sql,
                    "表 " + definition.getName() + " 不存在 -> " + sql, definition.getName()));
        } else {
            appendMissingColumns(definition, existing, actions);
        }
        appendMissingIndexes(definition, existing, actions);
        appendComments(definition, existing, newTable, actions);
        return actions;
    }

    /**
     * 缺列加列：按列名字典序，已有列不改类型 / 长度 / 可空性 / 默认值
     */
    private void appendMissingColumns(TableDefinition definition, DatabaseTable existing, List<DdlAction> actions) {
        for (ColumnDefinition column : DdlGenerator.sortedColumns(definition.getColumns())) {
            if (!existing.getColumnNames().contains(column.getName())) {
                String sql = DdlGenerator.addColumn(definition.getName(), column);
                actions.add(new DdlAction(DdlAction.Kind.ADD_COLUMN, sql, sql, definition.getName()));
            }
        }
    }

    /**
     * 缺索引建索引：只按索引名比对，库里已有同名索引跳过（不核对列、不修改、不删除），按索引名字典序
     */
    private void appendMissingIndexes(TableDefinition definition, DatabaseTable existing, List<DdlAction> actions) {
        List<IndexDefinition> sortedIndexes = new ArrayList<>(definition.getIndexes());
        sortedIndexes.sort((left, right) -> NamingUtils.normalizeName(left.getName())
                .compareTo(NamingUtils.normalizeName(right.getName())));
        for (IndexDefinition index : sortedIndexes) {
            // 名称按大写比对：自动名哈希段为小写十六进制，库里标识符统一大写
            if (existing != null
                    && existing.getIndexNames().contains(NamingUtils.normalizeName(index.getName()))) {
                continue;
            }
            String sql = DdlGenerator.createIndex(definition.getName(), index);
            actions.add(new DdlAction(DdlAction.Kind.CREATE_INDEX, sql, sql, definition.getName()));
        }
    }

    /**
     * 注释阶段：先表注释后列注释（列名字典序）；注解不写 comment（空）不管库里原注释；
     * 新建表 / 新建列的注释也统一在本阶段写入
     */
    private void appendComments(TableDefinition definition, DatabaseTable existing, boolean newTable,
                                List<DdlAction> actions) {
        if (!definition.getComment().isEmpty()
                && (newTable || !Objects.equals(definition.getComment(), existing.getTableComment()))) {
            String sql = DdlGenerator.tableComment(definition.getName(), definition.getComment());
            actions.add(new DdlAction(DdlAction.Kind.COMMENT, sql, sql, definition.getName()));
        }
        for (ColumnDefinition column : DdlGenerator.sortedColumns(definition.getColumns())) {
            if (column.getComment().isEmpty()) {
                continue;
            }
            boolean newColumn = newTable || !existing.getColumnNames().contains(column.getName());
            String existingComment = newTable ? null : existing.getColumnComments().get(column.getName());
            if (newColumn || !Objects.equals(column.getComment(), existingComment)) {
                String sql = DdlGenerator.columnComment(definition.getName(), column.getName(), column.getComment());
                actions.add(new DdlAction(DdlAction.Kind.COMMENT, sql, sql, definition.getName()));
            }
        }
    }
}