package io.schemaforge.scan;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.annotation.AutoColumn;
import io.schemaforge.annotation.AutoIndex;
import io.schemaforge.annotation.AutoTable;
import io.schemaforge.model.ColumnDefinition;
import io.schemaforge.model.IndexDefinition;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.util.NamingUtils;

/**
 * 注解解析器：把 @AutoTable 实体类反射解析为表 / 列 / 索引元模型。
 * <p>跳过 static、transient、@TableField(exist = false)（按注解类名反射识别，不引入 MyBatis-Plus 依赖）
 * 与 @AutoColumn(ignore = true) 的字段。</p>
 *
 * @author wuzijian
 */
public class EntityParser {

    /**
     * String 未设置 length 时的默认长度
     */
    private static final int DEFAULT_VARCHAR_LENGTH = 255;

    /**
     * 枚举未设置 length 时的默认长度（默认按存 name() 设计列类型）
     */
    private static final int DEFAULT_ENUM_VARCHAR_LENGTH = 64;

    /**
     * MyBatis-Plus 字段注解的简单类名（按类名识别，不引入依赖）
     */
    private static final String TABLE_FIELD_ANNOTATION_NAME = "TableField";

    /**
     * 解析实体类为表定义元模型。
     *
     * @param entityClass 带 @AutoTable 的实体类
     * @return 表定义（列、索引、注释均按契约规则解析完成）
     */
    public TableDefinition parse(Class<?> entityClass) {
        AutoTable autoTable = entityClass.getAnnotation(AutoTable.class);
        if (autoTable == null) {
            throw new SchemaForgeException("类 " + entityClass.getName() + " 未标注 @AutoTable，不能解析");
        }
        TableDefinition table = new TableDefinition();
        table.setName(autoTable.name().isEmpty()
                ? NamingUtils.toUpperUnderscore(entityClass.getSimpleName())
                : NamingUtils.normalizeName(autoTable.name()));
        table.setComment(autoTable.comment());
        table.setEntityClassName(entityClass.getName());

        for (Field field : collectFields(entityClass)) {
            AutoColumn autoColumn = field.getAnnotation(AutoColumn.class);
            if (shouldSkip(field, autoColumn)) {
                continue;
            }
            ColumnDefinition column = parseColumn(entityClass, field, autoColumn);
            table.getColumns().add(column);
            if (autoColumn != null && autoColumn.index()) {
                table.getIndexes().add(singleColumnIndex(table.getName(), column.getName()));
            }
        }
        for (AutoIndex autoIndex : entityClass.getAnnotationsByType(AutoIndex.class)) {
            table.getIndexes().add(parseIndex(table.getName(), autoIndex));
        }
        return table;
    }

    /**
     * 收集类及父类（Object 除外）的全部声明字段
     */
    private List<Field> collectFields(Class<?> entityClass) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = entityClass; current != null && current != Object.class;
             current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                fields.add(field);
            }
        }
        return fields;
    }

    /**
     * 判断字段是否跳过：static / transient / 编译器合成字段 / @AutoColumn(ignore = true) / @TableField(exist = false)
     */
    private boolean shouldSkip(Field field, AutoColumn autoColumn) {
        int modifiers = field.getModifiers();
        if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers) || field.isSynthetic()) {
            return true;
        }
        if (autoColumn != null && autoColumn.ignore()) {
            return true;
        }
        return isTableFieldNotExist(field);
    }

    /**
     * 按注解简单类名识别 MyBatis-Plus 的 @TableField(exist = false)，反射读取 exist 属性
     */
    private boolean isTableFieldNotExist(Field field) {
        for (Annotation annotation : field.getAnnotations()) {
            Class<? extends Annotation> annotationType = annotation.annotationType();
            if (!TABLE_FIELD_ANNOTATION_NAME.equals(annotationType.getSimpleName())) {
                continue;
            }
            try {
                Object exist = annotationType.getMethod("exist").invoke(annotation);
                return Boolean.FALSE.equals(exist);
            } catch (ReflectiveOperationException e) {
                throw new SchemaForgeException("读取字段 " + field.getDeclaringClass().getName()
                        + "." + field.getName() + " 的 @TableField.exist 属性失败", e);
            }
        }
        return false;
    }

    /**
     * 解析单个字段为列定义
     */
    private ColumnDefinition parseColumn(Class<?> entityClass, Field field, AutoColumn autoColumn) {
        ColumnDefinition column = new ColumnDefinition();
        column.setName(autoColumn == null || autoColumn.name().isEmpty()
                ? NamingUtils.toUpperUnderscore(field.getName())
                : NamingUtils.normalizeName(autoColumn.name()));
        column.setSqlType(resolveSqlType(entityClass, field, autoColumn));
        boolean primaryKey = autoColumn != null && autoColumn.primaryKey();
        column.setPrimaryKey(primaryKey);
        column.setNotNull(primaryKey || (autoColumn != null && !autoColumn.nullable()));
        if (autoColumn != null) {
            column.setDefaultValue(autoColumn.defaultValue());
            column.setComment(autoColumn.comment());
        }
        return column;
    }

    /**
     * 解析最终 SQL 类型：sqlType 优先于一切映射，其余按契约 6.1 默认映射与 precision / scale 规则；
     * 枚举默认按存 name() 设计为 VARCHAR(64)，length 可覆盖
     */
    private String resolveSqlType(Class<?> entityClass, Field field, AutoColumn autoColumn) {
        if (autoColumn != null && !autoColumn.sqlType().isEmpty()) {
            return autoColumn.sqlType().trim();
        }
        Class<?> type = field.getType();
        if (type == String.class) {
            int length = autoColumn == null || autoColumn.length() <= 0
                    ? DEFAULT_VARCHAR_LENGTH : autoColumn.length();
            return "VARCHAR(" + length + ")";
        }
        if (type.isEnum()) {
            int length = autoColumn == null || autoColumn.length() <= 0
                    ? DEFAULT_ENUM_VARCHAR_LENGTH : autoColumn.length();
            return "VARCHAR(" + length + ")";
        }
        if (type == BigDecimal.class || type == Double.class || type == double.class
                || type == Float.class || type == float.class) {
            return resolveDecimalType(type, autoColumn);
        }
        String mapped = mapFixedType(type);
        if (mapped == null) {
            throw new SchemaForgeException("实体 " + entityClass.getName() + " 字段 " + field.getName()
                    + " 的类型 " + type.getName() + " 无默认 SQL 类型映射，请用 @AutoColumn(sqlType = \"...\") 指定，"
                    + "或用 @AutoColumn(ignore = true) 排除");
        }
        return mapped;
    }

    /**
     * 数值类型精度规则：precision = 0 用类型默认并忽略 scale；precision > 0 时 scale 按字面值生效（含 0）
     */
    private String resolveDecimalType(Class<?> type, AutoColumn autoColumn) {
        if (autoColumn != null && autoColumn.precision() > 0) {
            return "DECIMAL(" + autoColumn.precision() + "," + autoColumn.scale() + ")";
        }
        return type == BigDecimal.class ? "DECIMAL(18,2)" : "DECIMAL(18,4)";
    }

    /**
     * 契约 6.1 固定类型映射，未命中返回 null
     */
    private String mapFixedType(Class<?> type) {
        if (type == Integer.class || type == int.class) {
            return "INTEGER";
        }
        if (type == Long.class || type == long.class) {
            return "NUMBER(19)";
        }
        if (type == Short.class || type == short.class) {
            return "NUMBER(5)";
        }
        if (type == Byte.class || type == byte.class) {
            return "NUMBER(3)";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "NUMBER(1)";
        }
        if (type == Date.class || type == java.sql.Date.class || type == Timestamp.class
                || type == LocalDate.class || type == LocalDateTime.class) {
            return "TIMESTAMP";
        }
        if (type == byte[].class) {
            return "BLOB";
        }
        return null;
    }

    /**
     * 字段单列普通索引：全名 IDX_表名_列名
     */
    private IndexDefinition singleColumnIndex(String tableName, String columnName) {
        List<String> columns = new ArrayList<>(1);
        columns.add(columnName);
        IndexDefinition index = new IndexDefinition();
        index.setName(NamingUtils.generateIndexName(tableName, columns));
        index.setColumns(columns);
        index.setUnique(false);
        index.setExplicitName(false);
        return index;
    }

    /**
     * 解析类上 @AutoIndex：columns 每项归一化，名称显式或自动生成。
     * 不含小写字母的项视为已是大写下划线列名，直接 trim + 大写（MD5SUM / V2FLAG 不变）；
     * 含小写字母的项才走驼峰转换（tenantId → TENANT_ID），避免数字后接大写被误插下划线
     */
    private IndexDefinition parseIndex(String tableName, AutoIndex autoIndex) {
        List<String> columns = new ArrayList<>(autoIndex.columns().length);
        for (String column : autoIndex.columns()) {
            String item = column.trim();
            columns.add(containsLowerCase(item)
                    ? NamingUtils.toUpperUnderscore(item) : NamingUtils.normalizeName(item));
        }
        IndexDefinition index = new IndexDefinition();
        boolean explicit = !autoIndex.name().isEmpty();
        index.setName(explicit
                ? NamingUtils.normalizeName(autoIndex.name())
                : NamingUtils.generateIndexName(tableName, columns));
        index.setColumns(columns);
        index.setUnique(autoIndex.unique());
        index.setExplicitName(explicit);
        return index;
    }

    /**
     * 判断文本是否含小写字母（区分驼峰写法与已大写下划线列名）
     */
    private boolean containsLowerCase(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLowerCase(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}