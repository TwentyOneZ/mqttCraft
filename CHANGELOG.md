# Relatório de alterações

## 2.0.0

- Cliente MQTT síncrono e client ID aleatório substituídos por `MqttAsyncClient`, ID estável, reconexão e restauração automática de subscriptions.
- Introduzidos publisher IDs allowlisted, Base64 URL-safe canônico, envelopes JSON, HMAC-SHA256 por rota e proteção contra replay limitada.
- Dispatch Bukkit isolado na main thread; callbacks MQTT não concatenam dados externos brutos em comandos.
- Configuração dividida em `config.yml`, `publishers.yml` e `subscriptions.yml`, com secrets por ambiente/arquivo, autenticação, TLS, Last Will e limites defensivos.
- Mantidos comandos e subscriptions legados com regex/limite; adicionados publish, status, disconnect, migrate e reload transacional.
- Corrigido `plugin.yml`, adicionadas permissões e autocomplete por permissão.
- Projeto atualizado para 2.0.0/Java 17, JUnit 5 e JAR sombreado com Paho relocado.
