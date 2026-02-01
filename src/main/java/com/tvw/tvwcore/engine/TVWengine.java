package com.tvw.tvwcore.engine;

import com.tvw.tvwcore.persistence.AOFLogger;
import com.tvw.tvwcore.persistence.SnapshotManager;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class TVWengine {
    private long totalSets = 0;
    private long totalGets = 0;
    private long totalDels = 0;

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

    public String process(String cmd) {
        String[] p = cmd.trim().split("\\s+");

        if (p[0].equalsIgnoreCase("HELP")) {
            return """
        COMMANDS:
        PING
        SET key value
        SET key value EX ttl
        GET key
        DEL key
        SNAP
        DBSIZE
        KEYS [*|prefix*|exact]
        SCAN cursor [MATCH prefix*]
        STATS
        INFO
        """;
        }

        if (p[0].equalsIgnoreCase("DBSIZE")) {
            return String.valueOf(store.size());
        }
        if (p[0].equalsIgnoreCase("PING")) {
            return "PONG";
        }
        if (p[0].equalsIgnoreCase("KEYS")) {

            List<String> keys = new ArrayList<>(store.keySet());

            if (keys.isEmpty()) {
                return "(empty)";
            }

            // If user typed only KEYS, return all
            if (p.length == 1 || p[1].equals("*")) {
                return String.join(" ", keys);
            }

            String pattern = p[1];

            // prefix* match
            if (pattern.endsWith("*")) {
                String prefix = pattern.substring(0, pattern.length() - 1);

                List<String> matched = new ArrayList<>();
                for (String k : keys) {
                    if (k.startsWith(prefix)) {
                        matched.add(k);
                    }
                }

                return matched.isEmpty() ? "(empty)" : String.join(" ", matched);
            }

            // exact match
            for (String k : keys) {
                if (k.equals(pattern)) {
                    return k;
                }
            }

            return "(empty)";
        }
        if (p[0].equalsIgnoreCase("SCAN")) {

            int cursor = 0;
            if (p.length >= 2) {
                cursor = Integer.parseInt(p[1]);
            }

            List<String> keys = new ArrayList<>(store.keySet());

            // ✅ MATCH support (SCAN cursor MATCH pattern)
            if (p.length >= 4 && p[2].equalsIgnoreCase("MATCH")) {
                String pattern = p[3];

                if (pattern.endsWith("*")) {
                    String prefix = pattern.substring(0, pattern.length() - 1);

                    List<String> filtered = new ArrayList<>();
                    for (String k : keys) {
                        if (k.startsWith(prefix)) {
                            filtered.add(k);
                        }
                    }

                    keys = filtered;
                } else {
                    // exact match
                    List<String> filtered = new ArrayList<>();
                    for (String k : keys) {
                        if (k.equals(pattern)) {
                            filtered.add(k);
                        }
                    }

                    keys = filtered;
                }
            }

            int pageSize = 5;

            if (keys.isEmpty()) {
                return "cursor=0 keys=(empty)";
            }

            if (cursor >= keys.size()) {
                return "cursor=0 keys=(empty)";
            }

            int end = Math.min(cursor + pageSize, keys.size());
            List<String> chunk = keys.subList(cursor, end);

            int nextCursor = (end >= keys.size()) ? 0 : end;

            return "cursor=" + nextCursor + " keys=" + String.join(" ", chunk);
        }
        if (p[0].equalsIgnoreCase("STATS")) {
            return "sets=" + totalSets +
                    "\ngets=" + totalGets +
                    "\ndels=" + totalDels;
        }
        if (p[0].equalsIgnoreCase("INFO")) {
            return "keys=" + store.size() +
                    "\nusedMemory=" + usedMemory +
                    "\nmaxMemory=" + MAX_MEMORY +
                    "\nsets=" + totalSets +
                    "\ngets=" + totalGets +
                    "\ndels=" + totalDels;
        }
        if (p[0].equalsIgnoreCase("SET")) {
            long ttl = 0;

            if (p.length >= 5 && p[3].equalsIgnoreCase("EX")) {
                ttl = Long.parseLong(p[4]);
            } else if (p.length >= 4) {
                ttl = Long.parseLong(p[3]);
            }

            set(p[1], p[2], ttl);
            totalSets++;
            return "OK";
        }

        if (p[0].equalsIgnoreCase("GET")) {
            String v = get(p[1]);
            totalGets++;
            return v == null ? "null" : v;
        }

        if (p[0].equalsIgnoreCase("DEL")) {
            boolean ok = delete(p[1]);
            totalDels++;
            return ok ? "1" : "0";
        }




       /* if (p[0].equalsIgnoreCase("SNAP")) {
            SnapshotManager.saveSnapshot(this);
            AOFLogger.truncate();
            return "SNAPSHOT_SAVED";
        }*/
        return "UNKNOWN COMMAND";
    }

    public synchronized boolean delete(String key) {
        DataCell old = store.remove(key);

        if (old != null) {
            long sz = key.length() + old.value.length();
            usedMemory -= sz;
            return true;
        }

        return false;
    }

    public synchronized boolean deleteFromWAL(String key) {
        DataCell old = store.remove(key);

        if (old != null) {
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

        // ✅ update usedMemory correctly (same logic as set)
        DataCell old = store.get(key);
        if (old != null) {
            usedMemory -= key.length() + old.value.length();
        }

        store.put(key, new DataCell(value, exp));
        usedMemory += key.length() + value.length();
    }


    public Set<String> keys() {
        return store.keySet();
    }

    public boolean isExpired(String key) {
        DataCell cell = store.get(key);
        if (cell == null) return false;
        return cell.expireAt > 0 && cell.expireAt < System.currentTimeMillis();
    }

    public synchronized void putFromSnapshot(String key, String value, long expireAt) {
        DataCell old = store.get(key);
        if (old != null) {
            usedMemory -= key.length() + old.value.length();
        }

        store.put(key, new DataCell(value, expireAt));
        usedMemory += key.length() + value.length();
    }

    public void putFromWAL(String key, String value, long expireAt) {
        putFromSnapshot(key, value, expireAt);
    }


}
