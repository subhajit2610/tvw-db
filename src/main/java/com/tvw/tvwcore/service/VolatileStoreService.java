package com.tvw.tvwcore.service;

import com.tvw.tvwcore.engine.TTLReaper;
import com.tvw.tvwcore.engine.TVWengine;
import com.tvw.tvwcore.persistence.AOFLogger;
import com.tvw.tvwcore.persistence.SnapshotManager;
import org.springframework.stereotype.Service;

import java.io.File;

@Service
public class VolatileStoreService {

    private final TVWengine engine = new TVWengine();
    private final AOFLogger logger;

    public VolatileStoreService() {
        try {
            // ✅ Use project folder path (portable)
            File base = new File("tvw-data");
            base.mkdirs();

            File wal = new File(base, "wal.log");
            if (!wal.exists()) wal.createNewFile();

            logger = new AOFLogger();

            // ✅ ✅ Correct boot order:
            // 1) Snapshot restore
            SnapshotManager.loadSnapshot(engine);

            // 2) WAL replay
            logger.replay(engine);

            // ✅ Start TTL reaper thread
            Thread t = new Thread(new TTLReaper(engine));
            t.setDaemon(true);
            t.start();

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ✅ PUT API
    public void put(String key, Object value, Long ttl) {
        try {
            String cmd = ttl == null
                    ? "SET " + key + " " + value
                    : "SET " + key + " " + value + " EX " + ttl;

            // ✅ WAL first (write-ahead)
            logger.append(cmd);

            // ✅ apply to memory
            engine.set(key, String.valueOf(value), ttl == null ? 0 : ttl);

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ✅ GET
    public Object get(String key) {
        return engine.get(key);
    }

    // ✅ DELETE
    public boolean delete(String key) {
        try {
            logger.append("DEL " + key);
            return engine.delete(key);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ✅ Run commands from browser: /store/cmd?q=...
    public String execute(String q) {

        // ✅ log every command to WAL (except GET)
        String up = q.trim().toUpperCase();

        if (!up.startsWith("GET")) {
            logger.append(q);
        }

        return engine.process(q);
    }


    // ✅ Called from app init
    public void startCleanup() {
        // TTLReaper already started in constructor
    }
}
