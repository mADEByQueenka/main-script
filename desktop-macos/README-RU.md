# INFOREST Music — desktop

Это отдельный локальный клиент. Он открывает локально упакованный интерфейс и не загружает страницу music.inforest.site. Каталог, потоковое аудио и синхронизированные тексты проходят через локальный API-прокси.

Возможности: локальное избранное и кэш каталога, предварительное сохранение доступных текстов, синхронизация Touch Bar, медиаклавиши и автоматические обновления Windows/Linux.

## macOS Terminal-команда
После копирования приложения в /Applications выполните:

```sh
mkdir -p "$HOME/.local/bin"
ln -sf "/Applications/INFOREST Music.app/Contents/Resources/inforest-music" "$HOME/.local/bin/inforest-music"
```

Добавьте $HOME/.local/bin в PATH (если ещё не добавлен), затем запускайте `inforest-music`.

macOS DMG/ZIP пока неподписаны. Бесшовное автообновление macOS требует Apple Developer ID signing/notarization; без сертификатов Apple этого обещать нельзя.

## Разработка
```sh
npm install
npm run icons
npm start
```
