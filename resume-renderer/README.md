# resume-renderer

Prints the resume pages drawn by the Angular app to a PDF with headless Chromium. Part of the student **Resume builder** (see `docs/RESUME_BUILDER.md`).

- `POST /pdf` with `{"html": "<full document>"}` returns `application/pdf` (A4, text kept selectable). `GET /health` returns 200.
- The HTML is untrusted: JavaScript is disabled, every network request is blocked, body limit 3 MB, 25 s timeout, at most 3 prints at a time.
- Fonts come from `@fontsource` (same files and versions as the Angular app, see `fonts.js`) and are inlined into each page.

```bash
docker compose up -d --build          # 127.0.0.1:3100
# local without Docker:
npm install && CHROME_PATH=/usr/bin/google-chrome HOST=127.0.0.1 npm start
```
When you change the font packages in `Frontend/package.json`, change them here too (`npm install @fontsource/inter@<same version> ...`).
