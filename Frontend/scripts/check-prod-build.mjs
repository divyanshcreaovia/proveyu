/**
 * Run before every deploy: npm run check:prod   (needs Google Chrome; set CHROME_PATH if it is not /usr/bin/google-chrome)
 *
 * `ng serve` does not show what only breaks on the server. This serves the PRODUCTION build with the Content-Security-Policy of
 * deploy/nginx-proveyu.conf, opens the public and sign-in pages and fails on: a blocked resource, a crash, a stylesheet that
 * never switched on, or an audio worklet that cannot load. Pages behind sign-in need a backend and are not covered here.
 */
import { createServer } from 'node:http';
import { existsSync, readFileSync, statSync } from 'node:fs';
import { join, dirname, extname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright-core';

const here = dirname(fileURLToPath(import.meta.url));
const root = join(here, '../dist/proveyu-frontend/browser');
const csp = readFileSync(join(here, '../../deploy/nginx-proveyu.conf'), 'utf8').match(/Content-Security-Policy "([^"]+)"/)[1];
const types = { '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm', '.html': 'text/html', '.css': 'text/css',
  '.webp': 'image/webp', '.png': 'image/png', '.jpg': 'image/jpeg', '.svg': 'image/svg+xml', '.json': 'application/json', '.ico': 'image/x-icon' };
const routes = ['/', '/for-colleges', '/for-students', '/for-leadership', '/how-it-works', '/pricing', '/select-role', '/login',
  '/college/login', '/college/register', '/college/forgot-password', '/student/login', '/student/signup', '/student/forgot-password',
  '/company/login', '/company/forgot-password', '/company/accept?token=x', '/cxo/login', '/cxo/forgot-password', '/cxo/share/x', '/admin/login'];
const assets = ['/proctor/models/face_landmarker.task', '/proctor/mediapipe/vision_wasm_internal.js', '/proctor/mediapipe/vision_wasm_internal.wasm',
  '/proctor/vad/silero_vad_v5.onnx', '/proctor/vad/vad.worklet.bundle.min.js', '/proctor/ort/ort-wasm-simd-threaded.mjs',
  '/proctor/ort/ort-wasm-simd-threaded.wasm', '/audio/pm-recorder.worklet.js'];

if (!existsSync(join(root, 'index.html'))) { console.error('No build found. Run: npm run build'); process.exit(1); }

const server = createServer((req, res) => {
  const url = decodeURIComponent(req.url.split('?')[0]);
  if (url.startsWith('/api/')) { res.writeHead(404, { 'Content-Type': 'application/json' }); return res.end('{"success":false,"message":"no backend"}'); }
  let file = join(root, url);
  if (!file.startsWith(root) || !existsSync(file) || statSync(file).isDirectory()) file = join(root, 'index.html');
  const headers = { 'Content-Type': types[extname(file)] ?? 'application/octet-stream' };
  if (file.endsWith('.html')) headers['Content-Security-Policy'] = csp;
  res.writeHead(200, headers);
  res.end(readFileSync(file));
});
await new Promise(done => server.listen(0, '127.0.0.1', done));
const base = `http://127.0.0.1:${server.address().port}`;

const problems = [];
for (const a of assets) if (!existsSync(join(root, a))) problems.push(`missing file in the build: ${a}`);

const browser = await chromium.launch({ executablePath: process.env.CHROME_PATH ?? '/usr/bin/google-chrome', args: ['--use-fake-ui-for-media-stream', '--use-fake-device-for-media-stream'] });
try {
  const context = await browser.newContext({ viewport: { width: 1366, height: 768 } });
  await context.addInitScript(() => {
    window.__blocked = [];
    document.addEventListener('securitypolicyviolation', e => window.__blocked.push(`${e.violatedDirective} blocked ${e.blockedURI || 'inline code'}`));
  });
  const page = await context.newPage();
  let crashes = [];
  page.on('pageerror', e => crashes.push(e.message.slice(0, 200)));
  for (const route of routes) {
    crashes = [];
    await page.goto(base + route);
    await page.waitForTimeout(1200);
    const r = await page.evaluate(() => ({
      blocked: [...new Set(window.__blocked)],
      stuck: [...document.querySelectorAll('link[rel=stylesheet][media=print]')].map(l => l.getAttribute('href')),
    }));
    for (const p of [...r.blocked, ...r.stuck.map(s => `stylesheet never switched on: ${s}`), ...crashes.map(c => `crash: ${c}`)]) problems.push(`${route}: ${p}`);
  }
  await page.goto(base + '/student/login');
  for (const url of ['/audio/pm-recorder.worklet.js', '/proctor/vad/vad.worklet.bundle.min.js']) {
    const error = await page.evaluate(async u => { try { await new AudioContext().audioWorklet.addModule(u); return null; } catch (e) { return e.message; } }, url);
    if (error) problems.push(`audio worklet ${url}: ${error}`);
  }
} finally {
  await browser.close();
  server.close();
}

if (problems.length) { console.error(`FAILED (${problems.length}):\n  - ${problems.join('\n  - ')}`); process.exit(1); }
console.log(`OK: ${routes.length} pages and 2 audio worklets work under the server's security policy.`);
