import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ExamService } from './exam.service';
import { environment } from '../../core/environments/environment';

describe('ExamService live board scope', () => {
  let svc: ExamService;
  let http: HttpTestingController;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    svc = TestBed.inject(ExamService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());
  const base = () => `${environment.apiBaseUrl}/api/v1/exam/live/board`;

  it('asks for the exam that is live by default', () => {
    svc.board(true).subscribe();
    const req = http.expectOne(r => r.url === base() && r.params.keys().length === 0 || r.urlWithParams === `${base()}?cells=true&scope=live`);
    expect(req.request.urlWithParams).toContain('scope=live');
    req.flush({ data: {} });
  });

  it('asks for one paper by its id for the record of a past exam', () => {
    svc.board(true, 'c0ffee00-0000-0000-0000-000000000001').subscribe();
    const req = http.expectOne(r => r.urlWithParams.includes('scope=c0ffee00-0000-0000-0000-000000000001'));
    expect(req.request.urlWithParams).toContain('cells=true');
    req.flush({ data: {} });
  });

  it('lists the papers that have started, to pick a past exam from', () => {
    let n = -1;
    svc.livePapers().subscribe(l => (n = l.length));
    http.expectOne(`${environment.apiBaseUrl}/api/v1/exam/live/papers`).flush({ data: [{ id: 'p1' }, { id: 'p2' }] });
    expect(n).toBe(2);
  });
});
