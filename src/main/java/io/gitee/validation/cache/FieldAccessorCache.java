package io.gitee.validation.cache;

import io.gitee.util.ValidationHelper;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 字段访问器缓存
 * <p>
 * 使用 MethodHandle 替代反射，提升字段访问性能。
 * </p>
 * <p>
 * <b>注意：</b>缓存使用 static ConcurrentHashMap 实现，适用于 DTO 类数量有限的场景。
 * 在热部署或动态类加载场景下，请在适当时机调用 {@link #clearCache()} 避免内存泄漏。
 * </p>
 *
 * @author HaiTao_G
 * @since 2026-01-09
 */
public class FieldAccessorCache {

    private static final Object MISSING = new Object();
    // 按 Class<?> 实例而非类名字符串索引，避免多 ClassLoader 同名类碰撞
    private static final Map<Class<?>, Map<String, Object>> ACCESSOR_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Map<String, Object>> FIELD_CACHE = new ConcurrentHashMap<>();
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    private FieldAccessorCache() {
    }

    /**
     * 获取字段值
     *
     * @param obj       对象
     * @param fieldName 字段名
     * @return 字段值
     */
    public static Object getFieldValue(Object obj, String fieldName) {
        if (obj == null) {
            return null;
        }

        Class<?> clazz = obj.getClass();
        Map<String, Object> classAccessors = ACCESSOR_CACHE.computeIfAbsent(clazz, k -> new ConcurrentHashMap<>());
        Object cached = classAccessors.computeIfAbsent(fieldName, name -> {
            MethodHandle mh = createMethodHandle(clazz, name);
            return mh != null ? mh : MISSING;
        });

        if (cached == MISSING) {
            return null;
        }

        try {
            return ((MethodHandle) cached).invoke(obj);
        } catch (Throwable e) {
            throw new RuntimeException("Failed to get field value: " + fieldName, e);
        }
    }

    /**
     * 获取字段对象
     *
     * @param clazz     类
     * @param fieldName 字段名
     * @return 字段对象
     */
    public static Field getField(Class<?> clazz, String fieldName) {
        if (clazz == null) {
            return null;
        }
        Map<String, Object> classFields = FIELD_CACHE.computeIfAbsent(clazz, k -> new ConcurrentHashMap<>());
        Object cached = classFields.computeIfAbsent(fieldName, name -> {
            Field f = findField(clazz, name);
            return f != null ? f : MISSING;
        });
        return cached == MISSING ? null : (Field) cached;
    }

    /**
     * 创建 MethodHandle
     */
    private static MethodHandle createMethodHandle(Class<?> clazz, String fieldName) {
        Field field = getField(clazz, fieldName);
        if (field == null) {
            return null;
        }

        try {
            field.setAccessible(true);
            return LOOKUP.unreflectGetter(field);
        } catch (IllegalAccessException e) {
            throw new RuntimeException("Failed to create MethodHandle for field: " + fieldName, e);
        }
    }

    /**
     * 查找字段（包括父类）
     */
    private static Field findField(Class<?> clazz, String fieldName) {
        Class<?> currentClass = clazz;
        while (currentClass != null && currentClass != Object.class) {
            try {
                return currentClass.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                currentClass = currentClass.getSuperclass();
            }
        }
        return null;
    }

    /**
     * 检查字段值是否为空
     * <p>
     * 委托到 {@link ValidationHelper#isEmpty(Object)} 统一实现
     * </p>
     *
     * @param value 字段值
     * @return 是否为空
     */
    public static boolean isEmpty(Object value) {
        return ValidationHelper.isEmpty(value);
    }

    /**
     * 检查字段值是否非空
     *
     * @param value 字段值
     * @return 是否非空
     */
    public static boolean isNotEmpty(Object value) {
        return ValidationHelper.isNotEmpty(value);
    }

    /**
     * 清除缓存（用于测试）
     */
    public static void clearCache() {
        ACCESSOR_CACHE.clear();
        FIELD_CACHE.clear();
    }
}
