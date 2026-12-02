import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { DomSanitizer } from '@angular/platform-browser';

/**
 * The placeholders the server fills for each e-mail, with made-up values. Keep in step with the callers of
 * CollegeMailService.send: a placeholder an e-mail does not receive stays in the sent mail as typed.
 */
export function sampleValues(key: string, collegeName: string, portalUrl: string): Record<string, string> {
  const student = { studentName: 'Aarav Sharma' };
  const interview = { ...student, companyName: 'Acme Technologies', when: '12 Dec 2026, 10:00 AM', where: 'Seminar Hall, Block A' };
  const samples: Record<string, Record<string, string>> = {
    STUDENT_WELCOME: { ...student, collegeName, email: 'aarav.sharma@example.edu.in', portalUrl },
    DRIVE_PUBLISHED: { ...student, companyName: 'Acme Technologies', roleTitle: 'Software Engineer', ctc: '6 LPA', deadline: '08 Dec 2026, 05:00 PM' },
    SHORTLISTED: { ...student, companyName: 'Acme Technologies', roundName: 'Aptitude test' },
    INTERVIEW_SCHEDULED: interview,
    INTERVIEW_REMINDER: interview,
    OFFER_RELEASED: { ...student, companyName: 'Acme Technologies', roleTitle: 'Software Engineer', ctc: '6 LPA' },
    ANNOUNCEMENT: { ...student, title: 'Pre-placement talk on Friday', bodyHtml: 'The talk starts at 11 AM in the seminar hall.<br>Carry your college ID card.' },
  };
  return samples[key] ?? student;
}

const escapeHtml = (s: string) => s.replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);

/** The same substitution the server does: values are escaped in the body (except ...Html ones) and plain in the subject. */
export function renderEmail(subject: string, body: string, values: Record<string, string>): { subject: string; body: string; unfilled: string[] } {
  const fill = (text: string, escape: boolean) => Object.entries(values)
    .reduce((out, [k, v]) => out.split(`{{${k}}}`).join(escape && !k.endsWith('Html') ? escapeHtml(v) : v), text);
  const left = `${subject}\n${body}`.match(/\{\{[^{}]*\}\}/g) ?? [];
  return {
    subject: fill(subject, false).replace(/<[^>]*>/g, '').replace(/[\r\n]+/g, ' '),
    body: fill(body, true),
    unfilled: [...new Set(left.filter(p => !(p.slice(2, -2) in values)))],
  };
}

/** How one e-mail template will look in a student's inbox, updated as it is typed. */
@Component({
  selector: 'pm-email-preview',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (mail(); as m) {
      <div class="pm-mail">
        <div class="pm-mail-head">
          <div class="pm-mail-subject">{{ m.subject || '(no subject)' }}</div>
          <dl>
            <dt>From</dt><dd>{{ fromName() || 'ProveYu' }} &lt;info&#64;proveyu.com&gt;</dd>
            @if (replyTo()) { <dt>Reply-to</dt><dd>{{ replyTo() }}</dd> }
            <dt>To</dt><dd>Aarav Sharma (sample student)</dd>
          </dl>
        </div>
        <!-- sandbox: nothing inside the template can run or reach the portal -->
        <iframe sandbox="" title="E-mail preview" class="pm-mail-body" [srcdoc]="m.document"></iframe>
      </div>
      @if (m.unfilled.length) {
        <div class="alert alert-warning small py-1 px-2 mt-2 mb-0" role="alert">
          This e-mail does not fill {{ m.unfilled.join(', ') }}. Students would see it exactly like that.</div>
      }
    }`,
  styles: [`
    .pm-mail { border: 1px solid var(--bs-border-color); border-radius: 12px; overflow: hidden; }
    .pm-mail-head { padding: .6rem .8rem; border-bottom: 1px solid var(--bs-border-color); background: var(--bs-tertiary-bg); }
    .pm-mail-subject { font-weight: 700; font-size: .9rem; overflow-wrap: anywhere; }
    .pm-mail-head dl { display: grid; grid-template-columns: auto 1fr; gap: 0 .6rem; margin: .35rem 0 0; font-size: .75rem; }
    .pm-mail-head dt { font-weight: 600; color: var(--bs-secondary-color); }
    .pm-mail-head dd { margin: 0; overflow-wrap: anywhere; }
    .pm-mail-body { display: block; width: 100%; height: 240px; border: 0; background: #fff; }
  `],
})
export class EmailPreview {
  private sanitizer = inject(DomSanitizer);
  templateKey = input.required<string>();
  subject = input('');
  body = input('');
  collegeName = input('');
  fromName = input<string | null | undefined>('');
  replyTo = input<string | null | undefined>('');

  mail = computed(() => {
    const r = renderEmail(this.subject(), this.body(), sampleValues(this.templateKey(), this.collegeName() || 'Your college', `${location.origin}/login`));
    // the frame and footer CollegeMailService puts around every body
    const document = '<!doctype html><meta charset="utf-8"><style>body{margin:14px;background:#fff}a{pointer-events:none}img{max-width:100%}</style>'
      + `<div style="font-family:Arial,sans-serif;font-size:14px;color:#1e293b">${r.body}`
      + '<hr style="border:none;border-top:1px solid #e2e8f0"/><p style="font-size:12px;color:#64748b">Sent via ProveYu</p></div>';
    // shown only inside the sandboxed frame, where scripts cannot run; sanitizing would drop the template's styling
    return { subject: r.subject, unfilled: r.unfilled, document: this.sanitizer.bypassSecurityTrustHtml(document) };
  });
}
