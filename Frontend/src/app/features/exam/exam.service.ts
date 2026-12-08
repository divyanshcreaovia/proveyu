import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { SILENT_ERRORS } from '../../core/interceptors/error.interceptor';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { api, ApiResponse } from '../../core/api';
import { FileService } from '../../core/services/file.service';
import {
  AssignRequest, AssignResult, CopyResult, DutyRow, MsgPerson, MsgRow, MsgTalk, MyDuty, Roll, HomeTodo, LateView, LockOutcome, CycleDetail, DepartmentRow, CycleKind, CycleRow, Dept, ExamMe, ExamRole, PageOf, PaperRequest, PaperView, PublishCheck, SectionView, StaffCreated, StaffRow,
  StudentRow, SubjectRequest, SubjectView, ExamMonitor, MonitorRow, PaperResultRow, ProctorLog, ResultsOutcome, ReviewView, ClassRegistration, ClassRow, RegisteredStudent, LabView, NoticeRow, NoticeScope, SeatingView, AudienceRule, Board, ExamSettings,
  StudentSummary, SheetResult, BoardSlot,
} from './exam.models';

const E = '/api/v1/exam';

/** Campus Examination portal API. */
@Injectable({ providedIn: 'root' })
export class ExamService {
  private http = inject(HttpClient);
  private files = inject(FileService);

  /** The signed-in member (loaded by the shell and refreshed after a setup change, so the home checklist stays right). */
  readonly me = signal<ExamMe | null>(null);

  loadMe(): Observable<ExamMe> { return this.get<ExamMe>('/me').pipe(tap(m => this.me.set(m))); }
  refreshMe(): void { this.loadMe().subscribe({ error: () => undefined }); }

  departments(): Observable<Dept[]> { return this.get('/departments'); }
  /** The month the academic year starts in (the year of study of every student is counted from it). */
  settings(): Observable<ExamSettings> { return this.get('/settings'); }
  saveSettings(b: ExamSettings): Observable<ExamSettings> { return this.http.put<ApiResponse<ExamSettings>>(api(`${E}/settings`), b).pipe(map(r => r.data)); }
  /** Departments with their size and what still uses them; add / rename / delete change the placement cell's branches too (one list). */
  departmentRows(): Observable<DepartmentRow[]> { return this.get('/departments/manage'); }
  addDepartment(b: { code: string; name: string }): Observable<DepartmentRow> { return this.http.post<ApiResponse<DepartmentRow>>(api(`${E}/departments`), b).pipe(map(r => r.data)); }
  updateDepartment(id: string, b: { code: string; name: string }): Observable<DepartmentRow> { return this.http.put<ApiResponse<DepartmentRow>>(api(`${E}/departments/${id}`), b).pipe(map(r => r.data)); }
  deleteDepartment(id: string): Observable<unknown> { return this.http.delete(api(`${E}/departments/${id}`)); }

  // ---- staff
  staff(): Observable<StaffRow[]> { return this.get('/staff'); }
  addStaff(b: { fullName: string; email: string; role: ExamRole; designation?: string; departmentIds: string[] }): Observable<StaffCreated> {
    return this.http.post<ApiResponse<StaffCreated>>(api(`${E}/staff`), b).pipe(map(r => r.data));
  }
  updateStaff(id: string, b: { role: ExamRole; designation?: string; departmentIds: string[] }): Observable<StaffRow> {
    return this.http.put<ApiResponse<StaffRow>>(api(`${E}/staff/${id}`), b).pipe(map(r => r.data));
  }
  setStaffActive(id: string, active: boolean): Observable<unknown> { return this.http.post(api(`${E}/staff/${id}/${active ? 'restore' : 'revoke'}`), {}); }
  resetPassword(id: string): Observable<StaffCreated> { return this.http.post<ApiResponse<StaffCreated>>(api(`${E}/staff/${id}/reset-password`), {}).pipe(map(r => r.data)); }

  // ---- sections
  sections(branchId?: string | null, batchYear?: number | null): Observable<SectionView[]> {
    let p = new HttpParams();
    if (branchId) p = p.set('branchId', branchId);
    if (batchYear) p = p.set('batchYear', batchYear);
    return this.http.get<ApiResponse<SectionView[]>>(api(`${E}/sections`), { params: p }).pipe(map(r => r.data));
  }
  createSections(b: { branchId: string; batchYear: number; names: string[] }): Observable<SectionView[]> {
    return this.http.post<ApiResponse<SectionView[]>>(api(`${E}/sections`), b).pipe(map(r => r.data));
  }
  renameSection(id: string, name: string): Observable<unknown> { return this.http.put(api(`${E}/sections/${id}`), { name }); }
  deleteSection(id: string): Observable<unknown> { return this.http.delete(api(`${E}/sections/${id}`)); }

  // ---- subjects
  subjects(): Observable<SubjectView[]> { return this.get('/subjects'); }
  createSubject(b: SubjectRequest): Observable<unknown> { return this.http.post(api(`${E}/subjects`), b); }
  updateSubject(id: string, b: SubjectRequest): Observable<unknown> { return this.http.put(api(`${E}/subjects/${id}`), b); }
  deleteSubject(id: string): Observable<unknown> { return this.http.delete(api(`${E}/subjects/${id}`)); }
  setTeachers(id: string, memberIds: string[]): Observable<unknown> { return this.http.put(api(`${E}/subjects/${id}/teachers`), { memberIds }); }

  // ---- students
  students(f: { q?: string; branchId?: string | null; batchYear?: number | null; sectionId?: string | null; unassigned?: boolean; year?: string | null; programme?: string | null }, page: number, size: number): Observable<PageOf<StudentRow>> {
    let p = new HttpParams().set('page', page).set('size', size);
    if (f.q) p = p.set('q', f.q);
    if (f.branchId) p = p.set('branchId', f.branchId);
    if (f.batchYear) p = p.set('batchYear', f.batchYear);
    if (f.sectionId) p = p.set('sectionId', f.sectionId);
    if (f.unassigned) p = p.set('unassigned', true);
    if (f.year) p = p.set('year', f.year);
    if (f.programme) p = p.set('programme', f.programme);
    return this.http.get<ApiResponse<PageOf<StudentRow>>>(api(`${E}/students`), { params: p }).pipe(map(r => r.data));
  }
  /** How many students are in each year and programme (same search / department / batch / section filter): the numbers on the chips. */
  studentSummary(f: { q?: string; branchId?: string | null; batchYear?: number | null; sectionId?: string | null; unassigned?: boolean }): Observable<StudentSummary> {
    let p = new HttpParams();
    if (f.q) p = p.set('q', f.q);
    if (f.branchId) p = p.set('branchId', f.branchId);
    if (f.batchYear) p = p.set('batchYear', f.batchYear);
    if (f.sectionId) p = p.set('sectionId', f.sectionId);
    if (f.unassigned) p = p.set('unassigned', true);
    return this.http.get<ApiResponse<StudentSummary>>(api(`${E}/students/summary`), { params: p }).pipe(map(r => r.data));
  }
  /** Sets the section / semester of many students from a sheet (roll_number, section, semester). dryRun only checks it. */
  importSections(file: File, dryRun: boolean): Observable<SheetResult> {
    return this.http.post<ApiResponse<SheetResult>>(api(`${E}/students/sections-import`), FileService.form(file), { params: new HttpParams().set('dryRun', dryRun) }).pipe(map(r => r.data));
  }
  sectionsTemplate(): Observable<void> { return this.files.download(`${E}/students/sections-template`, {}, 'sections-template.csv'); }
  assign(b: AssignRequest): Observable<AssignResult> { return this.http.post<ApiResponse<AssignResult>>(api(`${E}/students/assign`), b).pipe(map(r => r.data)); }

  // ---- exam rounds and papers
  cycles(): Observable<CycleRow[]> { return this.get('/cycles'); }
  cycle(id: string): Observable<CycleDetail> { return this.get(`/cycles/${id}`); }
  createCycle(b: { name: string; kind: CycleKind; academicYear: string }): Observable<CycleRow> {
    return this.http.post<ApiResponse<CycleRow>>(api(`${E}/cycles`), b).pipe(map(r => r.data));
  }
  updateCycle(id: string, b: { name: string; kind: CycleKind; academicYear: string }): Observable<CycleRow> {
    return this.http.put<ApiResponse<CycleRow>>(api(`${E}/cycles/${id}`), b).pipe(map(r => r.data));
  }
  deleteCycle(id: string): Observable<unknown> { return this.http.delete(api(`${E}/cycles/${id}`)); }
  check(id: string): Observable<PublishCheck> { return this.get(`/cycles/${id}/check`); }
  publish(id: string): Observable<CycleDetail> { return this.http.post<ApiResponse<CycleDetail>>(api(`${E}/cycles/${id}/publish`), {}).pipe(map(r => r.data)); }
  unpublish(id: string): Observable<CycleDetail> { return this.http.post<ApiResponse<CycleDetail>>(api(`${E}/cycles/${id}/unpublish`), {}).pipe(map(r => r.data)); }
  addPaper(cycleId: string, b: PaperRequest): Observable<PaperView> { return this.http.post<ApiResponse<PaperView>>(api(`${E}/cycles/${cycleId}/papers`), b).pipe(map(r => r.data)); }
  updatePaper(id: string, b: PaperRequest): Observable<PaperView> { return this.http.put<ApiResponse<PaperView>>(api(`${E}/papers/${id}`), b).pipe(map(r => r.data)); }
  deletePaper(id: string): Observable<unknown> { return this.http.delete(api(`${E}/papers/${id}`)); }
  uploadPaper(id: string, file: File): Observable<PaperView> {
    const f = new FormData();
    f.append('file', file);
    return this.http.post<ApiResponse<PaperView>>(api(`${E}/papers/${id}/upload`), f).pipe(map(r => r.data));
  }
  approvePaper(id: string): Observable<PaperView> { return this.http.post<ApiResponse<PaperView>>(api(`${E}/papers/${id}/approve`), {}).pipe(map(r => r.data)); }
  rejectPaper(id: string, note: string): Observable<PaperView> { return this.http.post<ApiResponse<PaperView>>(api(`${E}/papers/${id}/reject`), { note }).pipe(map(r => r.data)); }

  // ---- notices
  notices(): Observable<NoticeRow[]> { return this.get('/notices'); }
  sendNotice(b: { title: string; body: string; scope: NoticeScope; cycleId?: string; paperId?: string; rules?: AudienceRule[]; files: File[] }): Observable<NoticeRow> {
    const f = new FormData();
    f.append('title', b.title); f.append('body', b.body); f.append('scope', b.scope);
    if (b.cycleId) f.append('cycleId', b.cycleId);
    if (b.paperId) f.append('paperId', b.paperId);
    if (b.rules?.length) f.append('rules', JSON.stringify(b.rules));
    for (const file of b.files) f.append('files', file);
    return this.http.post<ApiResponse<NoticeRow>>(api(`${E}/notices`), f).pipe(map(r => r.data));
  }
  deleteNotice(id: string): Observable<unknown> { return this.http.delete(api(`${E}/notices/${id}`)); }
  noticeFile(noticeId: string, fileId: string, name: string): void { this.files.download(`${E}/notices/${noticeId}/files/${fileId}`, {}, name).subscribe(); }

  // ---- labs and seating
  labs(): Observable<LabView[]> { return this.get('/labs'); }
  createLab(b: { name: string; capacity: number }): Observable<LabView> { return this.http.post<ApiResponse<LabView>>(api(`${E}/labs`), b).pipe(map(r => r.data)); }
  updateLab(id: string, b: { name: string; capacity: number }): Observable<LabView> { return this.http.put<ApiResponse<LabView>>(api(`${E}/labs/${id}`), b).pipe(map(r => r.data)); }
  deleteLab(id: string): Observable<unknown> { return this.http.delete(api(`${E}/labs/${id}`)); }
  seating(paperId: string): Observable<SeatingView> { return this.get(`/papers/${paperId}/seating`); }
  arrangeSeats(paperId: string, labIds: string[], reshuffle: boolean): Observable<SeatingView> {
    return this.http.post<ApiResponse<SeatingView>>(api(`${E}/papers/${paperId}/seating/arrange`), { labIds, reshuffle }).pipe(map(r => r.data));
  }
  sendSeats(paperId: string): Observable<SeatingView> { return this.http.post<ApiResponse<SeatingView>>(api(`${E}/papers/${paperId}/seating/send`), {}).pipe(map(r => r.data)); }
  clearSeats(paperId: string): Observable<SeatingView> { return this.http.delete<ApiResponse<SeatingView>>(api(`${E}/papers/${paperId}/seating`)).pipe(map(r => r.data)); }
  downloadSeats(paperId: string, name: string): void { this.files.download(`${E}/papers/${paperId}/seating/export`, {}, name + '.csv').subscribe(); }

  // ---- classes, class teachers, electives
  classes(): Observable<ClassRow[]> { return this.get('/classes'); }
  setClassTeacher(sectionId: string, memberId: string | null): Observable<unknown> { return this.http.put(api(`${E}/classes/${sectionId}/class-teacher`), { memberId }); }
  classRegistration(subjectId: string, sectionId: string): Observable<ClassRegistration> { return this.get(`/subjects/${subjectId}/classes/${sectionId}`); }
  setClassRegistration(subjectId: string, sectionId: string, studentIds: string[]): Observable<ClassRegistration> {
    return this.http.put<ApiResponse<ClassRegistration>>(api(`${E}/subjects/${subjectId}/classes/${sectionId}`), { studentIds }).pipe(map(r => r.data));
  }
  subjectStudents(subjectId: string): Observable<RegisteredStudent[]> { return this.get(`/subjects/${subjectId}/students`); }
  registerStudents(subjectId: string, rolls: string[]): Observable<AssignResult> {
    return this.http.post<ApiResponse<AssignResult>>(api(`${E}/subjects/${subjectId}/students`), { rolls }).pipe(map(r => r.data));
  }
  unregisterStudent(subjectId: string, studentId: string): Observable<unknown> { return this.http.delete(api(`${E}/subjects/${subjectId}/students/${studentId}`)); }
  /** Takes a student off a published paper (refused once the student has started it). */
  removeStudentFromPaper(paperId: string, studentId: string): Observable<unknown> { return this.http.delete(api(`${E}/papers/${paperId}/students/${studentId}`)); }
  addStudentToPaper(paperId: string, studentId: string): Observable<number> { return this.http.post<ApiResponse<number>>(api(`${E}/papers/${paperId}/students`), { studentId }).pipe(map(r => r.data)); }

  // ---- exam day: monitor, marks, results
  /** Control-room board; cells = false skips the per-student cells (the summary refreshes more often than the map). */
  board(cells: boolean, scope = 'live'): Observable<Board> {
    // silent: the board polls every few seconds and shows its own "connection lost" / "not for your role" message, so no toast per attempt
    return this.http.get<ApiResponse<Board>>(api(`${E}/live/board?cells=${cells}&scope=${encodeURIComponent(scope)}`), { context: new HttpContext().set(SILENT_ERRORS, true) }).pipe(map(r => r.data));
  }
  /** Papers that have started, newest first: to open the record of an exam that is over. */
  livePapers(): Observable<BoardSlot[]> { return this.get('/live/papers'); }
  monitor(paperId: string): Observable<ExamMonitor> { return this.get(`/papers/${paperId}/monitor`); }
  extend(paperId: string, attemptId: string, minutes: number): Observable<MonitorRow> {
    return this.http.post<ApiResponse<MonitorRow>>(api(`${E}/papers/${paperId}/attempts/${attemptId}/extend`), { minutes }).pipe(map(r => r.data));
  }
  proctorLog(paperId: string, attemptId: string): Observable<ProctorLog> { return this.get(`/papers/${paperId}/attempts/${attemptId}/proctor`); }
  /** Object URL of one camera snapshot of the proctoring log (needs the sign-in token, so not a plain <img src>). */
  proctorScreenshotUrl(paperId: string, attemptId: string, eventId: string): Observable<string> { return this.files.objectUrl(`${E}/papers/${paperId}/attempts/${attemptId}/proctor/${eventId}/screenshot`); }
  review(paperId: string, attemptId: string): Observable<ReviewView> { return this.get(`/papers/${paperId}/attempts/${attemptId}/review`); }
  mark(paperId: string, attemptId: string, marks: Record<string, number>): Observable<ReviewView> {
    return this.http.put<ApiResponse<ReviewView>>(api(`${E}/papers/${paperId}/attempts/${attemptId}/marks`), { marks }).pipe(map(r => r.data));
  }
  lock(paperId: string): Observable<PaperResultRow> { return this.http.post<ApiResponse<PaperResultRow>>(api(`${E}/papers/${paperId}/lock`), {}).pipe(map(r => r.data)); }
  unlock(paperId: string): Observable<PaperResultRow> { return this.http.post<ApiResponse<PaperResultRow>>(api(`${E}/papers/${paperId}/unlock`), {}).pipe(map(r => r.data)); }
  results(cycleId: string): Observable<PaperResultRow[]> { return this.get(`/cycles/${cycleId}/results`); }
  /** paperIds empty/null = every paper of the round that is ready (locked). */
  release(cycleId: string, paperIds: string[] | null, release: boolean): Observable<ResultsOutcome[]> {
    return this.http.post<ApiResponse<ResultsOutcome[]>>(api(`${E}/cycles/${cycleId}/results`), { paperIds, release }).pipe(map(r => r.data));
  }
  late(cycleId: string): Observable<LateView> { return this.get(`/cycles/${cycleId}/late`); }
  lateAll(): Observable<LateView[]> { return this.get('/cycles/late'); }
  addLate(cycleId: string): Observable<{ students: number; papers: number }> {
    return this.http.post<ApiResponse<{ students: number; papers: number }>>(api(`${E}/cycles/${cycleId}/late/add`), {}).pipe(map(r => r.data));
  }
  lockAll(cycleId: string): Observable<LockOutcome[]> { return this.http.post<ApiResponse<LockOutcome[]>>(api(`${E}/cycles/${cycleId}/lock-all`), {}).pipe(map(r => r.data)); }
  /** Hall tickets of a round as one PDF (narrow by department / section); the browser saves it. */
  hallTickets(cycleId: string, f: { branchId?: string; sectionId?: string } = {}): Observable<void> {
    return this.files.download(`${E}/cycles/${cycleId}/hall-tickets`, { ...f, tz: Intl.DateTimeFormat().resolvedOptions().timeZone }, 'hall-tickets.pdf');
  }
  // ---- duty, roll call, messages
  duties(from?: string, to?: string, labId?: string): Observable<DutyRow[]> {
    let q = new HttpParams(); if (from) q = q.set('from', from); if (to) q = q.set('to', to); if (labId) q = q.set('labId', labId);
    return this.http.get<ApiResponse<DutyRow[]>>(api(`${E}/duties`), { params: q }).pipe(map(r => r.data));
  }
  assignDuty(b: { labId: string; memberIds: string[]; startsAt: string; endsAt: string; note?: string }): Observable<DutyRow[]> { return this.http.post<ApiResponse<DutyRow[]>>(api(`${E}/duties`), b).pipe(map(r => r.data)); }
  copyDuty(b: { fromStart: string; fromEnd: string; toStart: string; toEnd: string }): Observable<CopyResult> { return this.http.post<ApiResponse<CopyResult>>(api(`${E}/duties/copy`), b).pipe(map(r => r.data)); }
  removeDuty(id: string): Observable<unknown> { return this.http.delete(api(`${E}/duties/${id}`)); }
  myDuties(): Observable<MyDuty[]> { return this.get('/duties/mine'); }
  roll(dutyId: string): Observable<Roll> { return this.get(`/duties/${dutyId}/roll`); }
  markRoll(dutyId: string, b: { paperId: string; studentId: string; status: 'PRESENT' | 'ABSENT' | 'CLEAR' }): Observable<unknown> { return this.http.post(api(`${E}/duties/${dutyId}/roll`), b); }
  inbox(box: 'inbox' | 'sent' = 'inbox'): Observable<MsgRow[]> { return this.get(`/messages?box=${box}`); }
  unread(): Observable<{ unread: number }> { return this.get('/messages/unread'); }
  /** The number on the Messages menu item. */
  unreadCount = signal(0);
  refreshUnread(): void { this.unread().subscribe({ next: r => this.unreadCount.set(r.unread), error: () => undefined }); }
  markAllRead(): Observable<unknown> { return this.http.post(api(`${E}/messages/read-all`), {}); }
  people(): Observable<MsgPerson[]> { return this.get('/messages/people'); }
  talk(threadId: string): Observable<MsgTalk> { return this.get(`/messages/thread/${threadId}`); }
  sendMessage(b: { mode: string; role?: ExamRole; userIds?: string[]; subject: string; body: string }): Observable<{ id: string; recipients: number }> {
    return this.http.post<ApiResponse<{ id: string; recipients: number }>>(api(`${E}/messages`), b).pipe(map(r => r.data));
  }
  reply(messageId: string, body: string): Observable<{ id: string; recipients: number }> {
    return this.http.post<ApiResponse<{ id: string; recipients: number }>>(api(`${E}/messages/${messageId}/reply`), { body }).pipe(map(r => r.data));
  }
  askHelp(b: { category: string; text: string; labId?: string; paperId?: string; studentId?: string }): Observable<unknown> { return this.http.post(api(`${E}/help`), b); }
  askToCheck(paperId: string, studentId: string, note: string): Observable<{ recipients: number }> {
    return this.http.post<ApiResponse<{ recipients: number }>>(api(`${E}/papers/${paperId}/students/${studentId}/check`), { note }).pipe(map(r => r.data));
  }
  reopenAttempt(paperId: string, attemptId: string, minutes: number): Observable<MonitorRow> {
    return this.http.post<ApiResponse<MonitorRow>>(api(`${E}/papers/${paperId}/attempts/${attemptId}/reopen`), { minutes }).pipe(map(r => r.data));
  }
  resultSheet(cycleId: string, format: 'xlsx' | 'pdf', branchId?: string): Observable<void> { return this.files.download(`${E}/cycles/${cycleId}/result-sheet`, { format, ...(branchId ? { branchId } : {}) }, `result-sheet.${format}`); }
  todo(): Observable<HomeTodo> { return this.get(`/home/todo?tz=${encodeURIComponent(Intl.DateTimeFormat().resolvedOptions().timeZone)}`); }
  /** The marks register as a CSV file; the browser saves it. */
  downloadMarks(paperId: string, name: string): void {
    this.http.get(api(`${E}/papers/${paperId}/export`), { responseType: 'blob' }).subscribe(blob => {
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url; a.download = `${name}.csv`; a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    });
  }

  private get<T>(path: string): Observable<T> { return this.http.get<ApiResponse<T>>(api(E + path)).pipe(map(r => r.data)); }
}
