package io.gitee.service;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Excel 数据验证动态下拉选项提供者接口
 * <p>
 * 配合 {@code @ExcelValidation(type = ValidationType.LIST, optionsProvider = XxxProvider.class)} 使用，
 * 用于根据当前语种（{@link Locale}）、数据库、缓存或租户上下文动态提供下拉列表选项。
 * </p>
 * <p>
 * 在 Spring 环境中会优先从 Spring 容器获取 Bean，非 Spring 环境自动通过无参构造实例化。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.7.0
 */
@FunctionalInterface
public interface ValidationOptionsProvider {

    /**
     * 获取当前字段对应的下拉选项列表
     *
     * @param key    {@code @ExcelValidation(optionsKey = "...")} 指定的键；未指定时默认传入字段名
     * @param field  标注 {@code @ExcelValidation} 的实体类字段
     * @param locale 当前导出语种（优先取编程式配置的 locale，其次取 Spring LocaleContextHolder，最后回退系统默认 Locale）
     * @return 下拉选项列表（按展示顺序）
     */
    List<String> getOptions(String key, Field field, Locale locale);

    /**
     * 默认占位实现（表示未配置自定义选项提供者）
     */
    final class NoneOptionsProvider implements ValidationOptionsProvider {
        @Override
        public List<String> getOptions(String key, Field field, Locale locale) {
            return Collections.emptyList();
        }
    }
}
