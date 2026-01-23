package com.tvw.tvwcore.persistence;
import com.tvw.tvwcore.engine.TVWengine;
import com.tvw.tvwcore.engine.VolatileStore;

import java.io.*;
public class AOFLogger {
    private final File file;
    private final BufferedWriter writer;
    private static final String WAL_PATH = System.getProperty("user.dir") + "/tvw-data/wal.log";

    public AOFLogger(String path) {
        try {
            File f = new File(path);
            f.getParentFile().mkdirs();           // auto-create tvw-data
            this.file = f;                        // <-- MISSING
            this.writer = new BufferedWriter(new FileWriter(f, true));
        } catch (Exception e) {
            throw new RuntimeException("Disk engine failed to start", e);
        }
    }

    public synchronized void append(String command) {
        try (FileWriter fw = new FileWriter(WAL_PATH, true);
             BufferedWriter bw = new BufferedWriter(fw)) {

            bw.write(command);
            bw.newLine();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void replay(TVWengine engine) {
        try {
            File wal = new File(WAL_PATH);

            if (!wal.exists()) {
                wal.getParentFile().mkdirs();
                wal.createNewFile();
                return;
            }

            BufferedReader br = new BufferedReader(new FileReader(wal));
            String line;
            while ((line = br.readLine()) != null) {
                engine.process(line);
            }
            br.close();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }




}
