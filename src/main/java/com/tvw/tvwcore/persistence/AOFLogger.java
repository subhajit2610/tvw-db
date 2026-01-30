package com.tvw.tvwcore.persistence;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.RandomAccessFile;

import com.tvw.tvwcore.engine.TVWengine;
import com.tvw.tvwcore.service.VolatileStoreService;

public class AOFLogger {

    private static final String WAL_PATH = "tvw-data/wal.log";

    // ✅ Append a command into WAL (Write Ahead Log)
    public synchronized void append(String command) {
        try {
            // auto-create folder
            new File("tvw-data").mkdirs();

            // append to WAL
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(WAL_PATH, true))) {
                bw.write(command);
                bw.newLine();
                bw.flush();
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        // System.out.println("WAL FILE => " + new File("tvw-data/wal.log").getAbsolutePath());

    }

    // Replay WAL only AFTER snapshot offset
    public static void replayFromOffset(long offset, TVWengine engine) {

        File walFile = new File(WAL_PATH);
        if (!walFile.exists()) return;

        try (RandomAccessFile raf = new RandomAccessFile(walFile, "r")) {

            raf.seek(offset);

            String line;
            while ((line = raf.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // don't replay SNAP from WAL
                if (line.equalsIgnoreCase("SNAP")) continue;

                try {
                    engine.process(line); // ✅ apply directly (no WAL re-write)
                } catch (Exception e) {
                    System.out.println("Skipping bad WAL line: " + line);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void truncate() {
        try {
            new File("tvw-data").mkdirs();
            new FileWriter("tvw-data/wal.log", false).close(); // ✅ clears file
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

}
