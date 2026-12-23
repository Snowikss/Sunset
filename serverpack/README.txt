Угасший мир — серверный пакет (глава 1, прототип)

1. Нужна Java 17.
2. Запусти install.sh (Linux) или install.bat (Windows): скачаются Forge 1.20.1-47.4.0 и серверные моды из mods.txt.
3. Запусти start.sh / start.bat. Память настраивается в user_jvm_args.txt.
4. Себя сделай оператором в консоли сервера: op <ник>

5. Открой на сервере порты: 25565 TCP (игра) и 24454 UDP (голосовой чат).
   Если хостинг даёт только свой порт, впиши его в config/voicechat/voicechat-server.properties (port=).

Игрокам нужен файл fadedworld-client.mrpack: его открывают в Prism Launcher или Modrinth App, остальное скачается само.
Настройки баланса: world/serverconfig/fadedworld-server.toml (появится после первого запуска).
