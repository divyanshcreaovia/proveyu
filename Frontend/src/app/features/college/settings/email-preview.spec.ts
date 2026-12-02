import { renderEmail, sampleValues } from './email-preview';

describe('e-mail template preview', () => {
  it('fills the placeholders the way the server does', () => {
    const r = renderEmail('Offer from {{companyName}}', '<p>Hi {{studentName}}, {{companyName}}</p>', { companyName: 'L&T <b>', studentName: 'A' });
    expect(r.subject).toBe('Offer from L&T ');
    expect(r.body).toBe('<p>Hi A, L&amp;T &lt;b&gt;</p>');
    expect(r.unfilled).toEqual([]);
  });

  it('keeps announcement text as formatted and reports placeholders that e-mail does not get', () => {
    const r = renderEmail('{{title}}', '{{bodyHtml}} {{ctc}} {{ctc}} {{studnetName}}', sampleValues('ANNOUNCEMENT', 'X', 'u'));
    expect(r.body).toContain('<br>');
    expect(r.unfilled).toEqual(['{{ctc}}', '{{studnetName}}']);
  });

  it('gives only the welcome e-mail the college name and sign-in link', () => {
    expect(sampleValues('STUDENT_WELCOME', 'LTCE', 'https://x/login')['collegeName']).toBe('LTCE');
    expect(sampleValues('DRIVE_PUBLISHED', 'LTCE', 'u')['collegeName']).toBeUndefined();
  });
});
