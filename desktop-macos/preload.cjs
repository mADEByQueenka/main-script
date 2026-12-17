'use strict';

const { contextBridge, ipcRenderer } = require('electron');\n\ncontextBridge.exposeInMainWorld('iforestDesktop', Object.freeze({\n  getSystemInfo: () => ipcRenderer.invoke('iforest-music:system-info')\n}));

let lastStateKey = '';

function readMusicState() {
  const audio = document.getElementById('audioPlayer');
  const title = document.getElementById('playerTitle')?.textContent?.trim() || 'INFOREST Music';
  const artist = document.getElementById('playerArtist')?.textContent?.trim() || '';
  const activeLine = document.querySelector('#lyricsBody .lyrics-line.active');
  const lyric = activeLine?.textContent?.trim() || '';

  return {
    title,
    artist,
    lyric,
    playing: Boolean(audio && !audio.paused && !audio.ended),
    hasTrack: Boolean(audio?.dataset?.trackId)
  };
}

function publishMusicState() {
  if (!document.body) return;

  const state = readMusicState();
  const key = [
    state.title,
    state.artist,
    state.lyric,
    state.playing ? '1' : '0',
    state.hasTrack ? '1' : '0'
  ].join('\u0000');

  // Audio timeupdate can fire several times per second. Send only when
  // the active lyric, track, or play state actually changes.
  if (key === lastStateKey) return;
  lastStateKey = key;
  ipcRenderer.send('iforest-music:state', state);
}

function clickPlayerButton(id) {
  const button = document.getElementById(id);
  if (button && typeof button.click === 'function') button.click();
}

function attachTouchBarBridge() {
  const audio = document.getElementById('audioPlayer');
  const musicPlayer = document.getElementById('musicPlayer');
  const lyricsBody = document.getElementById('lyricsBody');

  if (audio && !audio.dataset.iforestTouchBarBound) {
    audio.dataset.iforestTouchBarBound = '1';
    for (const eventName of ['play', 'pause', 'ended', 'loadedmetadata', 'timeupdate']) {
      audio.addEventListener(eventName, publishMusicState, { passive: true });
    }
  }

  if (musicPlayer && !musicPlayer.dataset.iforestTouchBarObserved) {
    musicPlayer.dataset.iforestTouchBarObserved = '1';
    new MutationObserver(publishMusicState).observe(musicPlayer, {
      childList: true,
      characterData: true,
      subtree: true
    });
  }

  if (lyricsBody && !lyricsBody.dataset.iforestTouchBarObserved) {
    lyricsBody.dataset.iforestTouchBarObserved = '1';
    new MutationObserver(publishMusicState).observe(lyricsBody, {
      childList: true,
      characterData: true,
      subtree: true,
      attributes: true,
      attributeFilter: ['class']
    });
  }

  publishMusicState();
}

function handleTouchBarCommand(_event, command) {
  switch (command) {
    case 'previous':
      clickPlayerButton('playerPrev');
      break;
    case 'toggle':
      clickPlayerButton('playerToggle');
      break;
    case 'next':
      clickPlayerButton('playerNext');
      break;
    case 'lyrics':
      clickPlayerButton('playerLyrics');
      break;
    default:
      break;
  }
}

ipcRenderer.on('iforest-music:command', handleTouchBarCommand);

window.addEventListener('DOMContentLoaded', attachTouchBarBridge, { once: true });
if (document.readyState !== 'loading') attachTouchBarBridge();
