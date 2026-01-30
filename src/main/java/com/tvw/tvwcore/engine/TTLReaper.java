package com.tvw.tvwcore.engine;

import com.tvw.tvwcore.engine.TVWengine;

public class TTLReaper implements Runnable {

    private final TVWengine engine;

    public TTLReaper(TVWengine engine) {
        this.engine = engine;
    }

    @Override
    public void run() {
        while (true) {
            try {

                for (String key : new java.util.ArrayList<>(engine.keys())) {
                    if (engine.isExpired(key)) {
                        engine.deleteFromWAL(key);   // delete from memory ONLY, no WAL log
                    }
                }

                Thread.sleep(1000);

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

}
