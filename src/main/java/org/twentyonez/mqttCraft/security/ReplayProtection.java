package org.twentyonez.mqttCraft.security;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ReplayProtection {
    private final ConcurrentHashMap<String, Long> entries = new ConcurrentHashMap<>();
    private final int maximumEntries;
    public ReplayProtection(int maximumEntries) { if (maximumEntries < 1) throw new IllegalArgumentException(); this.maximumEntries = maximumEntries; }
    public synchronized boolean accept(String keyId, String nonce, long nowSeconds, long replayWindowSeconds) {
        entries.entrySet().removeIf(e -> e.getValue() <= nowSeconds);
        String key = keyId + "\n" + nonce;
        if (entries.containsKey(key) || entries.size() >= maximumEntries) return false;
        entries.put(key, nowSeconds + replayWindowSeconds); return true;
    }
    public int size() { return entries.size(); }
    public void clear() { entries.clear(); }
    Map<String, Long> entriesForTesting() { return entries; }
}
