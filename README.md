# mqttCraft

**mqttCraft** is a Bukkit/Spigot plugin that integrates MQTT protocol capabilities into your Minecraft server. It allows you to send and receive MQTT messages directly from the game, enabling seamless interaction with IoT devices and other MQTT-enabled systems.

Server-side only.

## 📦 Features

- Connect to MQTT brokers defined in `config.yml` or specified via command.
- Send messages to MQTT topics.
- Subscribe to topics and associate commands to be executed upon receiving messages.
- Unsubscribe from topics.
- Reload configurations and subscriptions without restarting the server.
- Autocomplete for commands and existing topics.

## ⚙️ Commands

All commands are accessed via `/mqtt` followed by a subcommand:

- `/mqtt connect [broker]`
  - Connects to the specified MQTT broker. If no broker is provided, uses the one defined in `config.yml`.
  - Examples:
    - `/mqtt connect`
    - `/mqtt connect tcp://broker.example.com:1883`

- `/mqtt send <topic> <message>`
  - Sends a message to the specified topic.
  - Example:
    - `/mqtt send sensors/temperature 25.3`

- `/mqtt sub <topic> <command>`
  - Subscribes to a topic and associates a command to be executed upon receiving messages.
  - Example:
    - `/mqtt sub sensors/door say The door has been opened!`

- `/mqtt unsub <topic>`
  - Unsubscribes from the specified topic.
  - Example:
    - `/mqtt unsub sensors/door`

- `/mqtt reload`
  - Reloads configurations from `config.yml` and subscriptions from `subscriptions.yml`.

## 🛠️ Installation

1. Download or compile the plugin as described below.
2. Place the generated `mqttCraft.jar` file into your server's `plugins` directory.
3. Start or restart your Minecraft server.
4. Configure the `config.yml` file if needed.

## 🔧 Configuration Files

### `config.yml`

Defines the default MQTT broker:

```
mqtt:
  broker: tcp://broker.example.com:1883
```
### `subscriptions.yml`
Stores topic subscriptions and their associated commands:

```
sensors/door: say The door has been opened!
sensors/light: say The light has been turned on!
```

## 🔨 Build with Maven
Make sure you have Maven and JDK 17+ installed.

1. Clone the repository
```
git clone https://github.com/yourusername/mqttCraft.git
cd mqttCraft
```

2. Build the plugin
```
mvn clean package
```
The compiled plugin will be located in the target/ directory as `mqttCraft.jar`.

3. Add to your server
Copy the shaded jar file into your server's plugins directory.

## 📄 License
This project is licensed under the MIT License. See the LICENSE file for details.