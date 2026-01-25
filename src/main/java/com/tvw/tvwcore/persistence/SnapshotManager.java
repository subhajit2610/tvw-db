package com.tvw.tvwcore.persistence;

import com.tvw.tvwcore.engine.DataCell;
import com.tvw.tvwcore.engine.TVWengine;

import java.io.*;
import java.util.ArrayList;

public class SnapshotManager {

    private static final String SNAPSHOT_PATH = "tvw-snapshot/snapshot.db";
    private static final String WAL_PATH = "tvw-data/wal.log";


    public static void saveSnapshot(TVWengine engine) {

        try {
            new File("tvw-snapshot").mkdirs(); // create folder if not exists
            File walFile = new File(WAL_PATH);
            long walOffset = walFile.exists() ? walFile.length() : 0L;

            File file = new File(SNAPSHOT_PATH);
            if (!file.exists()) file.createNewFile(); // ✅ create file

            try (BufferedWriter bw = new BufferedWriter(new FileWriter(file))) {

                bw.write("#WAL_OFFSET=" + walOffset);
                bw.newLine();

                for (String key : new ArrayList<>(engine.keys())) { // ✅ safe copy
                    DataCell cell = engine.getDataCell(key);
                    if (cell == null) continue;

                    bw.write(key + "=" + cell.value + "=" + cell.expireAt);
                    bw.newLine();
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    public static long loadSnapshot(TVWengine engine) {
        long walOffset = 0L;
        File f = new File(SNAPSHOT_PATH);
        if (!f.exists()) return 0L;
        try (BufferedReader br = new BufferedReader(new FileReader(SNAPSHOT_PATH))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("#WAL_OFFSET=")) {
                    walOffset = Long.parseLong(line.substring("#WAL_OFFSET=".length()));
                    continue;
                }
                String[] parts = line.split("=", 3);
                String key = parts[0];
                String value = parts[1];
                long expireAt = Long.parseLong(parts[2]);

                engine.putFromSnapshot(key, value, expireAt);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return 0L;
        }
        return walOffset;
    }
}
