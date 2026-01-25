package com.tvw.tvwcore.persistence;

import com.tvw.tvwcore.engine.DataCell;
import com.tvw.tvwcore.engine.TVWengine;

import java.io.*;
import java.util.ArrayList;

public class SnapshotManager {

    private static final String SNAPSHOT_PATH = "tvw-snapshot/snapshot.db";

    public static void saveSnapshot(TVWengine engine) {

        try {
            new File("tvw-snapshot").mkdirs(); // create folder if not exists

            File file = new File(SNAPSHOT_PATH);
            if (!file.exists()) file.createNewFile(); // ✅ create file

            try (BufferedWriter bw = new BufferedWriter(new FileWriter(file))) {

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




    public static void loadSnapshot(TVWengine engine) {
        File f = new File(SNAPSHOT_PATH);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(SNAPSHOT_PATH))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("=", 3);
                String key = parts[0];
                String value = parts[1];
                long expireAt = Long.parseLong(parts[2]);

                engine.putFromSnapshot(key, value, expireAt);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
