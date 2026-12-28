package com.azathorpe.game.opengl;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 共享资源生命周期管理器
 * <p>
 * 按场景对共享几何体/Program/纹理做引用计数；引用归零后延迟若干帧卸载，
 * 期间若有新场景重新引用则取消卸载。支持手动触发热重载（着色器/纹理）。
 */
public final class ResourceManager {
    private static final class ResourceEntry {
        final String key;
        Runnable disposer;
        Runnable reloader;
        int refCount;
        int unloadAtFrame = -1;

        ResourceEntry(String key, Runnable disposer, Runnable reloader) {
            this.key = key;
            this.disposer = disposer;
            this.reloader = reloader;
        }
    }

    private static final Map<String, ResourceEntry> ENTRIES = new LinkedHashMap<>();
    private static int currentFrame = 0;
    private static int unloadDelayFrames = 120;

    private ResourceManager() {
    }

    /**
     * 注册或更新共享资源的释放/重载回调
     */
    public static synchronized void register(String key, Runnable disposer, Runnable reloader) {
        if (key == null)
            return;
        ResourceEntry entry = ENTRIES.get(key);
        if (entry == null) {
            ENTRIES.put(key, new ResourceEntry(key, disposer, reloader));
        } else {
            entry.disposer = disposer;
            entry.reloader = reloader;
        }
    }

    /**
     * 场景首次引用资源时调用
     */
    public static synchronized void acquire(Set<String> ownerKeys, String key) {
        if (key == null || ownerKeys.contains(key))
            return;
        ResourceEntry entry = ENTRIES.get(key);
        if (entry == null)
            return;
        ownerKeys.add(key);
        entry.refCount++;
        entry.unloadAtFrame = -1;
    }

    public static synchronized void release(Set<String> ownerKeys, String key) {
        if (!ownerKeys.remove(key))
            return;
        ResourceEntry entry = ENTRIES.get(key);
        if (entry == null)
            return;
        if (entry.refCount > 0)
            entry.refCount--;
        if (entry.refCount == 0)
            entry.unloadAtFrame = currentFrame + unloadDelayFrames;
    }

    public static synchronized void releaseAll(Set<String> ownerKeys) {
        if (ownerKeys.isEmpty())
            return;
        List<String> keys = new ArrayList<>(ownerKeys);
        for (String key : keys)
            release(ownerKeys, key);
    }

    /**
     * 主循环每帧调用：推进帧计数并卸载到期且无引用的资源
     */
    public static synchronized void update() {
        currentFrame++;
        Iterator<Map.Entry<String, ResourceEntry>> iterator = ENTRIES.entrySet().iterator();
        while (iterator.hasNext()) {
            ResourceEntry entry = iterator.next().getValue();
            if (entry.refCount == 0 && entry.unloadAtFrame >= 0 && currentFrame >= entry.unloadAtFrame) {
                iterator.remove();
                if (entry.disposer != null)
                    entry.disposer.run();
            }
        }
    }

    /**
     * 重载所有已注册资源（或指定 key 前缀），返回成功重载数量
     */
    public static synchronized int reload(String keyPrefix) {
        int count = 0;
        for (ResourceEntry entry : new ArrayList<>(ENTRIES.values())) {
            if (keyPrefix != null && !entry.key.startsWith(keyPrefix))
                continue;
            if (entry.reloader != null) {
                entry.reloader.run();
                count++;
            }
        }
        return count;
    }

    public static synchronized int reloadAll() {
        return reload(null);
    }

    /**
     * 从管理器中移除指定前缀的条目（不调用释放回调，用于缓存整体清理后）
     */
    public static synchronized void forgetPrefix(String keyPrefix) {
        ENTRIES.entrySet().removeIf(entry -> entry.getKey().startsWith(keyPrefix));
    }

    /**
     * 清空全部记录（退出时调用）
     */
    public static synchronized void clear() {
        ENTRIES.clear();
        currentFrame = 0;
    }

    public static synchronized void setUnloadDelayFrames(int frames) {
        unloadDelayFrames = Math.max(0, frames);
    }

    public static synchronized int getUnloadDelayFrames() {
        return unloadDelayFrames;
    }

    public static synchronized int getRefCount(String key) {
        ResourceEntry entry = ENTRIES.get(key);
        return entry == null ? 0 : entry.refCount;
    }

    public static synchronized boolean isScheduledForUnload(String key) {
        ResourceEntry entry = ENTRIES.get(key);
        return entry != null && entry.refCount == 0 && entry.unloadAtFrame >= 0;
    }

    public static synchronized int pendingUnloadCount() {
        int count = 0;
        for (ResourceEntry entry : ENTRIES.values())
            if (entry.refCount == 0 && entry.unloadAtFrame >= 0)
                count++;
        return count;
    }
}
