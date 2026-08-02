package org.twentyonez.mqttCraft.util;

import java.net.URI;
import java.util.regex.Pattern;

public final class PayloadValidator {
    private PayloadValidator() {}
    public static void topic(String topic, int maximum, boolean wildcards) {
        if (topic == null || topic.isEmpty() || topic.length() > maximum || hasControl(topic)) throw new IllegalArgumentException("invalid topic");
        if (!wildcards && (topic.indexOf('#') >= 0 || topic.indexOf('+') >= 0)) throw new IllegalArgumentException("publisher topic cannot contain wildcards");
        if (wildcards) {
            String[] levels=topic.split("/",-1);
            for(int i=0;i<levels.length;i++){
                if(levels[i].contains("#")&&!(levels[i].equals("#")&&i==levels.length-1))throw new IllegalArgumentException("invalid multi-level wildcard");
                if(levels[i].contains("+")&&!levels[i].equals("+"))throw new IllegalArgumentException("invalid single-level wildcard");
            }
        }
    }
    public static void command(String command, int maximum) {
        if (command == null || command.isBlank() || command.length() > maximum || hasControl(command) || !command.matches("[A-Za-z0-9._:/-]+(?: [A-Za-z0-9._:/-]+)*"))
            throw new IllegalArgumentException("invalid fixed command");
    }
    public static void qos(int qos) { if (qos < 0 || qos > 2) throw new IllegalArgumentException("qos must be 0, 1 or 2"); }
    public static void broker(String broker) {
        URI uri;
        try { uri = URI.create(broker); } catch (RuntimeException e) { throw new IllegalArgumentException("invalid broker URI", e); }
        if (!("tcp".equals(uri.getScheme()) || "ssl".equals(uri.getScheme())) || uri.getHost() == null) throw new IllegalArgumentException("broker must use tcp:// or ssl://");
        if (uri.getUserInfo() != null) throw new IllegalArgumentException("credentials are not allowed in broker URI");
    }
    public static Pattern regex(String regex) { try { return Pattern.compile(regex); } catch (RuntimeException e) { throw new IllegalArgumentException("invalid payload regex", e); } }
    public static boolean hasControl(String value) { return value.chars().anyMatch(c -> Character.isISOControl(c)); }
}
