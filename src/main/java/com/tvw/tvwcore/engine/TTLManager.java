package com.tvw.tvwcore.engine;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Iterator;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class TTLManager {
    private final Map<String, Long> expiryMap = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor();

    public void startCleaner(Runnable cleanupAction){
        cleaner.scheduleAtFixedRate(() -> {
            cleanupAction.run();
            }, 5,5, TimeUnit.SECONDS);
    }

    public Map<String, Long> getExpiryMap() {
        return  expiryMap;
    }

    public void setExpire(String key, long  ttlSeconds){
        long expireAt = Instant.now().getEpochSecond() + ttlSeconds;
        expiryMap.put(key,expireAt);
    }

    public boolean isExpired(String key){
        Long expireAt = expiryMap.get(key);
        if(expireAt == null){
            return false;
        }
        return Instant.now().getEpochSecond() > expireAt;
    }

    public void remove(String key){
        expiryMap.remove(key);
    }
}
