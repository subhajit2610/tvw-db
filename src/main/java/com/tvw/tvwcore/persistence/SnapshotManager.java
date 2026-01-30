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

    public static void saveSnapshot(TVWengine engine) {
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
            Files.move(
                    tmp.toPath(),
                    main.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
            );

            System.out.println("✅ Snapshot saved successfully: " + main.getAbsolutePath());

        } catch (Exception e) {
            System.out.println("❌ Snapshot save failed!");
            e.printStackTrace();
        }
    }

    // ✅ loads snapshot into engine + returns WAL offset
    public static long loadSnapshot(TVWengine engine) {
        File main = new File(SNAPSHOT_PATH);
        if (!main.exists()) {
            return 0L;
        }

        long offset = 0L;

        try (BufferedReader br = new BufferedReader(new FileReader(main))) {
            String line;

            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // ✅ WAL offset line
                if (line.startsWith("#WAL_OFFSET=")) {
                    String off = line.replace("#WAL_OFFSET=", "").trim();
                    offset = Long.parseLong(off);
                    continue;
                }

                // ✅ key=value=expireAt
                String[] parts = line.split("=", 3);
                if (parts.length < 3) continue;

                String key = parts[0];
                String value = parts[1];
                long expireAt = Long.parseLong(parts[2]);

                engine.putFromSnapshot(key, value, expireAt);
            }

        } catch (Exception e) {
            System.out.println("❌ Snapshot load failed!");
            e.printStackTrace();
            return 0L;
        }

        return offset;
    }
}
