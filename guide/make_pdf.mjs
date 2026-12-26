// Makes findtag-guide.pdf from index.html and reports any page whose text does not fit.
//     node guide/make_pdf.mjs
import { spawn } from 'node:child_process';
import { mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const here = fileURLToPath(new URL('.', import.meta.url));
const chrome = spawn('C:/Program Files/Google/Chrome/Application/chrome.exe',
  ['--headless=new', '--remote-debugging-port=9334', `--user-data-dir=${mkdtempSync(join(tmpdir(), 'guide-'))}`, '--no-first-run', 'about:blank'], { stdio: 'ignore' });
const sleep = ms => new Promise(done => setTimeout(done, ms));
let tab;
for (let i = 0; i < 40 && !tab; i++) {
  await sleep(250);
  tab = await fetch('http://127.0.0.1:9334/json').then(r => r.json()).then(list => list.find(t => t.type === 'page')).catch(() => null);
}
const socket = new WebSocket(tab.webSocketDebuggerUrl);
await new Promise(done => { socket.onopen = done; });
let last = 0;
const waiting = new Map();
socket.onmessage = message => {
  const { id, result, error } = JSON.parse(message.data);
  if (id) { waiting.get(id)(error ? Promise.reject(new Error(error.message)) : result); waiting.delete(id); }
};
const send = (method, params = {}) => new Promise(done => { waiting.set(++last, done); socket.send(JSON.stringify({ id: last, method, params })); });

await send('Page.enable');
await send('Emulation.setEmulatedMedia', { media: 'print' });
await send('Page.navigate', { url: pathToFileURL(join(here, 'index.html')).href });
await sleep(1500);
const { result } = await send('Runtime.evaluate', {
  awaitPromise: true, returnByValue: true,
  expression: `document.fonts.ready.then(() => [...document.querySelectorAll('.page')].map((p, i) => {
    const bottom = Math.max(...[...p.children].map(c => c.getBoundingClientRect().bottom)) - p.getBoundingClientRect().top;
    return { page: i + 1, title: p.querySelector('h1,h2').textContent, room: Math.round(p.clientHeight - 32 - bottom), wide: p.scrollWidth > p.clientWidth };
  }))`,
});
for (const p of result.value) console.log(String(p.page).padStart(2), p.room < 0 ? `TOO LONG by ${-p.room}px` : `ok, ${p.room}px left`, p.wide ? 'TOO WIDE' : '', p.title);
const { data } = await send('Page.printToPDF', { printBackground: true, preferCSSPageSize: true, generateTaggedPDF: true });
writeFileSync(join(here, 'findtag-guide.pdf'), Buffer.from(data, 'base64'));
socket.close();
chrome.kill();
process.exit(result.value.some(p => p.room < 0 || p.wide) ? 1 : 0);
