package org.twentyonez.mqttCraft.command;

import org.bukkit.command.*;
import org.twentyonez.mqttCraft.MqttCraft;
import java.util.*;

public final class MqttTabCompleter implements TabCompleter {
    private final MqttCraft plugin; public MqttTabCompleter(MqttCraft plugin){this.plugin=plugin;}
    @Override public List<String> onTabComplete(CommandSender sender,Command command,String alias,String[] args){
        if(args.length==1){Map<String,String> values=Map.of("connect","mqttcraft.connect","disconnect","mqttcraft.disconnect","status","mqttcraft.status","send","mqttcraft.send","publish","mqttcraft.publish","sub","mqttcraft.subscribe","unsub","mqttcraft.subscribe","migrate","mqttcraft.migrate","reload","mqttcraft.reload");return values.entrySet().stream().filter(e->sender instanceof ConsoleCommandSender||sender.hasPermission(e.getValue())).map(Map.Entry::getKey).filter(v->v.startsWith(args[0].toLowerCase())).sorted().toList();}
        if(args.length==2&&"publish".equalsIgnoreCase(args[0]))return plugin.configuration().publishers().keySet().stream().filter(v->v.startsWith(args[1])).sorted().toList();
        if(args.length==2&&"unsub".equalsIgnoreCase(args[0]))return plugin.configuration().subscriptions().keySet().stream().filter(v->v.startsWith(args[1])).sorted().toList();return List.of();
    }
}
