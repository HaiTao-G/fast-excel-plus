package io.gitee.annotation;

import io.gitee.enums.UnmatchedStrategy;
import io.gitee.mapping.ExcelMappingProvider;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Collections;
import java.util.Map;

/**
 * Excel Map 键值转换注解
 * <p>
 * 支持三种映射模式：
 * <ol>
 *     <li>静态内联键值对：{@code @ExcelMap({"1=启用", "0=禁用"})}</li>
 *     <li>运行时动态 Map：{@code @ExcelMap(key = "deptMap")}，配合编程式 {@code .mapping("deptMap", map)} 或 {@code ExcelMappingContext.put("deptMap", map)}</li>
 *     <li>自定义提供者：{@code @ExcelMap(key = "dept", provider = DeptMappingProvider.class)}</li>
 * </ol>
 * 无需手动指定 {@code converter}（使用本库引擎时自动生效；若直调原生 FastExcel，可配合 {@code @ExcelProperty(converter = ExcelMappingConverter.class)} 使用）。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExcelMap {

    /**
     * 静态键值对定义，每项格式为 "key=label"（可通过 {@link #kvSeparator()} 自定义分隔符）
     * <p>
     * 例如：{@code {"1=启用", "0=禁用"}}
     * </p>
     *
     * @return 静态键值对数组
     */
    String[] value() default {};

    /**
     * 静态键值对的键值分隔符，默认为 "="
     *
     * @return 键值分隔符
     */
    String kvSeparator() default "=";

    /**
     * 运行时动态 Map 的命名空间 key
     * <p>
     * 配合 {@code ExportConfig.addMapping} / {@code ImportConfig.addMapping} / {@code FastExcelPlus...mapping(key, map)}
     * 或 {@code ExcelMappingContext.put(key, map)} 使用。
     * </p>
     *
     * @return 映射 key
     */
    String key() default "";

    /**
     * 动态映射提供者类
     * <p>
     * 在 Spring 环境中优先从容器获取 Bean，非 Spring 环境通过无参构造实例化。
     * </p>
     *
     * @return 映射提供者类
     */
    Class<? extends ExcelMappingProvider> provider() default NoneMappingProvider.class;

    /**
     * 多值分隔符，默认逗号
     *
     * @return 分隔符
     */
    String separator() default ",";

    /**
     * 未匹配到映射项时的处理策略，默认保留原值
     *
     * @return 未匹配策略
     */
    UnmatchedStrategy onUnmatched() default UnmatchedStrategy.KEEP_ORIGINAL;

    /**
     * 当 {@link #onUnmatched()} 为 {@link UnmatchedStrategy#DEFAULT_VALUE} 时使用的默认值
     *
     * @return 默认值
     */
    String defaultValue() default "";

    /**
     * 占位 Provider，表示未显式指定自定义提供者
     */
    final class NoneMappingProvider implements ExcelMappingProvider {
        @Override
        public Map<?, String> getMapping(String key) {
            return Collections.emptyMap();
        }
    }
}
