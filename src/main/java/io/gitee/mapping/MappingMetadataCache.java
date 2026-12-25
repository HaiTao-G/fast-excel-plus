package io.gitee.mapping;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 映射元数据缓存
 * <p>
 * 按类和字段缓存解析后的 {@link FieldMappingMeta}，避免导入导出大文件时每行重复反射解析注解与枚举。
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
public final class MappingMetadataCache {

    /**
     * 字段 -> Optional<FieldMappingMeta> 缓存
     */
    private static final Map<Field, Optional<FieldMappingMeta>> FIELD_CACHE = new ConcurrentHashMap<>();

    /**
     * 类 -> 该类所有需要映射转换的字段涉及的 Java 类型集合
     */
    private static final Map<Class<?>, Set<Class<?>>> CLASS_MAPPED_TYPES_CACHE = new ConcurrentHashMap<>();

    private MappingMetadataCache() {
    }

    /**
     * 获取指定字段的映射元数据，若不需要映射则返回 null
     */
    public static FieldMappingMeta getFieldMeta(Field field) {
        if (field == null) {
            return null;
        }
        Optional<FieldMappingMeta> cached = FIELD_CACHE.computeIfAbsent(field, f -> Optional.ofNullable(FieldMappingMeta.parse(f)));
        return cached.orElse(null);
    }

    /**
     * 获取指定实体类中所有需要映射转换的字段所涉及的 Java 类型集合（含父类字段）
     */
    public static Set<Class<?>> getMappedJavaTypes(Class<?> dataClass) {
        if (dataClass == null) {
            return Collections.emptySet();
        }
        return CLASS_MAPPED_TYPES_CACHE.computeIfAbsent(dataClass, MappingMetadataCache::scanMappedJavaTypes);
    }

    private static Set<Class<?>> scanMappedJavaTypes(Class<?> dataClass) {
        Set<Class<?>> types = new LinkedHashSet<>();
        Class<?> current = dataClass;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                FieldMappingMeta meta = getFieldMeta(field);
                if (meta != null) {
                    Class<?> fieldType = field.getType();
                    types.add(fieldType);
                    // 若为基本类型，同时把包装类也加入（导出时 FastExcel 拿到的是装箱后的对象类型）
                    Class<?> wrapper = toWrapperType(fieldType);
                    if (wrapper != fieldType) {
                        types.add(wrapper);
                    }
                }
            }
            current = current.getSuperclass();
        }
        return types.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(types);
    }

    private static Class<?> toWrapperType(Class<?> type) {
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == boolean.class) return Boolean.class;
        if (type == char.class) return Character.class;
        return type;
    }

    /**
     * 清理缓存（主要用于测试）
     */
    public static void clear() {
        FIELD_CACHE.clear();
        CLASS_MAPPED_TYPES_CACHE.clear();
    }
}
