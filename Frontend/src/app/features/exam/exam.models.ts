/* TypeScript mirrors of the backend DTOs (com.proveyu.exam.domain.ExamModel). Keep in sync. */

export type ExamRole = 'EXAM_HEAD' | 'EXAM_COORDINATOR' | 'DEAN' | 'HOD' | 'TEACHER';

export const EXAM_ROLES: { role: ExamRole; label: string; short: string; can: string }[] = [
  { role: 'EXAM_HEAD', label: 'Examination head', short: 'Head', can: 'Runs the examination department: staff, setup, schedule, publish, marks and results.' },
  { role: 'EXAM_COORDINATOR', label: 'Examination coordinator', short: 'Coordinator', can: 'Does the day-to-day work: setup, schedule, approve teachers\' papers, publish.' },
  { role: 'DEAN', label: 'Dean', short: 'Dean', can: 'Sees every department and its results. Read only.' },
  { role: 'HOD', label: 'Head of department', short: 'HOD', can: 'Follows the exams of the own department. Read only.' },
  { role: 'TEACHER', label: 'Teacher', short: 'Teacher', can: 'Uploads papers and enters marks for the subjects given to them.' },
];

export const roleLabel = (r: string): string => EXAM_ROLES.find(x => x.role === r)?.label ?? r;

export interface Dept { id: string; code: string; name: string; students: number; }
/** A department on the Departments page (the placement cell's branches: one list for both portals). usedBy empty = it can be deleted. */
export interface DepartmentRow { id: string; code: string; name: string; students: number; sections: number; subjects: number; usedBy: string[]; }
export interface Permissions { manageStaff: boolean; setup: boolean; runExams: boolean; uploadPaper: boolean; allDepartments: boolean; classTeacher: boolean; }
export interface SetupProgress { departments: number; sections: number; subjects: number; teachers: number; students: number; studentsMapped: number; }
export interface ExamMe {
  userId: string; fullName: string; email: string; role: ExamRole; roleLabel: string; designation?: string; collegeId: string; collegeName: string;
  departments: Dept[]; permissions: Permissions; setup: SetupProgress; dutyCount?: number;
}

export interface StaffRow {
  memberId: string; userId: string; fullName: string; email: string; role: ExamRole; roleLabel: string; designation?: string;
  departmentIds: string[]; departments: string[]; status: 'ACTIVE' | 'REVOKED'; lastLoginAt?: string; createdAt: string;
}
export interface StaffCreated { staff: StaffRow; temporaryPassword: string; }

export interface SectionView { id: string; branchId: string; branchCode: string; batchYear: number; name: string; students: number; }
export interface TeacherRef { memberId: string; name: string; }
export interface SubjectView { id: string; code: string; name: string; branchId?: string; branchCode?: string; semester?: number; active: boolean; teachers: TeacherRef[]; elective: boolean; registered: number; }
export interface SubjectRequest { code: string; name: string; branchId: string | null; semester: number | null; elective: boolean; }

export interface StudentRow {
  id: string; rollNumber: string; name: string; branchId: string; branchCode: string; batchYear: number; yearOfStudy: number; finalYear: boolean;
  sectionId?: string; sectionName?: string; semester?: number;
  /** The degree as the placement cell wrote it, how long this student's course is, and whether the examination office set that length. */
  degree?: string | null; courseYears: number; courseYearsSet: boolean;
}
/** years[1..8] = students in that year of study; passed = already passed out; finalYear = in the last year of their own course. */
export interface StudentSummary { total: number; years: number[]; finalYear: number; passed: number; programmes: { name: string; students: number }[]; }
/** The answer of the section sheet upload: checked first (dryRun), then saved. */
export interface SheetResult {
  dryRun: boolean; totalRows: number; validRows: number; updated: number; errorRows: number;
  errors: { row: number; field: string; message: string }[];
  preview: { row: number; roll: string; name: string; department: string; batchYear: number; section?: string; semester?: number }[];
}
export interface ExamSettings { academicYearStartMonth: number; }
export interface PageOf<T> { content: T[]; total: number; page: number; size: number; }
export interface AssignRequest { studentIds?: string[]; rolls?: string[]; sectionId?: string | null; semester?: number | null; clearSection?: boolean; clearSemester?: boolean; courseYears?: number | null; clearCourseYears?: boolean; }
export interface AssignResult { updated: number; skipped: string[]; }

/** "Final year", "3rd year" ... for the year of study the backend works out from the passing year; 0 = already passed out. */
export function yearLabel(s: Pick<StudentRow, 'yearOfStudy' | 'finalYear'>): string {
  if (s.yearOfStudy === 0) return 'Passed out';
  if (s.finalYear) return 'Final year';
  return ['', '1st year', '2nd year', '3rd year', '4th year'][s.yearOfStudy] ?? `${s.yearOfStudy}th year`;
}

// ---------------------------------------------------------------- exam rounds and papers
export type CycleKind = 'SESSIONAL_1' | 'SESSIONAL_2' | 'MID_SEMESTER' | 'END_SEMESTER' | 'PRE_FINAL' | 'OTHER';
export const CYCLE_KINDS: { kind: CycleKind; label: string }[] = [
  { kind: 'SESSIONAL_1', label: 'Sessional 1' }, { kind: 'SESSIONAL_2', label: 'Sessional 2' }, { kind: 'MID_SEMESTER', label: 'Mid semester' },
  { kind: 'END_SEMESTER', label: 'End semester' }, { kind: 'PRE_FINAL', label: 'Pre-final' }, { kind: 'OTHER', label: 'Other' },
];
export type CycleStatus = 'DRAFT' | 'PUBLISHED' | 'CLOSED';
export type PaperStatus = 'AWAITING_PAPER' | 'SUBMITTED' | 'APPROVED';

export interface CycleRow {
  id: string; name: string; kind: CycleKind; kindLabel: string; academicYear: string; status: CycleStatus; papers: number; approved: number;
  firstStart?: string; lastEnd?: string; publishedAt?: string;
}
export interface AudienceRule { branchId: string; batchYear: number; sectionIds: string[]; }
export interface AudienceView { branchId: string; branchCode: string; batchYear: number; sectionIds: string[]; sectionNames: string[]; }
export interface Proctoring { camera: boolean; voice: boolean; tabSwitch: boolean; screen: boolean; fullscreen: boolean; maxTabWarnings?: number | null; maxAiWarnings?: number | null; }
export interface PaperRequest { subjectId: string; startsAt: string; endsAt: string; audience: AudienceRule[]; proctoring: Proctoring; }
export interface PaperView {
  id: string; cycleId: string; subjectId: string; subjectCode: string; subjectName: string; startsAt: string; endsAt: string; durationMinutes?: number; maxMarks?: number;
  questions?: number; status: PaperStatus; reviewNote?: string; testId?: string; uploadedBy?: string; audience: AudienceView[]; students: number; proctoring: Proctoring;
  mine: boolean; canUpload: boolean; elective: boolean;
}
export interface CycleDetail { cycle: CycleRow; papers: PaperView[]; }
export interface PaperCount { paperId: string; subjectCode: string; students: number; }
export interface PublishCheck { ready: boolean; blockers: string[]; papers: PaperCount[]; totalStudents: number; }

export const PAPER_STATUS_LABEL: Record<PaperStatus, string> = { AWAITING_PAPER: 'Waiting for the paper', SUBMITTED: 'Waiting for approval', APPROVED: 'Approved' };

/** The three ready-made proctoring choices (the same ones the placement team's tests offer). */
export const PROCTOR_PRESETS: { key: 'strict' | 'standard' | 'light'; label: string; hint: string; value: Proctoring }[] = [
  { key: 'strict', label: 'Strict', hint: 'Camera, microphone, screen share, full screen and leaving the test', value: { camera: true, voice: true, tabSwitch: true, screen: true, fullscreen: true, maxTabWarnings: 2, maxAiWarnings: 5 } },
  { key: 'standard', label: 'Standard', hint: 'Screen share, full screen and leaving the test. No camera or microphone', value: { camera: false, voice: false, tabSwitch: true, screen: true, fullscreen: true, maxTabWarnings: 2, maxAiWarnings: null } },
  { key: 'light', label: 'Light', hint: 'Only leaving the test is recorded', value: { camera: false, voice: false, tabSwitch: true, screen: false, fullscreen: false, maxTabWarnings: 2, maxAiWarnings: null } },
];

export function proctorSummary(p: Proctoring): string {
  const parts = [p.camera && 'camera', p.voice && 'microphone', p.screen && 'screen share', p.fullscreen && 'full screen', p.tabSwitch && 'leaving the test'].filter(Boolean) as string[];
  return parts.length ? parts.join(', ') : 'No proctoring';
}

/** "CSE 2027 · A, B" / "IT 2027 · all sections" for the students a paper is for. */
export function audienceText(a: AudienceView): string {
  return `${a.branchCode} ${a.batchYear} · ${a.sectionNames.length ? 'Section ' + a.sectionNames.join(', ') : 'all sections'}`;
}

// ---------------------------------------------------------------- exam day: monitor, marks, results
export type { ExamMonitor, MonitorRow, MonitorStatus, ProctorLog, QuestionResult, ResultsOutcome, ReviewView } from '../student/services/prep.service';

/** One paper of a published round on the results page. */
export interface PaperResultRow {
  paperId: string; cycleId: string; subjectCode: string; subjectName: string; startsAt: string; endsAt: string; assigned: number; notStarted: number; inProgress: number;
  submitted: number; pendingReview: number; averagePercent?: number | null; locked: boolean; released: boolean;
}

// ---------------------------------------------------------------- classes, class teachers and electives
export interface ClassRow { sectionId: string; branchId: string; branchCode: string; batchYear: number; name: string; students: number; classTeacherId?: string; classTeacherName?: string; mine: boolean; }
export interface RegisteredStudent { id: string; rollNumber: string; name: string; branchCode: string; batchYear: number; sectionName?: string; }
export interface ClassStudent { studentId: string; rollNumber: string; name: string; registered: boolean; }
export interface ClassRegistration { subjectId: string; subjectCode: string; subjectName: string; sectionId: string; sectionLabel: string; students: ClassStudent[]; registered: number; }

// ---------------------------------------------------------------- notices, labs and seats
export type NoticeScope = 'ALL' | 'CYCLE' | 'PAPER' | 'RULES';
export interface NoticeFile { id: string; name: string; size: number; }
export interface NoticeRow { id: string; title: string; body: string; scope: NoticeScope; scopeLabel: string; recipients: number; read: number; files: NoticeFile[]; createdBy?: string; createdAt: string; }
export interface LabView { id: string; name: string; capacity: number; }
export interface SeatRow { studentId: string; rollNumber: string; name: string; sectionName?: string; labId?: string; labName?: string; seatNo?: number; }
export interface SeatingView { paperId: string; subjectCode: string; subjectName: string; startsAt: string; endsAt: string; students: SeatRow[]; labs: LabView[]; seated: number; unseated: number; sentAt?: string; }
export const fileSize = (b: number): string => b >= 1048576 ? (b / 1048576).toFixed(1) + ' MB' : Math.max(1, Math.round(b / 1024)) + ' KB';

// ---------------------------------------------------------------- control-room board (GET /exam/live/board)
/** One student of one paper. a attempt (absent = not started), n name, r roll, d dept index, p paper index, s status (N not started, W writing, I idle,
 *  T time up, S submitted), t left the test, c camera / voice events, k risk score, x auto-submitted, dl / la deadline and last activity (epoch seconds). */
export interface BoardCell { a?: string | null; n: string; r?: string; d: number; p: number; s: 'N' | 'W' | 'I' | 'T' | 'S'; t: number; c: number; k: number; x: boolean; dl?: number | null; la?: number | null;
  /** batch year, year of study (1 = first year ... 0 = passed out), in the final year of the course, index in Board.programmes (the degree as written) */
  b: number; y: number; f: boolean; g: number; }
export interface BoardPaper { id: string; code: string; name: string; cycle: string; startsAt: string; endsAt: string; phase: 'UPCOMING' | 'LIVE' | 'ENDED'; total: number; notStarted: number; writing: number; idle: number; submitted: number; flagged: number; }
export interface BoardDept { id: string; code: string; name: string; total: number; notStarted: number; writing: number; idle: number; submitted: number; flagged: number; }
export interface BoardEvent { at: string; paperId: string; attemptId: string; eventId: string; student: string; roll?: string; paper: string; kind: string; ai: boolean; shot: boolean; }
/** A paper near the board but not on it: about to start, or over. */
export interface BoardSlot { id: string; code: string; name: string; cycle: string; startsAt: string; endsAt: string; phase: 'UPCOMING' | 'LIVE' | 'ENDED'; }
export interface Board {
  serverNow: string; allDepartments: boolean; total: number; notStarted: number; writing: number; idle: number; submitted: number; flagged: number; watch: number; high: number;
  papers: BoardPaper[]; depts: BoardDept[]; programmes: string[]; cells: BoardCell[] | null; attention: BoardCell[]; leftPerMinute: number[]; cameraPerMinute: number[]; timeLeft: number[]; feed: BoardEvent[];
  /** 'live' (only what is being written now), 'all' (the window around it) or a paper id (the record of one paper). */
  scope?: string; slots?: BoardSlot[];
}

/** Students who joined after a round was published, and the papers they are missing from. */
export interface LatePaper { paperId: string; subjectCode: string; students: number; }
export interface LateView { cycleId: string; cycleName: string; students: number; papers: LatePaper[]; }
export interface LockOutcome { paperId: string; subjectCode: string; locked: boolean; alreadyLocked: boolean; reason: string | null; }
export interface TodayPaper { paperId: string; cycleId: string; cycleName: string; code: string; subject: string; startsAt: string; endsAt: string; students: number; state: 'UPCOMING' | 'LIVE' | 'ENDED'; }
export interface MarksPending { cycleId: string; cycleName: string; papers: number; }
export interface HomeTodo { today: TodayPaper[]; marksPending: MarksPending[]; withoutSection: number; waitingApproval: number; draftRounds: number; late: LateView[]; }

/** Invigilator duty, roll call and the staff messages. */
export interface DutyRow { id: string; labId: string; labName: string; memberId: string; memberName: string; roleLabel: string; startsAt: string; endsAt: string; note?: string | null; }
export interface DutyPaper { paperId: string; code: string; subject: string; startsAt: string; endsAt: string; seated: number; }
export interface MyDuty { id: string; labId: string; labName: string; startsAt: string; endsAt: string; note?: string | null; state: 'UPCOMING' | 'NOW' | 'DONE'; withYou: string[]; papers: DutyPaper[]; }
export interface RollRow { paperId: string; code: string; studentId: string; studentName: string; rollNumber: string; seatNo: number; roll: 'PRESENT' | 'ABSENT' | null; attempt: 'NOT_STARTED' | 'WRITING' | 'SUBMITTED'; }
export interface Roll { dutyId: string; labName: string; startsAt: string; endsAt: string; open: boolean; rows: RollRow[]; }
export interface CopyResult { copied: number; skipped: number; reasons: string[]; }
export type MsgKind = 'MESSAGE' | 'HELP' | 'CHECK' | 'ALERT';
export interface MsgPerson { userId: string; name: string; role: ExamRole; roleLabel: string; designation?: string | null; }
export interface MsgRow { id: string; threadId: string; kind: MsgKind; subject: string; body: string; senderName: string; senderRole?: string | null; category?: string | null; cycleId?: string | null; paperId?: string | null; labId?: string | null; studentId?: string | null; createdAt: string; read: boolean; replies: number; mine: boolean; }
export interface MsgItem { id: string; senderName: string; senderRole?: string | null; body: string; createdAt: string; mine: boolean; kind: MsgKind; }
export interface MsgTalk { threadId: string; subject: string; kind: MsgKind; items: MsgItem[]; }
export const HELP_KINDS: { value: string; label: string; icon: string }[] = [
  { value: 'NETWORK', label: 'Network or internet problem', icon: 'bi-wifi-off' },
  { value: 'POWER', label: 'Power or computer problem', icon: 'bi-plug' },
  { value: 'STUDENT', label: 'A student needs help', icon: 'bi-person-raised-hand' },
  { value: 'MALPRACTICE', label: 'Suspected malpractice', icon: 'bi-shield-exclamation' },
  { value: 'PAPER', label: 'Problem with the paper', icon: 'bi-file-earmark-x' },
  { value: 'OTHER', label: 'Something else', icon: 'bi-chat-dots' },
];
