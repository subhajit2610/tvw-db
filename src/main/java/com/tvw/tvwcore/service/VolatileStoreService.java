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

    // ✅ IMPORTANT: when replay is happening, WAL should NOT be written again
    private boolean replayMode = false;

    public VolatileStoreService() {
        try {
            // ✅ Create project-local folder
            File base = new File("tvw-data");
            base.mkdirs();

            // ✅ Create WAL file if missing
            File wal = new File(base, "wal.log");
            if (!wal.exists()) wal.createNewFile();

            // ✅ Init logger
            logger = new AOFLogger();

            // ✅ boot order:
            // 1) Snapshot restore
            long offset = SnapshotManager.loadSnapshot(engine);

            // 2) WAL replay from snapshot offset
            setReplayMode(true);
            AOFLogger.replayFromOffset(offset, engine);
            setReplayMode(false);

            // ✅ Start TTL reaper thread
            Thread t = new Thread(new TTLReaper(engine));
            t.setDaemon(true);
            t.start();

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void setReplayMode(boolean value) {
        this.replayMode = value;
    }

    // ✅ PUT API
    public void put(String key, Object value, Long ttl) {
        try {
            String cmd = ttl == null
                    ? "SET " + key + " " + value
                    : "SET " + key + " " + value + " EX " + ttl;

            // ✅ WAL first (write-ahead) ONLY if not replaying
            if (!replayMode) {
                logger.append(cmd);
            }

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
            // ✅ WAL should NOT write during replay
            if (!replayMode) {
                logger.append("DEL " + key);
            }

            return engine.delete(key);

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ✅ Run commands from browser: /store/cmd?q=...
    public String execute(String q) {

        String up = q.trim().toUpperCase();

        // ✅ log every command to WAL (except GET) ONLY if not replaying
        if (!replayMode && !up.startsWith("GET")) {
            logger.append(q);
        }

        return engine.process(q);
    }

    // ✅ Called from app init (optional)
    public void startCleanup() {
        // TTLReaper already started in constructor
    }
}
