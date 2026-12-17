'use strict';

const { app, BrowserWindow, TouchBar, ipcMain, shell, Menu, dialog } = require('electron');
const { autoUpdater } = require('electron-updater');
const path = require('node:path');
const os = require('node:os');

const MUSIC_URL = 'https://music.inforest.site/';
const TRUSTED_SUFFIX = '.inforest.site';

let mainWindow = null;
let trackLabel = null;
let lyricLabel = null;
let playButton = null;

let currentState = {
  title: 'INFOREST Music',
  artist: 'Выбери трек',
  lyric: '',
  playing: false,
  hasTrack: false
};

function safeText(value, maxLength) {
  return String(value ?? '')
    .replace(/[\u0000-\u001f\u007f]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, maxLength);
}

function shorten(value, maxLength) {
  const text = safeText(value, maxLength + 1);
  const chars = Array.from(text);
  if (chars.length <= maxLength) return text;
  return chars.slice(0, maxLength - 1).join('') + '…';
}

function isTrustedAppUrl(rawUrl) {
  try {
    const url = new URL(rawUrl);
    return url.protocol === 'https:' &&
      (url.hostname === 'inforest.site' ||
       url.hostname.endsWith(TRUSTED_SUFFIX));
  } catch {
    return false;
  }
}

function sendPlayerCommand(command) {
  if (!mainWindow || mainWindow.isDestroyed()) return;
  if (mainWindow.webContents.isDestroyed()) return;
  mainWindow.webContents.send('iforest-music:command', command);
}

function refreshTouchBar(state) {
  currentState = { ...currentState, ...state };

  if (trackLabel) {
    const title = safeText(currentState.title, 64) || 'INFOREST Music';
    const artist = safeText(currentState.artist, 48);
    trackLabel.label = shorten(
      artist ? title + '  ·  ' + artist : title,
      54
    );
  }

  if (lyricLabel) {
    const line = safeText(currentState.lyric, 180);
    lyricLabel.label = line
      ? shorten(line, 82)
      : (currentState.hasTrack
          ? 'Для этого трека нет синхронизированного текста'
          : 'Выбери трек — синхронная строка появится здесь');
  }

  if (playButton) {
    playButton.label = currentState.playing ? 'Ⅱ' : '▶';
    playButton.accessibilityLabel = currentState.playing
      ? 'Пауза'
      : 'Воспроизвести';
  }
}

function createTouchBar() {
  const {
    TouchBarButton,
    TouchBarLabel,
    TouchBarSpacer
  } = TouchBar;

  trackLabel = new TouchBarLabel({
    label: 'INFOREST Music',
    textColor: '#DDEEFF',
    accessibilityLabel: 'Текущий трек'
  });

  lyricLabel = new TouchBarLabel({
    label: 'Выбери трек — синхронная строка появится здесь',
    textColor: '#91C9FF',
    accessibilityLabel: 'Текущая синхронизированная строка песни'
  });

  const previousButton = new TouchBarButton({
    label: '⏮',
    accessibilityLabel: 'Предыдущий трек',
    click: () => sendPlayerCommand('previous')
  });

  playButton = new TouchBarButton({
    label: '▶',
    accessibilityLabel: 'Воспроизвести',
    click: () => sendPlayerCommand('toggle')
  });

  const nextButton = new TouchBarButton({
    label: '⏭',
    accessibilityLabel: 'Следующий трек',
    click: () => sendPlayerCommand('next')
  });

  const lyricsButton = new TouchBarButton({
    label: '♫ Текст',
    accessibilityLabel: 'Открыть текст песни',
    click: () => sendPlayerCommand('lyrics')
  });

  refreshTouchBar(currentState);

  return new TouchBar({
    items: [
      trackLabel,
      new TouchBarSpacer({ size: 'small' }),
      lyricLabel,
      new TouchBarSpacer({ size: 'flexible' }),
      previousButton,
      playButton,
      nextButton,
      lyricsButton
    ]
  });
}

function installApplicationMenu() {
  const template = [
    {
      label: app.name,
      submenu: [
        { role: 'about' },
        { type: 'separator' },
        {
          label: 'Перезагрузить INFOREST Music',
          accelerator: 'CmdOrCtrl+R',
          click: () => mainWindow?.webContents.reload()
        },
        { type: 'separator' },
        { role: 'quit', label: 'Завершить INFOREST Music' }
      ]
    },
    {
      label: 'Окно',
      submenu: [
        { role: 'minimize', label: 'Свернуть' },
        { role: 'close', label: 'Закрыть окно' }
      ]
    }
  ];

  Menu.setApplicationMenu(Menu.buildFromTemplate(template));
}

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1440,
    height: 920,
    minWidth: 900,
    minHeight: 620,
    show: false,
    title: 'INFOREST Music',
    backgroundColor: '#080E18',
    titleBarStyle: process.platform === 'darwin' ? 'hiddenInset' : 'default',
    autoHideMenuBar: process.platform === 'win32',
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true,
      spellcheck: false
    }
  });

  if (process.platform === 'darwin') {
    mainWindow.setTouchBar(createTouchBar());
  }

  mainWindow.once('ready-to-show', () => {
    if (mainWindow && !mainWindow.isDestroyed()) mainWindow.show();
  });

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (isTrustedAppUrl(url)) return { action: 'allow' };

    if (/^(https:|mailto:|tel:)/i.test(url)) {
      void shell.openExternal(url).catch((error) => {
        console.error('Could not open external URL:', error);
      });
    }
    return { action: 'deny' };
  });

  mainWindow.webContents.on('will-navigate', (event, url) => {
    if (isTrustedAppUrl(url)) return;

    event.preventDefault();
    if (/^(https:|mailto:|tel:)/i.test(url)) {
      void shell.openExternal(url).catch((error) => {
        console.error('Could not open external URL:', error);
      });
    }
  });

  mainWindow.webContents.on(
    'did-fail-load',
    (_event, errorCode, description, validatedURL, isMainFrame) => {
      if (isMainFrame && validatedURL.startsWith(MUSIC_URL)) {
        console.warn('INFOREST Music page load failed:', errorCode, description);
        if (lyricLabel) lyricLabel.label = 'Нет соединения с INFOREST Music';
      }
    }
  );

  void mainWindow.loadURL(MUSIC_URL);

  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

ipcMain.handle('iforest-music:system-info', () => {
  const platformNames = {
    darwin: 'macOS',
    win32: 'Windows',
    linux: 'Linux'
  };
  const architectureNames = {
    x64: 'x64',
    arm64: 'ARM64',
    ia32: 'x86'
  };

  return {
    isDesktopApp: true,
    platform: process.platform,
    platformName: platformNames[process.platform] || process.platform,
    version: process.getSystemVersion(),
    arch: process.arch,
    architecture: architectureNames[process.arch] || process.arch,
    nativeArch: typeof os.machine === 'function' ? os.machine() : process.arch,
    appVersion: app.getVersion()
  };
});

ipcMain.on('iforest-music:state', (event, payload) => {
  if (!mainWindow || event.sender !== mainWindow.webContents) return;
  if (!payload || typeof payload !== 'object') return;

  refreshTouchBar({
    title: safeText(payload.title, 100),
    artist: safeText(payload.artist, 100),
    lyric: safeText(payload.lyric, 220),
    playing: payload.playing === true,
    hasTrack: payload.hasTrack === true
  });
});

function configureAutoUpdates() {
  if (!app.isPackaged) return;
  autoUpdater.autoDownload = true;
  autoUpdater.autoInstallOnAppQuit = true;
  autoUpdater.allowDowngrade = false;
  autoUpdater.logger = console;

  autoUpdater.on('update-downloaded', async () => {
    const choice = await dialog.showMessageBox(mainWindow, {
      type: 'info',
      buttons: ['Перезапустить сейчас', 'Позже'],
      defaultId: 0,
      cancelId: 1,
      title: 'INFOREST Music обновлён',
      message: 'Новая версия уже загружена.',
      detail: 'Перезапусти приложение, чтобы установить обновление.'
    });
    if (choice.response === 0) autoUpdater.quitAndInstall(false, true);
  });
  autoUpdater.on('error', (error) => {
    console.error('INFOREST Music updater:', error);
  });
  autoUpdater.checkForUpdates().catch((error) => {
    console.error('INFOREST Music update check failed:', error);
  });
}

app.whenReady().then(() => {
  app.setName('INFOREST Music');
  installApplicationMenu();
  createWindow();
  configureAutoUpdates();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
