package com.tvw.tvwcore.engine;

final class DataCell {
    String value;
    long expireAt;   // 0 = never expire

    DataCell(String v, long exp) {
        value = v;
        expireAt = exp;
    }

    boolean isExpired() {
        return expireAt != 0 && System.currentTimeMillis() > expireAt;
    }
}
