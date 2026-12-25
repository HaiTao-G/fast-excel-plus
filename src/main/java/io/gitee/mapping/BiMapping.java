package io.gitee.mapping;

import java.util.*;

/**
 * 不可变双向映射表（Java 值 {@code <->} Excel 展示标签）
 * <p>
 * 内部同时维护原始值索引与字符串归一化索引，兼容 {@code Integer(1)} 与 {@code "1"} 等跨类型匹配场景。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public final class BiMapping {

    public static final BiMapping EMPTY = new BiMapping(
            Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap());

    private final Map<Object, String> valueToLabel;
    private final Map<String, String> stringValueToLabel;
    private final Map<String, Object> labelToValue;

    private BiMapping(Map<Object, String> valueToLabel,
                      Map<String, String> stringValueToLabel,
                      Map<String, Object> labelToValue) {
        this.valueToLabel = valueToLabel;
        this.stringValueToLabel = stringValueToLabel;
        this.labelToValue = labelToValue;
    }

    /**
     * 从正向映射表（Java 值 -> Excel 标签）构建双向映射
     */
    public static BiMapping fromMap(Map<?, String> forwardMap) {
        if (forwardMap == null || forwardMap.isEmpty()) {
            return EMPTY;
        }
        Map<Object, String> v2l = new LinkedHashMap<>(forwardMap.size() * 2);
        Map<String, String> sv2l = new LinkedHashMap<>(forwardMap.size() * 2);
        Map<String, Object> l2v = new LinkedHashMap<>(forwardMap.size() * 2);

        for (Map.Entry<?, String> entry : forwardMap.entrySet()) {
            Object key = entry.getKey();
            String label = entry.getValue();
            if (key == null || label == null) {
                continue;
            }
            String trimmedLabel = label.trim();
            v2l.put(key, label);
            sv2l.put(normalizeKey(key), label);
            l2v.putIfAbsent(trimmedLabel, key);
        }
        return new BiMapping(
                Collections.unmodifiableMap(v2l),
                Collections.unmodifiableMap(sv2l),
                Collections.unmodifiableMap(l2v)
        );
    }

    /**
     * 导出时：根据 Java 值获取 Excel 展示标签
     *
     * @return 匹配到的标签，未匹配返回 null
     */
    public String getLabel(Object value) {
        if (value == null) {
            return null;
        }
        String label = valueToLabel.get(value);
        if (label != null) {
            return label;
        }
        label = stringValueToLabel.get(normalizeKey(value));
        if (label != null) {
            return label;
        }
        // 兼容 Boolean 字段配置 "1=启用"/"0=禁用" 等常见静态映射
        if (value instanceof Boolean) {
            return stringValueToLabel.get((Boolean) value ? "1" : "0");
        }
        return null;
    }

    /**
     * 导入时：根据 Excel 展示标签反查 Java 值
     *
     * @return 匹配到的值，未匹配返回 null
     */
    public Object getValue(String label) {
        if (label == null) {
            return null;
        }
        return labelToValue.get(label.trim());
    }

    /**
     * 获取所有合法展示标签（用于错误提示）
     */
    public Collection<String> getAllLabels() {
        return labelToValue.keySet();
    }

    /**
     * 判断当前双向映射表是否为空
     */
    public boolean isEmpty() {
        return valueToLabel.isEmpty();
    }

    private static String normalizeKey(Object key) {
        if (key instanceof Enum<?>) {
            return ((Enum<?>) key).name();
        }
        return String.valueOf(key).trim();
    }
}
