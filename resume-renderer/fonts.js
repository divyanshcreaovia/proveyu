'use strict';
// The same font files the Angular app uses (@fontsource), inlined as data URIs, so the PDF is laid out with the exact fonts of the preview.
const fs = require('fs');
const path = require('path');

const FAMILIES = [
  ['RS Inter', 'inter'], ['RS Lato', 'lato'], ['RS Roboto', 'roboto'], ['RS Open Sans', 'open-sans'], ['RS Tinos', 'tinos'],
];
const VARIANTS = [[400, 'normal'], [400, 'italic'], [700, 'normal'], [700, 'italic']];

function build() {
  const css = [];
  for (const [family, pkg] of FAMILIES) {
    for (const [weight, style] of VARIANTS) {
      const file = path.join(__dirname, 'node_modules', '@fontsource', pkg, 'files', `${pkg}-latin-${weight}-${style}.woff2`);
      if (!fs.existsSync(file)) { console.warn('missing font file', file); continue; }
      const b64 = fs.readFileSync(file).toString('base64');
      css.push(`@font-face{font-family:'${family}';font-style:${style};font-weight:${weight};src:url(data:font/woff2;base64,${b64}) format('woff2');}`);
    }
  }
  return `<style id="rs-fonts">${css.join('')}</style>`;
}

module.exports = { fontCss: build() };
