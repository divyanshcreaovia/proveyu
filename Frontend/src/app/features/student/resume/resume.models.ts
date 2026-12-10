export type SectionType = 'summary' | 'education' | 'experience' | 'projects' | 'skills' | 'certifications' | 'achievements' | 'languages' | 'custom';
export type TemplateKey = 'classic' | 'modern' | 'minimal' | 'professional' | 'compact';
export type FontKey = 'inter' | 'lato' | 'roboto' | 'opensans' | 'serif';
export type DateFormat = 'MMM YYYY' | 'MM/YYYY' | 'YYYY';

/** One entry of a section. The same shape serves every section type; the section type decides which fields the editor shows. */
export interface ResumeItem {
  id: string;
  title: string;
  subtitle: string;
  location: string;
  /** "YYYY-MM", "YYYY" or any text (an imported resume may hold "Summer 2024"). */
  start: string;
  end: string;
  current: boolean;
  /** Short extra line: CGPA, percentage, grade. */
  meta: string;
  url: string;
  /** Paragraph (summary) or the comma separated list (skills). */
  text: string;
  bullets: string[];
}

export interface ResumeSection { id: string; type: SectionType; title: string; visible: boolean; items: ResumeItem[]; }

export interface ResumeBasics { name: string; headline: string; email: string; phone: string; location: string; website: string; linkedin: string; github: string; }

export interface ResumeData { version: 1; basics: ResumeBasics; sections: ResumeSection[]; }

export interface ResumeTheme {
  accent: string;
  font: FontKey;
  /** pt */
  fontSize: number;
  lineHeight: number;
  /** page margin in mm */
  margin: number;
  dateFormat: DateFormat;
}

export interface ResumeSummary { id: string; title: string; templateKey: TemplateKey; atsScore?: number; atsCheckedAt?: string; updatedAt: string; }

export interface ResumeDetail {
  id: string; title: string; templateKey: TemplateKey; theme: ResumeTheme; data: ResumeData; atsScore?: number; atsReport?: AtsReport;
  atsCheckedAt?: string; createdAt: string; updatedAt: string;
}

export interface AtsCheck { key: string; group: string; label: string; earned: number; max: number; status: 'PASS' | 'WARN' | 'FAIL' | 'SKIPPED'; detail: string; tips: string[]; }
export interface AtsKeywords { applicable: boolean; matched: number; total: number; found: string[]; missing: string[]; }
export interface AtsReport { score: number; band: string; checks: AtsCheck[]; keywords: AtsKeywords; fromPdf: boolean; words: number; pages: number; }

export const SECTION_LABELS: Record<SectionType, string> = {
  summary: 'Summary', education: 'Education', experience: 'Experience', projects: 'Projects', skills: 'Skills', certifications: 'Certifications',
  achievements: 'Achievements', languages: 'Languages', custom: 'Custom section',
};

export const ACCENTS = ['#1f2937', '#0f766e', '#1e3a8a', '#7c3aed', '#be123c', '#b45309', '#15803d', '#334155'];

export const FONT_OPTIONS: { key: FontKey; label: string }[] = [
  { key: 'inter', label: 'Inter' }, { key: 'lato', label: 'Lato' }, { key: 'roboto', label: 'Roboto' }, { key: 'opensans', label: 'Open Sans' },
  { key: 'serif', label: 'Tinos (Times style)' },
];

export const newId = (): string => Math.random().toString(36).slice(2, 10);

export function emptyItem(): ResumeItem {
  return { id: newId(), title: '', subtitle: '', location: '', start: '', end: '', current: false, meta: '', url: '', text: '', bullets: [] };
}

export function emptySection(type: SectionType, title?: string): ResumeSection {
  return { id: newId(), type, title: title ?? SECTION_LABELS[type], visible: true, items: [] };
}

/** The colour each template looks best in. Switching template follows it, unless the student chose a colour of their own. */
export const TEMPLATE_ACCENT: Record<TemplateKey, string> = { classic: '#1f2937', modern: '#0f766e', minimal: '#111827', professional: '#1e3a8a', compact: '#334155' };

/** What a student may set by hand [min, max]. The page layout uses the same limits, so the preview and the PDF never disagree. */
export const THEME_LIMITS = { fontSize: [8, 12], lineHeight: [1, 1.8], margin: [5, 25] } as const;

export const DEFAULT_THEME: ResumeTheme = { accent: '#1f2937', font: 'inter', fontSize: 10, lineHeight: 1.35, margin: 14, dateFormat: 'MMM YYYY' };

/** Fills any field an older or imported document does not have, so the editor and the templates can rely on the shape. */
export function normalizeData(raw: Partial<ResumeData> | null | undefined): ResumeData {
  const b = (raw?.basics ?? {}) as Partial<ResumeBasics>;
  return {
    version: 1,
    basics: { name: b.name ?? '', headline: b.headline ?? '', email: b.email ?? '', phone: b.phone ?? '', location: b.location ?? '', website: b.website ?? '', linkedin: b.linkedin ?? '', github: b.github ?? '' },
    sections: (raw?.sections ?? []).map(s => ({
      id: s.id || newId(), type: s.type, title: s.title ?? SECTION_LABELS[s.type] ?? '', visible: s.visible !== false,
      items: (s.items ?? []).map(i => ({ ...emptyItem(), ...i, id: i.id || newId(), bullets: [...(i.bullets ?? [])] })),
    })),
  };
}

export function normalizeTheme(raw: Partial<ResumeTheme> | null | undefined): ResumeTheme {
  return { ...DEFAULT_THEME, ...(raw ?? {}) };
}
