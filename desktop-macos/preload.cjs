'use strict';
const {contextBridge,ipcRenderer}=require('electron');
contextBridge.exposeInMainWorld('iforestDesktop',Object.freeze({
 getSystemInfo:()=>ipcRenderer.invoke('music:system-info'),
 publishState:s=>{if(!s||typeof s!=='object')return;ipcRenderer.send('music:state',{title:String(s.title||'').slice(0,100),artist:String(s.artist||'').slice(0,80),lyric:String(s.lyric||'').slice(0,220),playing:s.playing===true,hasTrack:s.hasTrack===true})},
 onCommand:cb=>{if(typeof cb!=='function')return()=>{};const l=(_e,c)=>cb(String(c||''));ipcRenderer.on('music:command',l);return()=>ipcRenderer.removeListener('music:command',l)}
}));
