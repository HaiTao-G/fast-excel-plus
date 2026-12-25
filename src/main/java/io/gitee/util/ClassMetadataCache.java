package io.gitee.util;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Class Metadata Cache
 * <p>
 * Provides caching for class metadata to improve performance by avoiding repeated reflection analysis.
 * Thread-safe implementation using ConcurrentHashMap.
 * </p>
 *
 * @author HaiTao_G
 * @since 2025-11-19
 */
@Slf4j
public class ClassMetadataCache {

	private static final Map<String, Map<Class<?>, Optional<Object>>> CACHE_REGISTRY = new ConcurrentHashMap<>();

	/**
	 * 获取指定缓存命名空间下某个类的解析元数据；若未命中则调用 {@code computer} 计算并缓存
	 */
	@SuppressWarnings("unchecked")
	public static <T> T getOrCompute(String cacheType, Class<?> clazz, Function<Class<?>, T> computer) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.computeIfAbsent(cacheType, k -> new ConcurrentHashMap<>());
		Optional<Object> computed = cache.computeIfAbsent(clazz, c -> Optional.ofNullable(computer.apply(c)));
		return (T) computed.orElse(null);
	}

	/**
	 * 清空指定命名空间的类元数据缓存
	 */
	public static void clear(String cacheType) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.get(cacheType);
		if (cache != null) {
			cache.clear();
		}
	}

	/**
	 * 清空全部命名空间的类元数据缓存
	 */
	public static void clearAll() {
		CACHE_REGISTRY.clear();
	}

	/**
	 * 获取指定命名空间当前已缓存的类数量
	 */
	public static int getCacheSize(String cacheType) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.get(cacheType);
		return cache != null ? cache.size() : 0;
	}

	/**
	 * 内置类元数据缓存命名空间常量
	 */
	public static class CacheType {

		/**
		 * {@code @FlattenList} 列表展开结构元数据缓存
		 */
		public static final String LIST_EXPAND = "ListExpand";

		/**
		 * {@code @RelatedSheet} 多表关联元数据缓存
		 */
		public static final String MULTI_SHEET_RELATION = "MultiSheetRelation";

	}

}
