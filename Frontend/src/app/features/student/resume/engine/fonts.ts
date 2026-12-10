import { FontKey } from '../resume.models';

export const FONT_STACKS: Record<FontKey, string> = {
  inter: "'RS Inter', Arial, Helvetica, sans-serif",
  lato: "'RS Lato', Arial, Helvetica, sans-serif",
  roboto: "'RS Roboto', Arial, Helvetica, sans-serif",
  opensans: "'RS Open Sans', Arial, Helvetica, sans-serif",
  serif: "'RS Tinos', 'Liberation Serif', 'Times New Roman', serif",
};

const FAMILY: Record<FontKey, string> = { inter: 'RS Inter', lato: 'RS Lato', roboto: 'RS Roboto', opensans: 'RS Open Sans', serif: 'RS Tinos' };

/** Waits until the font files are loaded, so the page is measured with the real letter widths and not with a fallback font. */
export async function ensureFonts(font: FontKey): Promise<void> {
  const fonts = (document as Document & { fonts?: FontFaceSet }).fonts;
  if (!fonts) return;
  const fam = `"${FAMILY[font]}"`;
  const loads = Promise.all(['400', '700', 'italic 400', 'italic 700'].map(v => fonts.load(`${v} 10pt ${fam}`).catch(() => [])));
  await Promise.race([loads, new Promise(r => setTimeout(r, 2500))]);
}
