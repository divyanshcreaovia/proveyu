'use strict';
// Resume PDF renderer. POST /pdf {html} -> application/pdf. GET /health -> 200.
// The HTML is written by the student's browser, so it is treated as untrusted: JavaScript is off, every network request is blocked
// (fonts are installed in the image), and size, time and concurrency are capped.
const http = require('http');
const puppeteer = require('puppeteer-core');
const { fontCss } = require('./fonts');

const PORT = Number(process.env.PORT || 3100);
const HOST = process.env.HOST || '0.0.0.0';
const CHROME = process.env.CHROME_PATH || '/usr/bin/chromium';
const MAX_BODY = 3 * 1024 * 1024;
const MAX_PARALLEL = Number(process.env.MAX_PARALLEL || 3);
const TIMEOUT_MS = 25000;

let browserPromise = null;
let active = 0;
const waiting = [];

function browser() {
  if (!browserPromise) {
    browserPromise = puppeteer.launch({
      executablePath: CHROME,
      headless: true,
      args: ['--no-sandbox', '--disable-gpu', '--disable-dev-shm-usage', '--font-render-hinting=none', '--disable-extensions'],
    }).then(b => { b.on('disconnected', () => { browserPromise = null; }); return b; })
      .catch(e => { browserPromise = null; throw e; });
  }
  return browserPromise;
}

async function slot() {
  if (active < MAX_PARALLEL) { active++; return; }
  await new Promise(resolve => waiting.push(resolve));
}
function release() {
  const next = waiting.shift();
  if (next) next(); else active--;
}

// Puts the fonts inside <head>, so the page keeps its <!doctype> (standards mode) and the layout matches the preview.
function withFonts(html) {
  const i = html.indexOf('</head>');
  return i >= 0 ? html.slice(0, i) + fontCss + html.slice(i) : fontCss + html;
}

async function render(html) {
  await slot();
  let page;
  try {
    const b = await browser();
    page = await b.newPage();
    await page.setJavaScriptEnabled(false);
    await page.setRequestInterception(true);
    page.on('request', req => { if (req.url().startsWith('data:') || req.url() === 'about:blank') req.continue(); else req.abort(); });
    await page.setContent(withFonts(html), { waitUntil: 'load', timeout: TIMEOUT_MS });
    await page.evaluate(() => document.fonts && document.fonts.ready).catch(() => {});
    return await page.pdf({ width: '210mm', height: '297mm', printBackground: true, preferCSSPageSize: true, margin: { top: 0, right: 0, bottom: 0, left: 0 }, timeout: TIMEOUT_MS });
  } finally {
    if (page) await page.close().catch(() => {});
    release();
  }
}

const server = http.createServer((req, res) => {
  if (req.method === 'GET' && req.url === '/health') { res.writeHead(200).end('ok'); return; }
  if (req.method !== 'POST' || req.url !== '/pdf') { res.writeHead(404).end(); return; }
  const chunks = [];
  let size = 0;
  req.on('data', c => {
    size += c.length;
    if (size > MAX_BODY) { res.writeHead(413).end('too large'); req.destroy(); return; }
    chunks.push(c);
  });
  req.on('end', async () => {
    if (res.writableEnded) return;
    try {
      const html = String(JSON.parse(Buffer.concat(chunks).toString('utf8')).html || '');
      if (!html.includes('rs-page')) { res.writeHead(400).end('no pages'); return; }
      const pdf = await render(html);
      res.writeHead(200, { 'Content-Type': 'application/pdf', 'Content-Length': pdf.length }).end(Buffer.from(pdf));
    } catch (e) {
      console.error('render failed:', e && e.message);
      if (!res.headersSent) res.writeHead(500).end('render failed');
    }
  });
});
server.listen(PORT, HOST, () => console.log(`resume-renderer on ${HOST}:${PORT}`));
process.on('SIGTERM', async () => { server.close(); try { (await browserPromise)?.close(); } catch {} process.exit(0); });
