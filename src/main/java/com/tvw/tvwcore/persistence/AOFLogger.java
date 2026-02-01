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
    // ✅ Replay WAL only AFTER snapshot offset (directly into engine)
    public static void replayFromOffset(long offset, com.tvw.tvwcore.engine.TVWengine engine) {

        File walFile = new File(WAL_PATH);
        if (!walFile.exists()) return;

        try (RandomAccessFile raf = new RandomAccessFile(walFile, "r")) {

            raf.seek(offset);

            String line;
            while ((line = raf.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // ignore SNAP in wal
                if (line.equalsIgnoreCase("SNAP")) continue;

                // ✅ parse the command and apply directly into engine
                applyCommandToEngine(engine, line);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ✅ Applies WAL command safely without re-logging
    private static void applyCommandToEngine(com.tvw.tvwcore.engine.TVWengine engine, String cmd) {

        String[] p = cmd.split(" ");

        if (p.length == 0) return;

        String op = p[0].toUpperCase();

        // ✅ SET key value
        if (op.equals("SET")) {
            if (p.length < 3) return;

            String key = p[1];
            String value = p[2];

            long ttlSeconds = 0;

            // support: SET k 999 EX 3
            if (p.length >= 5 && p[3].equalsIgnoreCase("EX")) {
                ttlSeconds = Long.parseLong(p[4]);
            }

            engine.setInternal(key, value, ttlSeconds);
            return;
        }

        // ✅ DEL key
        if (op.equals("DEL")) {
            if (p.length < 2) return;

            String key = p[1];
            engine.deleteFromWAL(key);
            return;
        }

        // ✅ Ignore known read-only commands
        if (op.equals("GET") || op.equals("PING") || op.equals("DBSIZE")) {
            return;
        }

        // Unknown line → ignore silently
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
