package com.tvw.tvwcore.service;

import com.tvw.tvwcore.engine.TVWengine;
import org.springframework.stereotype.Service;



@Service
public class VolatileStoreService {

    private final TVWengine engine = new TVWengine();

    public void put(String key, Object value, Long ttl) {
        engine.set(key, String.valueOf(value), ttl == null ? 0 : ttl);
    }

    public Object get(String key) {
        return engine.get(key);
    }

    public boolean delete(String key) {
        return engine.delete(key);
    }

    public String execute(String cmd) {
        return engine.process(cmd);
    }

    public void startCleanup() {
        engine.startCleaner();
    }
}

