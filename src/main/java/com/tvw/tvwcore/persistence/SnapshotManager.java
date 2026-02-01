package com.tvw.tvwcore.persistence;

import com.tvw.tvwcore.engine.DataCell;
import com.tvw.tvwcore.engine.TVWengine;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;

public class SnapshotManager {

    private static final String SNAPSHOT_DIR = "tvw-snapshot";
    private static final String SNAPSHOT_PATH = SNAPSHOT_DIR + "/snapshot.db";
    private static final String TMP_PATH = SNAPSHOT_DIR + "/snapshot.tmp";
    private static final Object SNAP_LOCK = new Object();

    public static boolean saveSnapshot(TVWengine engine) {
        synchronized (SNAP_LOCK) {
            try {
                // ✅ ensure folder exists
                new File(SNAPSHOT_DIR).mkdirs();

                File tmp = new File(TMP_PATH);
                File main = new File(SNAPSHOT_PATH);

                // ✅ WAL offset = current wal size
                File walFile = new File("tvw-data/wal.log");
                long walOffset = walFile.exists() ? walFile.length() : 0L;

                // ✅ Step 1: safely copy keys first (avoid ConcurrentModificationException)
                ArrayList<String> keysCopy;
                synchronized (engine.getStore()) {
                    keysCopy = new ArrayList<>(engine.keys());
                }

                // ✅ Step 2: write snapshot to TEMP file first
                try (BufferedWriter bw = new BufferedWriter(new FileWriter(tmp))) {
                    bw.write("#WAL_OFFSET=" + walOffset);
                    bw.newLine();

                    for (String key : keysCopy) {
                        DataCell cell;
                        synchronized (engine.getStore()) {
                            cell = engine.getDataCell(key);
                        }
                        if (cell == null) continue;

                        bw.write(key + "=" + cell.value + "=" + cell.expireAt);
                        bw.newLine();
                    }

                    bw.flush();
                }

                // ✅ Step 3: atomic move temp -> snapshot.db (best)
                Files.copy(
                        tmp.toPath(),
                        main.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                );
                Files.deleteIfExists(tmp.toPath());
                System.out.println("✅ Snapshot saved successfully: " + main.getAbsolutePath());
                return true;
            } catch (Exception e) {
                System.out.println("❌ Snapshot save failed!");
                e.printStackTrace();
                return false;
            }
        }
    }

    // ✅ loads snapshot into engine + returns WAL offset
    public static long loadSnapshot(TVWengine engine) {
        try {
            File snap = new File(SNAPSHOT_PATH);
            if (!snap.exists()) return 0L;

            long offset = 0L;

            var lines = Files.readAllLines(snap.toPath());
            for (String line : lines) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // ✅ WAL OFFSET line
                if (line.startsWith("#WAL_OFFSET=")) {
                    String num = line.substring("#WAL_OFFSET=".length()).trim();
                    offset = Long.parseLong(num);
                    continue;
                }

                // ✅ key=value=expireAt
                String[] parts = line.split("=");
                if (parts.length < 3) continue;

                String key = parts[0];
                String value = parts[1];
                long expireAt = Long.parseLong(parts[2]);

                engine.putFromSnapshot(key, value, expireAt);
            }
            System.out.println("✅ Snapshot loaded: " + snap.getAbsolutePath());
            return offset;

        } catch (Exception e) {
            System.out.println("❌ Snapshot load failed!");
            e.printStackTrace();
            return 0L;
        }
    }
}
