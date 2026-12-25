package io.gitee.mapping;

import java.util.Map;

/**
 * 动态键值映射提供者接口
 * <p>
 * 配合 {@code @ExcelMap(key = "...", provider = XxxProvider.class)} 使用。
 * 在 Spring 环境中会优先从 Spring 容器获取 Bean，非 Spring 环境自动通过无参构造实例化。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public interface ExcelMappingProvider {

    /**
     * 获取指定 key 对应的正向映射表（Java 值 -> Excel 展示标签）
     * <p>
     * 导入时框架会自动根据此 Map 构建反向索引（Excel 标签 -> Java 值）。
     * </p>
     *
     * @param key 注解中指定的映射 key（可能为空字符串）
     * @return 正向映射表
     */
    Map<?, String> getMapping(String key);
}
