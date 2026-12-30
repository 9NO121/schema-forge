package io.schemaforge.autoconfigure;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.config.SchemaForgeProperties;
import io.schemaforge.ddl.DdlAction;
import io.schemaforge.ddl.DdlExecutor;
import io.schemaforge.diff.SchemaDiffer;
import io.schemaforge.model.DatabaseTable;
import io.schemaforge.model.TableDefinition;
import io.schemaforge.scan.EntityParser;
import io.schemaforge.scan.EntityScanner;
import io.schemaforge.schema.DatabaseSchemaReader;
import io.schemaforge.validate.DefinitionValidator;

/**
 * 启动执行入口：容器就绪后扫描 → 解析 → 读库 → 定义校验（先于任何 DDL）→ 差分 → 按契约顺序执行。
 *
 * @author wuzijian
 */
public class SchemaForgeRunner implements ApplicationRunner {

    /**
     * 契约约定 logger 名 io.schemaforge
     */
    private static final Logger LOGGER = LoggerFactory.getLogger("io.schemaforge");

    /**
     * 日志统一前缀
     */
    private static final String LOG_PREFIX = "[schema-forge] ";

    /**
     * 配置项
     */
    private final SchemaForgeProperties properties;

    /**
     * 容器 bean 工厂（用于 DataSource 选择与启动类包定位）
     */
    private final ConfigurableListableBeanFactory beanFactory;

    /**
     * 构造启动执行入口
     *
     * @param properties  配置项
     * @param beanFactory 容器 bean 工厂
     */
    public SchemaForgeRunner(SchemaForgeProperties properties, BeanFactory beanFactory) {
        this.properties = properties;
        this.beanFactory = (ConfigurableListableBeanFactory) beanFactory;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            return;
        }
        List<Class<?>> entityClasses = new EntityScanner().scan(resolveBasePackages());
        LOGGER.info(LOG_PREFIX + "扫描到 " + entityClasses.size() + " 个 @AutoTable 实体");
        if (entityClasses.isEmpty()) {
            return;
        }
        DataSource dataSource = new DataSourceResolver().resolve(beanFactory, properties.getDatasourceBeanName());

        EntityParser parser = new EntityParser();
        List<TableDefinition> tables = new ArrayList<>(entityClasses.size());
        for (Class<?> entityClass : entityClasses) {
            tables.add(parser.parse(entityClass));
        }
        // 执行顺序写死：表名字典序逐表处理
        tables.sort((left, right) -> left.getName().compareTo(right.getName()));

        Map<String, DatabaseTable> existingTables = readExistingTables(dataSource, tables);
        // 定义校验先行：任何 DDL 之前报错终止，不受 fail-fast 控制
        new DefinitionValidator().validate(tables, existingTables);

        SchemaDiffer differ = new SchemaDiffer();
        List<DdlAction> actions = new ArrayList<>();
        for (TableDefinition table : tables) {
            actions.addAll(differ.diff(table, existingTables.get(table.getName())));
        }
        new DdlExecutor().execute(actions, dataSource, properties.isDryRun(), properties.isFailFast());
    }

    /**
     * 解析扫描包：配置了 base-packages 用配置，否则取启动类所在包（Boot @AutoConfigurationPackage 注册）
     */
    private List<String> resolveBasePackages() {
        List<String> configured = new ArrayList<>();
        for (String basePackage : properties.getBasePackages()) {
            if (basePackage != null && !basePackage.trim().isEmpty()) {
                configured.add(basePackage.trim());
            }
        }
        if (!configured.isEmpty()) {
            return configured;
        }
        if (!AutoConfigurationPackages.has(beanFactory)) {
            throw new SchemaForgeException("无法确定扫描包：未配置 schemaforge.base-packages，"
                    + "且容器中没有启动类包信息（@SpringBootApplication 所在包）");
        }
        return AutoConfigurationPackages.get(beanFactory);
    }

    /**
     * 读取全部涉及表的现有结构快照（只读，先于任何 DDL）
     */
    private Map<String, DatabaseTable> readExistingTables(DataSource dataSource, List<TableDefinition> tables) {
        DatabaseSchemaReader reader = new DatabaseSchemaReader();
        Map<String, DatabaseTable> existingTables = new HashMap<>(tables.size());
        try (Connection connection = dataSource.getConnection()) {
            for (TableDefinition table : tables) {
                DatabaseTable existing = reader.read(connection, table.getName());
                if (existing != null) {
                    existingTables.put(table.getName(), existing);
                }
            }
        } catch (SQLException e) {
            throw new SchemaForgeException("读取库中现有表结构失败：" + e.getMessage(), e);
        }
        return existingTables;
    }
}