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

            // 2) WAL replay from snapshot offset (CORE replay: no logging)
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

    // ✅ PUT API (memory-only, no WAL here)
    public void put(String key, Object value, Long ttl) {
        engine.set(key, String.valueOf(value), ttl == null ? 0 : ttl);
    }

    // ✅ GET
    public Object get(String key) {
        return engine.get(key);
    }

    // ✅ DELETE (memory-only, no WAL here)
    public boolean delete(String key) {
        return engine.delete(key);
    }

    private boolean isWriteCommand(String up) {
        return up.startsWith("SET ")
                || up.startsWith("DEL ");
    }
    private boolean isReplayableCommand(String up) {
        return up.startsWith("SET ")
                || up.startsWith("DEL ");
    }

    // ✅ Run commands from browser: /store/cmd?q=...
    public String execute(String q) {

        String up = q.trim().toUpperCase();

        boolean isWrite =
                up.startsWith("SET") ||
                up.startsWith("DEL") ||
                up.startsWith("SNAP");

        // ✅ 1) handle SNAP here (service layer persistence)
        if (up.equals("SNAP")) {

            if (!replayMode && isWriteCommand(up)) {
                logger.append(q);
            }
            SnapshotManager.saveSnapshot(engine);
            AOFLogger.truncate();

            return "SNAPSHOT_SAVED";
        }

        // ✅ 2) normal WAL logging for SET / DEL (not GET)
        if (!replayMode) {
            if (isWrite) {
                logger.append(q);
            }
        }
        // ✅ 3) apply to engine memory
        return engine.process(q);
    }

    public void startCleanup() {
        // TTLReaper already started in constructor
    }
}
