'use strict';
const fs=require('node:fs'),path=require('node:path'),sharp=require('sharp');
(async()=>{
 const dir=path.join(__dirname,'assets'),source=path.join(dir,'icon.svg');
 await sharp(source).resize(1024,1024).png().toFile(path.join(dir,'icon.png'));
 const images=[];
 for(const n of [256,128,64,48,32,16]) images.push(await sharp(source).resize(n,n).png().toBuffer());
 const ico=await require('png-to-ico')(images);
 if(!Buffer.isBuffer(ico)||ico.readUInt16LE(0)!==0||ico.readUInt16LE(2)!==1||ico.readUInt16LE(4)<4)throw new Error('Invalid multi-size ICO');
 fs.writeFileSync(path.join(dir,'icon.ico'),ico);
 console.log('Valid multi-resolution ICO created: '+ico.length+' bytes');
})().catch(e=>{console.error(e);process.exitCode=1});
