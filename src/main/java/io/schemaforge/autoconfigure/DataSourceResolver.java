package io.schemaforge.autoconfigure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.BeanNotOfRequiredTypeException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

import io.schemaforge.SchemaForgeException;

/**
 * DataSource 选择器：指定 bean 优先（不存在报错），否则唯一或 @Primary，多个无 @Primary 报错。
 * <p>此类配置错误不受 fail-fast 控制，一律在执行任何 DDL 之前报错终止启动。</p>
 *
 * @author wuzijian
 */
public class DataSourceResolver {

    /**
     * 按契约规则选择目标 DataSource。
     *
     * @param beanFactory 容器 bean 工厂
     * @param beanName    配置的 datasource-bean-name，空 = 自动选择
     * @return 目标 DataSource
     */
    public DataSource resolve(ConfigurableListableBeanFactory beanFactory, String beanName) {
        if (beanName != null && !beanName.trim().isEmpty()) {
            String name = beanName.trim();
            if (!beanFactory.containsBean(name)) {
                throw new SchemaForgeException("schemaforge.datasource-bean-name 指定的 DataSource bean '"
                        + name + "' 不存在，请检查配置");
            }
            try {
                return beanFactory.getBean(name, DataSource.class);
            } catch (BeanNotOfRequiredTypeException e) {
                throw new SchemaForgeException("schemaforge.datasource-bean-name 指定的 bean '" + name
                        + "' 类型不是 javax.sql.DataSource（实际类型 " + e.getActualType().getName()
                        + "），请检查配置", e);
            }
        }
        Map<String, DataSource> candidates = beanFactory.getBeansOfType(DataSource.class);
        if (candidates.isEmpty()) {
            throw new SchemaForgeException("容器中没有 DataSource，SchemaForge 无法工作，请配置数据源");
        }
        if (candidates.size() == 1) {
            return candidates.values().iterator().next();
        }
        List<String> primaryNames = findPrimaryNames(beanFactory, candidates);
        if (primaryNames.size() == 1) {
            return candidates.get(primaryNames.get(0));
        }
        if (primaryNames.isEmpty()) {
            throw new SchemaForgeException("容器中有多个 DataSource " + candidates.keySet()
                    + " 且无 @Primary 标注，请配置 schemaforge.datasource-bean-name 显式指定");
        }
        throw new SchemaForgeException("容器中有多个 @Primary DataSource " + primaryNames
                + "，请配置 schemaforge.datasource-bean-name 显式指定");
    }

    /**
     * 找出候选中标注 @Primary 的 bean 名（手工注册的单例无 BeanDefinition，视为非 Primary）
     */
    private List<String> findPrimaryNames(ConfigurableListableBeanFactory beanFactory,
                                          Map<String, DataSource> candidates) {
        List<String> primaryNames = new ArrayList<>();
        for (String name : candidates.keySet()) {
            try {
                if (beanFactory.getBeanDefinition(name).isPrimary()) {
                    primaryNames.add(name);
                }
            } catch (NoSuchBeanDefinitionException e) {
                // 手工 registerSingleton 的 bean 没有 BeanDefinition，不可能带 @Primary
            }
        }
        return primaryNames;
    }
}