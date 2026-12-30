package io.schemaforge.scan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import io.schemaforge.SchemaForgeException;
import io.schemaforge.annotation.AutoTable;

/**
 * 实体扫描器：扫描 base-packages 下带 {@code @AutoTable} 的实体类。
 *
 * @author wuzijian
 */
public class EntityScanner {

    /**
     * 扫描指定包集合下的 @AutoTable 实体类，按类名排序保证确定性。
     *
     * @param basePackages 扫描包列表
     * @return 实体类列表（去重、按类全限定名字典序）
     */
    public List<Class<?>> scan(List<String> basePackages) {
        ClassPathScanningCandidateComponentProvider provider =
                new ClassPathScanningCandidateComponentProvider(false);
        provider.addIncludeFilter(new AnnotationTypeFilter(AutoTable.class));
        Set<Class<?>> classes = new LinkedHashSet<>();
        for (String basePackage : basePackages) {
            for (BeanDefinition candidate : provider.findCandidateComponents(basePackage)) {
                classes.add(loadClass(candidate.getBeanClassName()));
            }
        }
        List<Class<?>> result = new ArrayList<>(classes);
        result.sort(Comparator.comparing(Class::getName));
        return result;
    }

    /**
     * 加载扫描到的类，失败时给出明确错误
     */
    private Class<?> loadClass(String className) {
        try {
            return Class.forName(className);
        } catch (ClassNotFoundException e) {
            throw new SchemaForgeException("扫描到的实体类无法加载：" + className, e);
        }
    }
}