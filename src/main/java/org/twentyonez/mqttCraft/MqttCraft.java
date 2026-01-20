package org.twentyonez.mqttCraft;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.eclipse.paho.client.mqttv3.*;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class MqttCraft extends JavaPlugin implements TabExecutor {

    private MqttClient client;
    private final Map<String, String> topicCommandMap = new HashMap<>();

    private File configFile;
    private YamlConfiguration configYml;

    private File subscriptionFile;
    private YamlConfiguration subscriptionConfig;

    @Override
    public void onEnable() {
        getLogger().info("📡 Plugin MQTTCraft ativado!");

        createConfigYml();
        loadSubscriptions();

        // Registrar o TabCompleter
        getCommand("mqtt").setExecutor(this);
        getCommand("mqtt").setTabCompleter(this);
    }

    @Override
    public void onDisable() {
        disconnectClient();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("📘 Use: /mqtt <connect [broker]|send|sub|unsub|reload>");
            return true;
        }

        String subcommand = args[0].toLowerCase();

        switch (subcommand) {
            case "connect":
                handleConnect(sender, args);
                break;
            case "send":
                handleSend(sender, args);
                break;
            case "sub":
                handleSub(sender, args);
                break;
            case "unsub":
                handleUnsub(sender, args);
                break;
            case "reload":
                handleReload(sender);
                break;
            default:
                sender.sendMessage("❌ Subcomando desconhecido.");
                break;
        }

        return true;
    }

    private void handleConnect(CommandSender sender, String[] args) {
        String broker;
        if (args.length >= 2) {
            broker = args[1];
            // Atualiza o config.yml com o novo broker
            configYml.set("mqtt.broker", broker);
            try {
                configYml.save(configFile);
                sender.sendMessage("💾 Broker atualizado no config.yml: " + broker);
            } catch (IOException e) {
                sender.sendMessage("❌ Erro ao salvar config.yml: " + e.getMessage());
            }
        } else {
            broker = getBrokerFromConfig();
        }

        try {
            client = new MqttClient(broker, MqttClient.generateClientId());

            client.setCallback(new MqttCallback() {
                @Override
                public void connectionLost(Throwable cause) {
                    getLogger().warning("⚠️ Conexão perdida: " + cause.getMessage());
                }

                @Override
                public void messageArrived(String topic, MqttMessage message) {
                    String payload = new String(message.getPayload());

                    if (topicCommandMap.containsKey(topic)) {
                        String baseCommand = topicCommandMap.get(topic);
                        String fullCommand = baseCommand + " " + payload;

                        Bukkit.getScheduler().runTask(MqttCraft.this, () -> {
                            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), fullCommand);
                        });
                    } else {
                        getLogger().info("📩 Mensagem recebida em " + topic + ": " + payload);
                    }
                }

                @Override
                public void deliveryComplete(IMqttDeliveryToken token) {}
            });

            client.connect();
            sender.sendMessage("✅ Conectado ao broker: " + broker);

            // Restaurar assinaturas
            for (String topic : subscriptionConfig.getKeys(false)) {
                String command = subscriptionConfig.getString(topic);
                client.subscribe(topic);
                topicCommandMap.put(topic, command);
                sender.sendMessage("📦 Reinscrito: " + topic + " → " + command);
            }

        } catch (MqttException e) {
            sender.sendMessage("❌ Erro ao conectar: " + e.getMessage());
        }
    }

    private void handleSend(CommandSender sender, String[] args) {
        if (!isConnected(sender)) return;
        if (args.length < 3) {
            sender.sendMessage("📘 Use: /mqtt send <topico> <mensagem>");
            return;
        }

        String topic = args[1];
        String message = String.join(" ", Arrays.copyOfRange(args, 2, args.length));

        try {
            client.publish(topic, new MqttMessage(message.getBytes()));
            sender.sendMessage("📤 Mensagem enviada para " + topic);
        } catch (MqttException e) {
            sender.sendMessage("❌ Erro ao enviar: " + e.getMessage());
        }
    }

    private void handleSub(CommandSender sender, String[] args) {
        if (!isConnected(sender)) return;
        if (args.length < 3) {
            sender.sendMessage("📘 Use: /mqtt sub <topico> <comando>");
            return;
        }

        String topic = args[1];
        String command = String.join(" ", Arrays.copyOfRange(args, 2, args.length));

        try {
            if (!topicCommandMap.containsKey(topic)) {
                client.subscribe(topic);
                sender.sendMessage("📡 Subscrito no tópico '" + topic + "'");
            } else {
                sender.sendMessage("🔄 Tópico já estava assinado. Comando atualizado.");
            }

            topicCommandMap.put(topic, command);
            subscriptionConfig.set(topic, command);
            subscriptionConfig.save(subscriptionFile);
            sender.sendMessage("💾 Assinatura salva: " + topic + " → " + command);

        } catch (MqttException | IOException e) {
            sender.sendMessage("❌ Erro ao subscrever: " + e.getMessage());
        }
    }

    private void handleUnsub(CommandSender sender, String[] args) {
        if (!isConnected(sender)) return;
        if (args.length != 2) {
            sender.sendMessage("📘 Use: /mqtt unsub <topico>");
            return;
        }

        String topic = args[1];

        try {
            if (topicCommandMap.containsKey(topic)) {
                client.unsubscribe(topic);
                topicCommandMap.remove(topic);
                subscriptionConfig.set(topic, null);
                subscriptionConfig.save(subscriptionFile);
                sender.sendMessage("🧹 Desinscrito: " + topic);
            } else {
                sender.sendMessage("⚠️ Tópico não está assinado.");
            }
        } catch (MqttException | IOException e) {
            sender.sendMessage("❌ Erro ao desinscrever: " + e.getMessage());
        }
    }

    private void handleReload(CommandSender sender) {
        disconnectClient();

        createConfigYml();
        loadSubscriptions();

        handleConnect(sender, new String[]{"connect"});
    }

    private boolean isConnected(CommandSender sender) {
        if (client == null || !client.isConnected()) {
            sender.sendMessage("⚠️ Conecte ao broker primeiro com /mqtt connect");
            return false;
        }
        return true;
    }

    private void disconnectClient() {
        try {
            if (client != null && client.isConnected()) {
                client.disconnect();
                getLogger().info("🔌 Desconectado do broker MQTT.");
            }
        } catch (MqttException e) {
            getLogger().severe("❌ Erro ao desconectar: " + e.getMessage());
        }
    }

    private void loadSubscriptions() {
        subscriptionFile = new File(getDataFolder(), "subscriptions.yml");
        if (!subscriptionFile.exists()) {
            try {
                getDataFolder().mkdirs();
                subscriptionFile.createNewFile();
            } catch (IOException e) {
                getLogger().severe("❌ Erro ao criar subscriptions.yml: " + e.getMessage());
            }
        }
        subscriptionConfig = YamlConfiguration.loadConfiguration(subscriptionFile);
    }

    private void createConfigYml() {
        configFile = new File(getDataFolder(), "config.yml");
        if (!configFile.exists()) {
            try {
                getDataFolder().mkdirs();
                configFile.createNewFile();
                configYml = YamlConfiguration.loadConfiguration(configFile);
                configYml.set("mqtt.broker", "tcp://broker.hivemq.com:1883");
                configYml.save(configFile);
            } catch (IOException e) {
                getLogger().severe("❌ Erro ao criar config.yml: " + e.getMessage());
            }
        } else {
            configYml = YamlConfiguration.loadConfiguration(configFile);
        }
    }

    private String getBrokerFromConfig() {
        if (configYml == null) createConfigYml();
        return configYml.getString("mqtt.broker", "tcp://broker.hivemq.com:1883");
    }

    public Set<String> getSubscribedTopics() {
        return topicCommandMap.keySet();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            List<String> subcommands = Arrays.asList("connect", "send", "sub", "unsub", "reload");
            for (String sub : subcommands) {
                if (sub.startsWith(args[0].toLowerCase())) {
                    completions.add(sub);
                }
            }
        } else if (args.length == 2) {
            String subcommand = args[0].toLowerCase();
            if (Arrays.asList("send", "sub", "unsub").contains(subcommand)) {
                for (String topic : getSubscribedTopics()) {
                    if (topic.startsWith(args[1])) {
                        completions.add(topic);
                    }
                }
            }
        }

        return completions;
    }
}
