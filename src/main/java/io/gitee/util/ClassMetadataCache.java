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

	@SuppressWarnings("unchecked")
	public static <T> T getOrCompute(String cacheType, Class<?> clazz, Function<Class<?>, T> computer) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.computeIfAbsent(cacheType, k -> new ConcurrentHashMap<>());
		Optional<Object> computed = cache.computeIfAbsent(clazz, c -> Optional.ofNullable(computer.apply(c)));
		return (T) computed.orElse(null);
	}

	public static void clear(String cacheType) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.get(cacheType);
		if (cache != null) {
			cache.clear();
		}
	}

	public static void clearAll() {
		CACHE_REGISTRY.clear();
	}

	public static int getCacheSize(String cacheType) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.get(cacheType);
		return cache != null ? cache.size() : 0;
	}

	public static class CacheType {

		public static final String LIST_EXPAND = "ListExpand";

		public static final String MULTI_SHEET_RELATION = "MultiSheetRelation";

	}

}
