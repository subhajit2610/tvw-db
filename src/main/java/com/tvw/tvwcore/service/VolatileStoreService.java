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

    // uptime
    private final long startTimeMs = System.currentTimeMillis();

    // when replay is happening, WAL should NOT be written again
    private boolean replayMode = false;

    // prevent manual SNAP + auto SNAP conflict
    private final Object SNAP_LOCK = new Object();

    public VolatileStoreService() {
        try {
            // ✅ ensure data folder exists
            File base = new File("tvw-data");
            base.mkdirs();

            // ✅ ensure wal file exists
            File wal = new File(base, "wal.log");
            if (!wal.exists()) wal.createNewFile();

            // ✅ init logger
            logger = new AOFLogger();

            // ✅ boot order:
            // 1) snapshot restore
            long offset = SnapshotManager.loadSnapshot(engine);

            // 2) wal replay from snapshot offset
            setReplayMode(true);
            AOFLogger.replayFromOffset(offset, engine);
            setReplayMode(false);

            // ✅ TTL reaper
            Thread ttlThread = new Thread(new TTLReaper(engine));
            ttlThread.setDaemon(true);
            ttlThread.start();

            // ✅ autosnapshot thread
            startAutoSnapshotThread();

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void startAutoSnapshotThread() {
        Thread snapThread = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(30000); // ✅ 30 sec

                    // ✅ don't snapshot during replay
                    if (replayMode) continue;

                    synchronized (SNAP_LOCK) {
                        boolean ok = SnapshotManager.saveSnapshot(engine);

                        if (ok) {
                            AOFLogger.truncate();
                            System.out.println("✅ AutoSnapshot done (30s)");
                        } else {
                            System.out.println("❌ AutoSnapshot failed (WAL NOT truncated)");
                        }
                    }

                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        });

        snapThread.setDaemon(true);
        snapThread.start();
    }

    public void setReplayMode(boolean value) {
        this.replayMode = value;
    }

    // ✅ PUT API (memory-only)
    public void put(String key, Object value, Long ttl) {
        engine.set(key, String.valueOf(value), ttl == null ? 0 : ttl);
    }

    // ✅ GET
    public Object get(String key) {
        return engine.get(key);
    }

    // ✅ DELETE (memory-only)
    public boolean delete(String key) {
        return engine.delete(key);
    }

    // ✅ Only these should go to WAL
    private boolean isWalWriteCommand(String up) {
        return up.startsWith("SET ") || up.startsWith("DEL ");
    }

    // ✅ Run commands from browser: /store/cmd?q=...
    public String execute(String q) {

        String up = q.trim().toUpperCase();

        // ✅ INFO handled in service layer (because it needs file sizes + uptime)
        if (up.equals("INFO")) {

            long uptimeSec = (System.currentTimeMillis() - startTimeMs) / 1000;

            File walFile = new File("tvw-data/wal.log");
            long walSize = walFile.exists() ? walFile.length() : 0;

            File snapFile = new File("tvw-snapshot/snapshot.db");
            boolean snapshotExists = snapFile.exists();

            String engineInfo = engine.process("INFO");

            return engineInfo
                    + "\nuptimeSec=" + uptimeSec
                    + "\nwalSizeBytes=" + walSize
                    + "\nsnapshotExists=" + snapshotExists;
        }

        // ✅ manual SNAP handled in service layer
        if (up.equals("SNAP")) {
            synchronized (SNAP_LOCK) {
                boolean ok = SnapshotManager.saveSnapshot(engine);

                if (ok) {
                    AOFLogger.truncate();
                    return "SNAPSHOT_SAVED";
                }
                return "SNAPSHOT_FAILED";
            }
        }

        // ✅ WAL logging only for SET / DEL
        if (!replayMode && isWalWriteCommand(up)) {
            logger.append(q);
        }

        // ✅ apply to engine memory
        return engine.process(q);
    }

    public void startCleanup() {
        // TTLReaper already started in constructor
    }
}
