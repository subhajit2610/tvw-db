package com.tvw.tvwcore.engine;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class VolatileStore {
    private final ConcurrentHashMap<String, Object> store = new ConcurrentHashMap<>();
    private final TTLManager ttlManager = new TTLManager();
    public void startCleanup(){
        ttlManager.startCleaner(() -> {
            for (Map.Entry<String , Long> entry : ttlManager.getExpiryMap().entrySet()){
                String key = entry.getKey();
                if (ttlManager.isExpired(key)){
                    store.remove(key);
                    ttlManager.remove(key);
                }
            }
        });
    }
    public void put(String key, Object value, Long ttlSeconds){
        store.put(key,value);
        if (ttlSeconds != null){
            ttlManager.setExpire(key,ttlSeconds);
        } else {
            ttlManager.remove(key);
        }
    }

    public Object get(String key){
        if (ttlManager.isExpired(key)){
            store.remove(key);
            ttlManager.remove(key);
            return null;
        }

        return store.get(key);
    }

    public boolean delete(String key){
        return store.remove(key) != null;
    }

    public void putInternal(String key, Object value, Long ttlSeconds) {

        store.put(key, value);

        if (ttlSeconds != null) {
            ttlManager.setExpire(key, ttlSeconds);
        } else {
            ttlManager.remove(key);
        }
    }

}
