package com.tvw.tvwcore.engine;

import java.util.concurrent.ConcurrentHashMap;

public class TVWengine {
    private final ConcurrentHashMap<String, DataCell> store = new ConcurrentHashMap<>();
    private long cleanerCursor = 0;
    private static final int SCAN_LIMIT = 50;

    public void set(String key, String value, long ttlSecconds) {
        long exp = 0;
        if (ttlSecconds > 0) {
            exp = System.currentTimeMillis()+ (ttlSecconds * 1000);
        }
        store.put(key, new DataCell(value, exp));

    }

    public String get(String key) {
        DataCell cell = store.get(key);
        if (cell == null) return null;

        if (cell.isExpired()) {
            store.remove(key);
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
                        if (cell != null && cell.isExpired())
                            store.remove(key);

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

        String[] p = cmd.trim().split("\\s+");

        // 🔐 Guard — prevents crashes on bad input
        if (p.length < 2) {
            return "INVALID COMMAND";
        }

        if (p[0].equalsIgnoreCase("SET")) {
            int ttl = (p.length >= 5 && p[3].equalsIgnoreCase("EX")) ? Integer.parseInt(p[4]) : 0;
            set(p[1], p[2], ttl);
            return "OK";
        }

        if (p[0].equalsIgnoreCase("GET")) {
            String v = get(p[1]);
            return v == null ? "null" : v;
        }

        return "UNKNOWN COMMAND";
    }

    public boolean delete(String key) {
        return store.remove(key) != null;
    }


}
