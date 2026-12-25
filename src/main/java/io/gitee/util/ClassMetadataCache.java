package io.gitee.util;

import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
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

	/**
	 * Cache for different types of metadata
	 * Key: Cache type name (e.g., "DynamicHeader", "ListExpand")
	 * Value: Map of Class -> Metadata
	 */
	private static final Map<String, Map<Class<?>, Optional<Object>>> CACHE_REGISTRY = new ConcurrentHashMap<>();

	/**
	 * Cache statistics
	 */
	private static final Map<String, CacheStats> STATS_REGISTRY = new ConcurrentHashMap<>();

	/**
	 * Get or compute metadata from cache
	 *
	 * @param cacheType  Cache type identifier
	 * @param clazz      Class to analyze
	 * @param computer   Function to compute metadata if not cached
	 * @param <T>        Metadata type
	 * @return Cached or computed metadata
	 */
	@SuppressWarnings("unchecked")
	public static <T> T getOrCompute(String cacheType, Class<?> clazz, Function<Class<?>, T> computer) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.computeIfAbsent(cacheType, k -> new ConcurrentHashMap<>());
		CacheStats stats = STATS_REGISTRY.computeIfAbsent(cacheType, k -> new CacheStats());

		Optional<Object> cached = cache.get(clazz);
		if (cached != null) {
			stats.recordHit();
			log.trace("Cache hit for {}: {}", cacheType, clazz.getName());
			return (T) cached.orElse(null);
		}

		Optional<Object> computed = cache.computeIfAbsent(clazz, c -> {
			stats.recordMiss();
			log.debug("Cache miss for {}: {}, computing metadata...", cacheType, c.getName());
			return Optional.ofNullable(computer.apply(c));
		});
		return (T) computed.orElse(null);
	}

	/**
	 * Clear cache for specific type
	 *
	 * @param cacheType Cache type to clear
	 */
	public static void clear(String cacheType) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.get(cacheType);
		if (cache != null) {
			int size = cache.size();
			cache.clear();
			log.info("Cleared cache for {}: {} entries removed", cacheType, size);
		}
	}

	/**
	 * Clear all caches
	 */
	public static void clearAll() {
		int totalEntries = CACHE_REGISTRY.values().stream().mapToInt(Map::size).sum();
		CACHE_REGISTRY.clear();
		STATS_REGISTRY.clear();
		log.info("Cleared all caches: {} entries removed", totalEntries);
	}

	/**
	 * Get cache statistics
	 *
	 * @param cacheType Cache type
	 * @return Cache statistics
	 */
	public static CacheStats getStats(String cacheType) {
		return STATS_REGISTRY.getOrDefault(cacheType, new CacheStats());
	}

	/**
	 * Get cache size for specific type
	 *
	 * @param cacheType Cache type
	 * @return Number of cached entries
	 */
	public static int getCacheSize(String cacheType) {
		Map<Class<?>, Optional<Object>> cache = CACHE_REGISTRY.get(cacheType);
		return cache != null ? cache.size() : 0;
	}

	/**
	 * Print cache statistics
	 */
	public static void printStats() {
		log.info("=== Cache Statistics ===");
		STATS_REGISTRY.forEach((type, stats) -> {
			int size = getCacheSize(type);
			String hitRate = String.format("%.2f", stats.getHitRate() * 100);
			log.info("{}: size={}, hits={}, misses={}, hit_rate={}%", type, size, stats.getHits(), stats.getMisses(),
					hitRate);
		});
	}

	/**
	 * Cache statistics
	 */
	public static class CacheStats {

		private final LongAdder hits = new LongAdder();

		private final LongAdder misses = new LongAdder();

		void recordHit() {
			hits.increment();
		}

		void recordMiss() {
			misses.increment();
		}

		public long getHits() {
			return hits.sum();
		}

		public long getMisses() {
			return misses.sum();
		}

		public double getHitRate() {
			long h = hits.sum();
			long total = h + misses.sum();
			return total == 0 ? 0.0 : (double) h / total;
		}

	}

	/**
	 * Cache type constants
	 */
	public static class CacheType {

		public static final String DYNAMIC_HEADER = "DynamicHeader";

		public static final String LIST_EXPAND = "ListExpand";

		public static final String MULTI_SHEET_RELATION = "MultiSheetRelation";

		public static final String FLATTEN_LIST = "FlattenList";

		public static final String FLATTEN_FIELD = "FlattenField";

	}

}
