# INFOREST Music для macOS

Нативное окно для [music.inforest.site](https://music.inforest.site/) с интеграцией системного Touch Bar.

## Touch Bar

На MacBook Pro с Touch Bar приложение показывает:

- название текущего трека и исполнителя;
- текущую синхронизированную строку песни;
- предыдущий трек, воспроизведение/паузу и следующий трек;
- кнопку открытия полного текста песни.

Строка берётся из активной строки `.lyrics-line.active` сайта INFOREST Music. Приложение использует тот же аудиоплеер сайта и не запускает отдельный аудиодвижок. Если у композиции нет синхронизированного текста, Touch Bar сообщает об этом вместо показа случайной строки.

На Mac без Touch Bar приложение работает как обычное macOS-окно. Встроенный Touch Bar API Electron помечен как experimental, поэтому совместимость может меняться вместе с версиями Electron.

## Разработка

Требуется Node.js 24.

```bash
cd desktop-macos
npm install
npm start
```

## Сборка DMG

На macOS:

```bash
npm install
npx electron-builder --mac dmg --x64
npx electron-builder --mac dmg --arm64
```

Файлы появятся в `desktop-macos/dist/`.

GitHub Actions автоматически собирает две архитектуры: Intel x64 и Apple Silicon arm64. Готовые DMG публикуются как артефакты соответствующего запуска workflow.

## Подпись приложения

Текущая конфигурация создаёт неподписанные DMG, так как сертификат Apple Developer не задан. Это не означает, что приложение notarized. При распространении вне App Store macOS может показать предупреждение о неизвестном разработчике. Для подписанной и notarized версии понадобятся сертификат Developer ID и соответствующие секреты CI.

## Безопасность

Node integration отключён, context isolation и sandbox включены. Встроенное окно остаётся на доменах INFOREST; внешние сайты открываются в браузере macOS.
