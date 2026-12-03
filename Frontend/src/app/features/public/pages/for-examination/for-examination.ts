import { Component, ViewEncapsulation } from '@angular/core';
import { RouterModule } from '@angular/router';
import { ScrollAnimate } from '../../scroll-animate';
import { Faq } from '../home/home';

/** Public page: the Campus Examination portal for the examination department of a college. */
@Component({
  selector: 'app-for-examination',
  imports: [RouterModule, ScrollAnimate],
  templateUrl: './for-examination.html',
  styleUrl: './for-examination.scss',
  encapsulation: ViewEncapsulation.None,
})
export class ForExamination {
  readonly stats = [
    { n: '5', t: 'roles, one portal', s: 'Head, coordinator, dean, HOD, teacher' },
    { n: '1 click', t: 'to publish a round', s: 'To every student it is meant for' },
    { n: '3', t: 'proctoring checks', s: 'Camera, voice and tab switch, per paper' },
    { n: 'Zero', t: 're-uploading of students', s: 'They come from the placement cell' },
  ];

  readonly features = [
    { icon: 'bi-calendar-check', title: 'Exam rounds', text: 'Sessional 1 and 2, mid semester, end semester, pre-final. One round holds a paper for each subject.' },
    { icon: 'bi-patch-check', title: 'Maker and checker', text: 'The subject teacher uploads the paper. The coordinator or head approves it or sends it back with a note.' },
    { icon: 'bi-exclamation-triangle', title: 'Clash check', text: 'Before publishing, the portal finds students who have two papers at the same time, and says which.' },
    { icon: 'bi-send-check', title: 'Publish in one click', text: 'The audience is fixed at that moment. Students see the exam in their own portal and are told.' },
    { icon: 'bi-camera-video', title: 'Proctoring you choose', text: 'Camera, voice, tab switch, screen share and full screen: switched on per paper. Nothing is asked of students when it is off.' },
    { icon: 'bi-pc-display', title: 'Labs and seating', text: 'Pick the labs and arrange seats in roll-number order. Students see where to sit.' },
    { icon: 'bi-megaphone', title: 'Notices and reminders', text: 'Send notices with files to a chosen audience. Reminders go out on their own before each exam.' },
    { icon: 'bi-activity', title: 'Live monitor', text: 'See who started, who is writing and who has not come. Give a student extra time with one click.' },
    { icon: 'bi-lock', title: 'Marks, lock and release', text: 'Mark written answers, lock the marks of a paper, then release results. Students see nothing before that.' },
  ];

  readonly steps = [
    { t: 'Set up once', s: 'Departments, sections, subjects, electives, class teachers' },
    { t: 'Plan a round', s: 'A paper for each subject, with date, time and audience' },
    { t: 'Teachers upload', s: 'Each teacher for their own subject only' },
    { t: 'Coordinator approves', s: 'Or sends back with a note' },
    { t: 'Publish', s: 'Clash check, then one click' },
    { t: 'Exam day', s: 'Students write in their own portal, you watch live' },
    { t: 'Results', s: 'Marks, lock, release, download' },
  ];

  readonly roles = [
    { icon: 'bi-person-gear', name: 'Examination head', text: 'Runs the department: staff, setup, schedule, approval, publishing and results.' },
    { icon: 'bi-clipboard-check', name: 'Examination coordinator', text: 'The day-to-day work: setup, schedule, approve papers, publish, run the exam day.' },
    { icon: 'bi-bank', name: 'Dean', text: 'Sees every department and its results. Read only.' },
    { icon: 'bi-diagram-2', name: 'Head of department', text: 'Follows the exams of their own department. Read only.' },
    { icon: 'bi-pencil-square', name: 'Teacher', text: 'Uploads papers and enters marks for the subjects given to them, and for the class they teach.' },
  ];

  readonly safety = [
    { icon: 'bi-buildings', title: 'Every college is separate', text: 'One college can never read or change the exams of another. We tested this across colleges, on reads and on writes.' },
    { icon: 'bi-person-lock', title: 'Each role sees its own part', text: 'A teacher reaches only their subjects, a HOD only their department. The server checks it, not just the screen.' },
    { icon: 'bi-door-closed', title: 'Access ends at once', text: 'Remove a staff member and their session stops working immediately. Accounts are created by ProveYu or the examination head; there is no public sign-up.' },
  ];

  readonly faqs: Faq[] = [
    { q: 'Who gets an Examination portal account?', a: 'The examination department of a college on ProveYu. The platform admin creates the Examination Head; the head then adds the rest of the staff. There is no public sign-up.' },
    { q: 'Do we upload our students again?', a: 'No. Students come from your placement cell’s records. You only put them in sections and a semester.' },
    { q: 'Where do students take the exam?', a: 'In their own ProveYu student portal, under Examinations, with the proctoring you chose for that paper.' },
    { q: 'Is camera and microphone always on?', a: 'No. Only when you switch camera or voice on for a paper. If both are off, students are not asked for them.' },
    { q: 'Can a teacher change a paper after approval?', a: 'Not on their own. A published round has to be withdrawn first, and that is only possible before a student starts a paper.' },
    { q: 'Do the placement team see these exams?', a: 'No. Exam papers stay out of the placement tests lists. They are managed only in the Examination portal.' },
  ];
}
