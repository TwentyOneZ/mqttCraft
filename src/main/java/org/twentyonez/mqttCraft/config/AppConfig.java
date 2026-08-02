package org.twentyonez.mqttCraft.config;

import java.util.Map;

public record AppConfig(String broker, boolean autoConnect, String clientId, boolean cleanSession,
                        boolean automaticReconnect, int connectionTimeoutSeconds, int keepAliveSeconds,
                        int maxInflight, String username, char[] password, boolean tlsHostnameVerification,
                        String tlsCaFile, LastWill lastWill, boolean logPayloads, boolean logDeliveries,
                        Limits limits, Compatibility compatibility, int replayMaximumEntries,
                        Map<String, PublisherRoute> publishers, Map<String, SubscriptionRoute> subscriptions,
                        int invalidRoutes) {
    public record LastWill(boolean enabled, String topic, String payload, int qos, boolean retained) {}
    public record Limits(int maximumTopicLength, int maximumDefaultPayloadBytes, int maximumEnvelopeBytes,
                         int maximumPublishers, int maximumSubscriptions, int maximumCommandLength) {}
    public record Compatibility(boolean legacyEnabled, int maximumPayloadBytes, String payloadRegex) {}
}
