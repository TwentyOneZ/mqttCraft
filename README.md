# mqttCraft 2.0.0

mqttCraft é um plugin Bukkit/Paper para transporte MQTT assíncrono. A versão 2 separa instruções de dados: uma rota estruturada entrega ao servidor somente `comando-fixo <base64url>`. JSON, texto, Unicode, espaços, quebras de linha e bytes opacos nunca são concatenados diretamente a um comando.

## Requisitos, build e instalação

- Java 17 ou superior e servidor Bukkit/Paper compatível com API 1.20+.
- Maven 3.9+: `mvn clean verify` e `mvn clean package`.
- Copie `target/mqttCraft-2.0.0.jar` para `plugins/` e reinicie o servidor.
- Edite os YAMLs criados em `plugins/mqttCraft/` e forneça secrets pelo ambiente ou por arquivos externos protegidos.

Não versionar secrets. Desenvolvimento e produção devem usar valores diferentes. O plugin não interpreta nem carrega `.env`; `.env.example` documenta as variáveis esperadas.

## Conexão, autenticação e TLS

`config.yml` define broker, client ID estável, auto-connect, sessão, reconexão, timeout, keep-alive, inflight e Last Will. Credenciais vêm das variáveis nomeadas por `username-env` e `password-env`; se ausentes, autenticação fica desabilitada. `/mqtt connect [broker]` é idempotente e não regrava o YAML.

Use `tcp://` somente em redes em que a falta de confidencialidade seja aceitável. Para confidencialidade use `ssl://`. A validação de hostname fica habilitada por padrão; CA vazia usa o truststore da JVM e `ca-file` seleciona uma CA PEM. Nunca desabilite hostname verification em produção.

## Publishers e subscriptions

`publishers.yml` cria uma allowlist de destinos. Publique dados já codificados, sem padding:

```text
/mqtt publish external-request <payload-base64url>
```

O ID resolve tópico, QoS, retained, limite e assinatura; o comando não aceita tópico arbitrário. `/mqtt send <topic> <message>` permanece como operação administrativa legada UTF-8 e limitada.

`subscriptions.yml` aceita rotas estruturadas. O handler `command-base64url` valida envelope, assinatura, relógio, replay e tamanho e agenda na main thread somente:

```text
externalmqtt <payload-base64url>
```

O conteúdo decodificado não é avaliado como comando, placeholder, tag ou formatação. Base64 URL-safe sem padding usa apenas caracteres que mantêm o conteúdo em exatamente um argumento.

## Envelope, HMAC e replay

O envelope usa `schema`, `key_id`, timestamp Unix, nonce UUID, payload Base64 URL-safe e assinatura. HMAC-SHA256 cobre, em UTF-8:

```text
schema\ntopic\nkey_id\ntimestamp\nnonce\npayload
```

HMAC fornece integridade e autenticidade, mas não criptografa o conteúdo. A comparação é constante, o timestamp aceita somente o skew configurado e o cache thread-safe rejeita `key_id + nonce` repetido, expira entradas e possui limite rígido. Secrets podem vir de `secret-env` ou `secret-file`, nunca dos dois e nunca como literal YAML. Rotas sem secret ficam inativas sem derrubar as demais.

## Compatibilidade e migração

O formato antigo continua aceito:

```yaml
iot/lampada: "mqttstate lampada"
```

`on` e `off` produzem `mqttstate lampada on|off`. O handler legado exige UTF-8, limite, regex e ausência de controles; espaços e newlines são rejeitados pelo padrão. O carregamento emite aviso de depreciação.

`/mqtt migrate` cria primeiro `subscriptions.yml.backup-<timestamp>`, converte escalares em rotas `legacy-text-argument`, salva e recarrega. Sem backup, nenhuma migração ocorre.

## Comandos e permissões

- `/mqtt connect [broker]`, `disconnect`, `status`
- `/mqtt send <topic> <message>` e `publish <publisher-id> <payload-base64url>`
- `/mqtt sub <topic> <command>`, `unsub <topic-ou-id>`
- `/mqtt migrate`, `reload`

Permissões são `mqttcraft.connect`, `disconnect`, `status`, `send`, `publish`, `subscribe`, `reload` e `migrate`; `mqttcraft.admin` inclui todas. O padrão é `op`, console tem acesso e autocomplete filtra por permissão. Status não mostra credenciais ou secrets, apenas disponibilidade.

## Reload, reconexão e logs

Reload valida uma configuração candidata antes da troca, preserva a última válida e altera apenas subscriptions modificadas. O Paho usa `MqttAsyncClient`, automatic reconnect e callback `connectComplete`; toda conexão/reconexão restaura rotas ativas. Conexão, publish e disconnect não aguardam tokens na main thread.

Payloads, envelopes, assinaturas, senhas e secrets não são registrados por padrão. Logs incluem estados e IDs/tópicos sanitizados.

## Teste manual

1. Inicie Mosquitto e configure o mesmo secret no publicador externo e em `MQTTCRAFT_EXTERNAL_HMAC_SECRET`.
2. Conecte com `/mqtt connect`; repita o comando e confirme que nenhum segundo cliente surge.
3. Codifique e envie `/stop`, `op Player`, `"; stop`, tags, click tags, texto com espaços/newlines e JSON. Confirme que o console recebe exclusivamente `externalmqtt <base64url>`.
4. Envie envelope sem assinatura e com assinatura/tópico/timestamp/nonce alterados; nenhum comando deve executar.
5. Reenvie um envelope válido idêntico; o segundo deve registrar replay e não executar.
6. Derrube e restaure o broker; confirme reconexão e restauração das subscriptions.
7. Teste `/mqtt reload` conectado, auto-connect e reinício.
8. Em rota legada teste `on`, `off`, espaços, newline, controles e excesso de tamanho; somente os dois tokens válidos devem executar.

Um cliente externo precisa implementar exatamente a string canônica documentada; relógios devem estar sincronizados. Não há persistência do cache de replay entre reinícios e HMAC não oculta metadados nem payload. Testes de integração com broker/servidor real dependem do ambiente e não fazem parte da suíte unitária.

## Atualização e rollback

Faça backup do JAR e da pasta `plugins/mqttCraft`. Pare o servidor, substitua o JAR, revise os três YAMLs e configure as variáveis antes de iniciar. Para converter rotas antigas, use `/mqtt migrate` após validar o backup.

Para rollback, pare o servidor, restaure o JAR e a pasta de configuração anteriores. Se apenas a migração precisar ser desfeita, restaure o `subscriptions.yml.backup-<timestamp>` correspondente antes de iniciar a versão anterior.

## Troubleshooting

- `missing secret`: confirme nome/escopo da variável ou permissões do arquivo.
- `invalid signature`: confirme secret, tópico exato e canonicalização UTF-8.
- `timestamp outside allowed skew`: sincronize os relógios.
- `replay detected`: gere UUID novo para cada publicação.
- Falha TLS: valide hostname, cadeia PEM e truststore; não contorne a validação.
- Broker indisponível: acompanhe `reconnecting`; o cliente restaura subscriptions após retorno.
