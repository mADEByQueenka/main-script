'use strict';
const fs = require('node:fs');
const vm = require('node:vm');
const html = fs.readFileSync('renderer/index.html', 'utf8');
const open = html.indexOf('<script>');
const close = html.indexOf('</script>', open + 8);
if (open < 0 || close < 0) throw new Error('Renderer script not found.');
new vm.Script(html.slice(open + 8, close), { filename: 'renderer/index.html inline script' });
console.log('Renderer JavaScript syntax OK.');
