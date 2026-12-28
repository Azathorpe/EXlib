package com.azathorpe.game.opengl;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 共享几何体缓存：相同 key 只创建一次 {@link Geometry}，由缓存统一释放
 */
public final class GeometryCache {
    private static final Map<String, Geometry> CACHE = new HashMap<>();

    private GeometryCache() {
    }

    /**
     * 获取或创建共享几何体
     *
     * @param key     缓存键
     * @param factory 不存在时的创建逻辑
     * @return 共享几何体
     */
    public static synchronized Geometry getOrCreate(String key, Supplier<Geometry> factory) {
        String resourceKey = "geometry:" + key;
        Geometry geometry = CACHE.computeIfAbsent(key, k -> {
            Geometry created = factory.get();
            created.setResourceKey(resourceKey);
            return created;
        });
        ResourceManager.register(resourceKey,
                () -> {
                    Geometry removed = CACHE.remove(key);
                    if (removed != null)
                        removed.dispose();
                },
                null);
        return geometry;
    }

    public static synchronized boolean contains(String key) {
        return CACHE.containsKey(key);
    }

    /**
     * 释放全部缓存的几何体（程序退出时调用）
     */
    public static synchronized void disposeAll() {
        for (Geometry geometry : CACHE.values())
            geometry.dispose();
        CACHE.clear();
        ResourceManager.forgetPrefix("geometry:");
    }
}
