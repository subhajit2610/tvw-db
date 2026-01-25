package com.tvw.tvwcore.engine;

public final class DataCell {
    public String value;
    public long expireAt;

    public DataCell(String v, long exp) {
        value = v;
        expireAt = exp;
    }

    public boolean isExpired() {
        return expireAt != 0 && System.currentTimeMillis() > expireAt;
    }
}
