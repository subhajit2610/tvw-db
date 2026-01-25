package com.tvw.tvwcore.engine;

import com.tvw.tvwcore.persistence.AOFLogger;
import com.tvw.tvwcore.persistence.SnapshotManager;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class TVWengine {
    // private final ConcurrentHashMap<String, DataCell> store = new ConcurrentHashMap<>();
    private final Map<String, DataCell> store =
            Collections.synchronizedMap(
                    new LinkedHashMap<>(16, 0.75f, true)
            );
    private long cleanerCursor = 0;
    private static final int SCAN_LIMIT = 50;
    private static final long MAX_MEMORY = 64L * 1024L * 1024L; // 64 MB
    private long usedMemory = 0;

    public DataCell getDataCell(String key) {
        return store.get(key);
    }


    public synchronized void set(String key, String value, long ttlSecconds) {
        long size = key.length() + value.length();
        while (usedMemory + size > MAX_MEMORY) {
            evictLRU();
        }
        long exp = 0;
        if (ttlSecconds > 0) {
            exp = System.currentTimeMillis()+ (ttlSecconds * 1000);
        }
        DataCell old = store.get(key);
        if (old!=null){
            long oldSize = key.length() + old.value.length();
            usedMemory -= oldSize;
        }
        store.put(key, new DataCell(value, exp));
        usedMemory += size;

    }

    private synchronized void evictLRU() {
        Iterator<Map.Entry<String, DataCell>> it = store.entrySet().iterator();
        if (it.hasNext()) {
            Map.Entry<String, DataCell> eldest = it.next();
            long sz = eldest.getKey().length() + eldest.getValue().value.length();
            it.remove();
            usedMemory -= sz;
            System.out.println("Evicted LRU -> " + eldest.getKey() );
        }
    }

    public synchronized String get(String key) {

        DataCell cell = store.get(key);
        if (cell == null) return null;

        // ✅ TTL enforcement (must)
        if (cell.expireAt > 0 && cell.expireAt < System.currentTimeMillis()) {
            store.remove(key);   // delete expired key from RAM
            return null;
        }

        return cell.value;
    }

    public void startCleaner() {

        Thread cleanerThread = new Thread(() -> {
            while (true) {
                try {
                    Object[] keys = store.keySet().toArray();
                    int total = keys.length;

                    if (total == 0) {
                        Thread.sleep(2000);
                        continue;
                    }

                    int scanned = 0;
                    while (scanned < SCAN_LIMIT && total > 0) {

                        int idx = (int)(cleanerCursor % total);
                        String key = (String) keys[idx];

                        DataCell cell = store.get(key);
                        if (cell != null && cell.isExpired()){
                            DataCell old = store.remove(key);
                            if(old!=null){
                                usedMemory -= key.length() + old.value.length();
                            }
                        }

                        cleanerCursor++;
                        scanned++;
                    }

                    Thread.sleep(2000);
                } catch (Exception ignored) {}
            }
        });

        cleanerThread.setDaemon(true);   // <<< IMPORTANT LINE
        cleanerThread.start();
    }


    public String process(String cmd) {
        String[] p = cmd.split(" ");

        if (p[0].equalsIgnoreCase("SET")) {
            long ttl = 0;

            if (p.length >= 5 && p[3].equalsIgnoreCase("EX")) {
                ttl = Long.parseLong(p[4]);
            } else if (p.length >= 4) {
                ttl = Long.parseLong(p[3]);
            }

            set(p[1], p[2], ttl);
            SnapshotManager.saveSnapshot(this);
            return "OK";
        }


        if (p[0].equalsIgnoreCase("GET")) {
            String v = get(p[1]);
            return v == null ? "null" : v;
        }

        if (p[0].equalsIgnoreCase("DEL")) {
            boolean ok = delete(p[1]);
            SnapshotManager.saveSnapshot(this);
            return ok ? "1" : "0";
        }

        if (p[0].equalsIgnoreCase("SNAP")) {
            SnapshotManager.saveSnapshot(this);
            AOFLogger.truncate();
            return "SNAPSHOT_SAVED";
        }



        return "UNKNOWN COMMAND";
    }


    public synchronized boolean delete(String key) {
        DataCell old = store.remove(key);
        if (old != null){
            long sz = key.length() + old.value.length();
            usedMemory -= sz;
            return true;
        }
        return false;
    }

    public Map<String, DataCell> getStore() {
        return store;
    }

    public synchronized void setInternal(String key, String value, long ttlSeconds) {
        long exp = 0;
        if (ttlSeconds > 0) {
            exp = System.currentTimeMillis() + (ttlSeconds * 1000);
        }
        store.put(key, new DataCell(value, exp));
    }

    public Set<String> keys() {
        return store.keySet();
    }

    public boolean isExpired(String key) {
        DataCell cell = store.get(key);
        if (cell == null) return false;
        return cell.expireAt > 0 && cell.expireAt < System.currentTimeMillis();
    }

    public void putFromSnapshot(String key, String value, long expireAt) {
        store.put(key, new DataCell(value, expireAt));
    }

    public void putFromWAL(String key, String value, long expireAt) {
        putFromSnapshot(key, value, expireAt);
    }


}
