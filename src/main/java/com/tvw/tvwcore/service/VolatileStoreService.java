package com.tvw.tvwcore.service;

import com.tvw.tvwcore.engine.TTLReaper;
import com.tvw.tvwcore.engine.TVWengine;
import com.tvw.tvwcore.persistence.AOFLogger;
import org.springframework.stereotype.Service;
import com.tvw.tvwcore.persistence.SnapshotManager;

import java.io.File;



@Service
public class VolatileStoreService {

    private final TVWengine engine = new TVWengine();
    private final AOFLogger logger;

    public VolatileStoreService() {
        try {
            new File("tvw-data").mkdirs();

            File base = new File("C:/tvw-db");
            base.mkdirs();

            File wal = new File(base, "wal.log");
            if (!wal.exists()) wal.createNewFile();

            logger = new AOFLogger(wal.getAbsolutePath());
            logger.replay(engine);
            SnapshotManager.loadSnapshot(engine);

            Thread t = new Thread(new TTLReaper(engine));
            t.setDaemon(true);
            t.start();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }


    public void put(String key, Object value, Long ttl) {
        try {
            String cmd = ttl == null ?
                    "SET " + key + " " + value :
                    "SET " + key + " " + value + " EX " + ttl;

            logger.append(cmd);
            engine.set(key, String.valueOf(value), ttl == null ? 0 : ttl);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }

    public Object get(String key) {
        return engine.get(key);
    }

    public boolean delete(String key) {
        try{
            logger.append("DEL " + key);
            return engine.delete(key);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }

    public String execute(String cmd) {
        return engine.process(cmd);
    }

    public void startCleanup() {
        engine.startCleaner();
    }

}

