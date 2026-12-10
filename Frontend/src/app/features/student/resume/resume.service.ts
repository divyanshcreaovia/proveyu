import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { api, ApiResponse } from '../../../core/api';
import { StudentDocument } from '../../../core/models/college.models';
import { FileService } from '../../../core/services/file.service';
import { SILENT_ERRORS } from '../../../core/interceptors/error.interceptor';
import { AtsReport, ResumeData, ResumeDetail, ResumeSummary, ResumeTheme, TemplateKey } from './resume.models';

const BASE = '/api/v1/college/student/resumes';

/** Resume builder API of the student portal. */
@Injectable({ providedIn: 'root' })
export class ResumeService {
  private http = inject(HttpClient);
  private files = inject(FileService);

  list(): Observable<ResumeSummary[]> { return this.http.get<ApiResponse<ResumeSummary[]>>(api(BASE)).pipe(map(r => r.data)); }

  get(id: string): Observable<ResumeDetail> { return this.http.get<ApiResponse<ResumeDetail>>(api(`${BASE}/${id}`)).pipe(map(r => r.data)); }

  create(body: { title: string; templateKey: TemplateKey; prefill: boolean; data?: ResumeData }): Observable<ResumeDetail> {
    return this.http.post<ApiResponse<ResumeDetail>>(api(BASE), body).pipe(map(r => r.data));
  }

  /** Autosave: errors are shown by the editor itself, not as a popup on every keystroke. */
  save(id: string, body: { title: string; templateKey: TemplateKey; theme: ResumeTheme; data: ResumeData }): Observable<ResumeDetail> {
    return this.http.put<ApiResponse<ResumeDetail>>(api(`${BASE}/${id}`), body, { context: new HttpContext().set(SILENT_ERRORS, true) }).pipe(map(r => r.data));
  }

  duplicate(id: string): Observable<ResumeDetail> { return this.http.post<ApiResponse<ResumeDetail>>(api(`${BASE}/${id}/duplicate`), {}).pipe(map(r => r.data)); }

  remove(id: string): Observable<void> { return this.http.delete<ApiResponse<void>>(api(`${BASE}/${id}`)).pipe(map(() => void 0)); }

  prefill(): Observable<ResumeData> { return this.http.get<ApiResponse<ResumeData>>(api(`${BASE}/prefill`)).pipe(map(r => r.data)); }

  /** Renders the pages to a PDF on the server and downloads it. */
  downloadPdf(id: string, html: string, name: string): Observable<void> {
    return this.http.post(api(`${BASE}/${id}/pdf`), { html }, { responseType: 'blob', context: new HttpContext().set(SILENT_ERRORS, true) })
      .pipe(map(blob => this.files.save(blob, name)));
  }

  saveToLocker(id: string, html: string): Observable<StudentDocument> {
    return this.http.post<ApiResponse<StudentDocument>>(api(`${BASE}/${id}/save-to-locker`), { html }, { context: new HttpContext().set(SILENT_ERRORS, true) }).pipe(map(r => r.data));
  }

  ats(id: string, jobDescription: string, html: string): Observable<AtsReport> {
    return this.http.post<ApiResponse<AtsReport>>(api(`${BASE}/${id}/ats`), { jobDescription: jobDescription || null, html }).pipe(map(r => r.data));
  }

  atsUpload(file: File, jobDescription: string): Observable<AtsReport> {
    const form = new FormData();
    form.append('file', file);
    if (jobDescription) form.append('jobDescription', jobDescription);
    return this.http.post<ApiResponse<AtsReport>>(api(`${BASE}/ats-upload`), form).pipe(map(r => r.data));
  }

  importPdf(file: File): Observable<ResumeData> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<ApiResponse<ResumeData>>(api(`${BASE}/import`), form).pipe(map(r => r.data));
  }

  improveBullet(role: string, text: string, jobDescription: string): Observable<string[]> {
    return this.http.post<ApiResponse<{ suggestions: string[] }>>(api(`${BASE}/ai/bullet`), { role, text, jobDescription: jobDescription || null }).pipe(map(r => r.data.suggestions));
  }

  writeSummary(id: string): Observable<string> {
    return this.http.post<ApiResponse<{ summary: string }>>(api(`${BASE}/${id}/ai/summary`), {}).pipe(map(r => r.data.summary));
  }
}
