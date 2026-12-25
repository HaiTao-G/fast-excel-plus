package io.gitee.mapping;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationContext;

import java.util.*;

/**
 * Excel 运行时动态映射上下文
 * <p>
 * 支持两种使用方式：
 * <ol>
 *     <li>编程式：通过 {@code FastExcelPlus.export(...).mapping("deptMap", map)} 自动压栈并在结束时释放</li>
 *     <li>Spring MVC 注解式：在 Controller 方法内调用 {@code ExcelMappingContext.put("deptMap", map)}，
 *         由框架拦截器在导出/导入完成后自动清理，防止线程复用导致内存泄漏</li>
 * </ol>
 * </p>
 *
 * @author HaiTao_G
 * @since 2.2.0
 */
@Slf4j
public final class ExcelMappingContext {

    /**
     * 栈式作用域：支持引擎内部 pushScope/popScope 与外部手动 put 共存且互不覆盖
     */
    private static final ThreadLocal<Deque<Map<Object, BiMapping>>> SCOPE_STACK = new ThreadLocal<>();

    /**
     * 用户在当前线程手动放入的映射（如 Spring MVC Controller 中调用 put）
     */
    private static final ThreadLocal<Map<String, BiMapping>> MANUAL_MAPPINGS = new ThreadLocal<>();

    /**
     * 可选的 Spring ApplicationContext（由自动配置注入，用于解析 ExcelMappingProvider Bean）
     */
    private static volatile ApplicationContext applicationContext;

    private ExcelMappingContext() {
    }

    /**
     * 设置 Spring ApplicationContext（由自动配置调用）
     */
    public static void setApplicationContext(ApplicationContext context) {
        applicationContext = context;
    }

    /**
     * 在当前线程注册一个动态映射表（常用于 @ExportExcel / @ImportExcel 注解场景）
     *
     * @param key     映射命名空间，与 {@code @ExcelMap(key = "...")} 对应
     * @param mapping 正向映射表（Java 值 -> Excel 标签）
     */
    public static void put(String key, Map<?, String> mapping) {
        if (key == null || key.isEmpty() || mapping == null) {
            return;
        }
        Map<String, BiMapping> map = MANUAL_MAPPINGS.get();
        if (map == null) {
            map = new HashMap<>();
            MANUAL_MAPPINGS.set(map);
        }
        map.put(key, BiMapping.fromMap(mapping));
    }

    /**
     * 批量注册动态映射表到当前线程
     */
    public static void putAll(Map<String, Map<?, String>> mappings) {
        if (mappings == null || mappings.isEmpty()) {
            return;
        }
        mappings.forEach(ExcelMappingContext::put);
    }

    /**
     * 压入一个作用域（由导出/导入引擎内部调用，务必配合 {@link #popScope()} 在 finally 中使用）
     */
    public static void pushScope(Map<String, Map<?, String>> mappings) {
        Deque<Map<Object, BiMapping>> stack = SCOPE_STACK.get();
        if (stack == null) {
            stack = new ArrayDeque<>();
            SCOPE_STACK.set(stack);
        }
        int capacity = (mappings == null || mappings.isEmpty()) ? 4 : mappings.size() * 2;
        Map<Object, BiMapping> scopeMap = new HashMap<>(capacity);
        if (mappings != null) {
            for (Map.Entry<String, Map<?, String>> entry : mappings.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    scopeMap.put(entry.getKey(), BiMapping.fromMap(entry.getValue()));
                }
            }
        }
        stack.push(scopeMap);
    }

    /**
     * 弹出最近压入的作用域
     */
    public static void popScope() {
        Deque<Map<Object, BiMapping>> stack = SCOPE_STACK.get();
        if (stack == null) {
            return;
        }
        if (!stack.isEmpty()) {
            stack.pop();
        }
        if (stack.isEmpty()) {
            SCOPE_STACK.remove();
        }
    }

    /**
     * 按 key 查找当前生效的双向映射（优先从最近的作用域查找，再查找手动 put 的映射）
     */
    public static BiMapping get(String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        Deque<Map<Object, BiMapping>> stack = SCOPE_STACK.get();
        if (stack != null) {
            for (Map<Object, BiMapping> scope : stack) {
                BiMapping found = scope.get(key);
                if (found != null) {
                    return found;
                }
            }
        }
        Map<String, BiMapping> manual = MANUAL_MAPPINGS.get();
        if (manual != null) {
            return manual.get(key);
        }
        return null;
    }

    /**
     * 清理当前线程手动注册的映射与全部作用域
     */
    public static void clear() {
        MANUAL_MAPPINGS.remove();
        SCOPE_STACK.remove();
    }

    /**
     * 通过 Provider 类获取双向映射（在当前导出/导入作用域内按 (providerClass, key) 缓存，避免每行重复调用）
     */
    public static BiMapping resolveFromProvider(Class<? extends ExcelMappingProvider> providerClass, String key) {
        if (providerClass == null) {
            return null;
        }
        ProviderCacheKey cacheKey = new ProviderCacheKey(providerClass, key != null ? key : "");
        Deque<Map<Object, BiMapping>> stack = SCOPE_STACK.get();
        Map<Object, BiMapping> activeScope = (stack != null && !stack.isEmpty()) ? stack.peek() : null;
        if (activeScope != null && activeScope.containsKey(cacheKey)) {
            BiMapping cached = activeScope.get(cacheKey);
            return cached == BiMapping.EMPTY ? null : cached;
        }

        ExcelMappingProvider provider = null;
        ApplicationContext ctx = applicationContext;
        if (ctx != null) {
            try {
                provider = ctx.getBean(providerClass);
            } catch (Exception ignored) {
                // 非 Spring Bean，降级为直接实例化
            }
        }
        if (provider == null) {
            try {
                provider = BeanUtils.instantiateClass(providerClass);
            } catch (Exception e) {
                log.warn("实例化 ExcelMappingProvider 失败: {}", providerClass.getName(), e);
                return null;
            }
        }
        Map<?, String> rawMap = provider.getMapping(key);
        BiMapping resolved = rawMap != null ? BiMapping.fromMap(rawMap) : null;
        if (activeScope != null) {
            activeScope.put(cacheKey, resolved != null ? resolved : BiMapping.EMPTY);
        }
        return resolved;
    }

    private static final class ProviderCacheKey {
        private final Class<?> providerClass;
        private final String key;

        private ProviderCacheKey(Class<?> providerClass, String key) {
            this.providerClass = providerClass;
            this.key = key;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ProviderCacheKey)) return false;
            ProviderCacheKey that = (ProviderCacheKey) o;
            return providerClass == that.providerClass && Objects.equals(key, that.key);
        }

        @Override
        public int hashCode() {
            return Objects.hash(providerClass, key);
        }
    }
}
