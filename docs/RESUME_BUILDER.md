# Resume builder (student portal)

Students build ATS-friendly resumes at **Student portal > Me > Resume builder** (`/student/resume`).

| Piece | Where |
|---|---|
| Editor, preview, ATS panel | `Frontend/src/app/features/student/resume/` |
| Layout engine (templates, page splitting) | `.../resume/engine/` (`templates.ts`, `paginate.ts`, `format.ts`, `fonts.ts`) |
| API, ATS scorer, PDF import, AI | `Backend/src/main/java/com/proveyu/student/resume/` |
| Table | `student_resumes` (migration `V64__student_resume_builder.sql`) |
| PDF service | `resume-renderer/` (Node + headless Chromium) |
| API base | `/api/v1/college/student/resumes` (CANDIDATE role, same rule as the rest of the student portal) |

## How it works

1. A resume is a JSON document (`basics` + ordered `sections` with `items`) plus a JSON theme (template, colour, font, size, spacing, date format).
   The server only stores it; the browser owns the shape (`resume.models.ts`).
2. **One renderer for screen and PDF.** `engine/templates.ts` turns the JSON into HTML for one of 5 templates
   (classic, modern, minimal, professional, compact). `engine/paginate.ts` measures every block in the real browser and fills A4 pages,
   so entries are never cut in half. The preview shows exactly those pages (inside a shadow root, so site CSS cannot change them).
3. **PDF:** the editor sends the same page HTML to `POST /{id}/pdf`; the backend forwards it to `resume-renderer`, which prints it with
   headless Chromium (JavaScript off, network blocked). The fonts are the same `@fontsource` files in the app and in the renderer
   (`RS Inter`, `RS Lato`, `RS Roboto`, `RS Open Sans`, `RS Tinos`), so preview and PDF break lines in the same places.
4. **ATS score** (`AtsScorer`): rule based, from plain text, so the same resume always scores the same.
   Contact 10, sections 15, bullet quality 25 (action verbs, numbers, length, weak phrases), format 10, PDF parsing 15 (only when a real PDF is checked),
   keyword match 25 (only with a job description). Checks that cannot be made are left out and the rest is scaled to 100.
   With the rendered pages the real PDF is read with PDFBox; without them (renderer down) the saved resume text is scored.
   Any uploaded PDF can be checked too (`POST /ats-upload`).
5. **Keywords** (`AtsKeywords`): skills found in the job description (vocabulary + repeated words, synonyms such as js/javascript, k8s/kubernetes)
   are looked up in the resume text.
6. **Pre-fill / import / AI:** a new resume can start from the college record (name, e-mail, phone, links, degree, CGPA, 10th/12th, skills),
   or from an old PDF (`POST /import`, best effort: the student must review it). "Improve bullet" and "Write summary" use `AiGateway`
   (Groq first, local model fallback), 12 requests per student per minute, and are told not to invent facts or numbers.
7. **Save to locker** renders the PDF and stores it as the student's `RESUME` document, so the placement cell sees the same file.

## Rules that keep the PDF readable by an ATS (do not undo them when editing templates)

- Real `•` characters for bullets (a CSS list marker is not in the PDF text).
- No wide `letter-spacing` on headings (the extractor reads "E D U C A T I O N"); keep it at 0.07em or less.
- No `opacity` on text (it is written as a separate layer and read out of order).
- Main column first in the HTML. Two-column templates draw the side column with grid placement, so the reading order is name, contact, summary, ... then the side sections.
- Name is the first line, contact details come right after it.

## Run it

```bash
cd resume-renderer && docker compose up -d --build        # PDF service on 127.0.0.1:3100
curl localhost:3100/health                                 # ok
```
Backend setting: `RESUME_RENDERER_URL` (default `http://127.0.0.1:3100`). When the backend itself runs in Docker (production), put the renderer
on the backend's network and use its container name:

```bash
docker network connect <backend-network> proveyu-resume-renderer
# Backend/.env:  RESUME_RENDERER_URL=http://proveyu-resume-renderer:3100
```
Without the renderer everything works except **Download PDF** and **Save to locker**: they answer 503, and the editor opens the browser's
print dialog ("Save as PDF") as a fallback.
Migration `V64` runs with the backend on start. The renderer uses ~300-500 MB of RAM while printing (compose limit 1 GB).

## Tests

- `Backend`: `AtsScorerTest` (scoring, keywords, text from data), `ResumeBuilderIT` (create/pre-fill, save, ownership, ATS, duplicate/delete, upload + import, 503 without renderer, 10-resume cap).
- `Frontend`: `engine/engine.spec.ts` (page filling, escaping, links, dates, all 5 templates). Run `npx ng test --watch=false --include='src/app/features/student/resume/**/*.spec.ts'`.

## Adding a template

Add an entry to `TEMPLATES` in `engine/templates.ts` (css scoped as `.rs-t-<key>`), add the key to `TemplateKey` (`resume.models.ts`) and `TEMPLATES` in
`ResumeService.java`, and a thumbnail in `resume-editor.ts`. Then check the PDF text with the ATS check: name first, bullets present, headings not spaced out.
