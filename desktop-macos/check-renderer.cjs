'use strict';
const fs = require('node:fs');
const vm = require('node:vm');
const html = fs.readFileSync('renderer/index.html', 'utf8');
const scripts = [...html.matchAll(/<script>([\\s\\S]*?)<\\/script>/g)];
if (scripts.length !== 1) throw new Error('Expected exactly one local renderer script.');
new vm.Script(scripts[0][1], { filename: 'renderer/index.html inline script' });
console.log('Renderer JavaScript syntax OK.');
