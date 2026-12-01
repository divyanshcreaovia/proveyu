import { matchStudents, offerCandidates } from './bulk-offer-form';
import { Application, Offer } from '../../../core/models/college.models';

const app = (id: string, status: Application['status'], name = 'Student ' + id, branch = 'COMP'): Application =>
  ({ id: 'a' + id, driveId: 'd', studentId: id, rollNumber: '22' + branch + id, studentName: name, email: id + '@x', branchCode: branch,
    batchYear: 2026, status, source: 'TPO', currentRound: 0, appliedAt: '' }) as Application;
const offer = (studentId: string, status: Offer['status']): Offer => ({ studentId, status }) as Offer;

describe('offerCandidates', () => {
  const apps = [app('1', 'SELECTED'), app('2', 'SELECTED'), app('3', 'APPLIED'), app('4', 'REJECTED'), app('5', 'WITHDRAWN')];
  it('keeps selected students who have no offer on the drive', () => {
    expect(offerCandidates(apps, [offer('2', 'OFFERED')], 'SELECTED').map(a => a.studentId)).toEqual(['1']);
  });
  it('lets a revoked offer be recorded again', () => {
    expect(offerCandidates(apps, [offer('2', 'REVOKED')], 'SELECTED').map(a => a.studentId)).toEqual(['1', '2']);
  });
  it('"all applicants" leaves out rejected and withdrawn', () => {
    expect(offerCandidates(apps, [], 'ALL').map(a => a.studentId)).toEqual(['1', '2', '3']);
  });
});

describe('matchStudents', () => {
  const list = [app('1', 'SELECTED', 'Divyansh Gupta', 'COMP'), app('2', 'SELECTED', 'Vedant Iyer', 'IT')];
  it('searches name, roll number and branch, all words', () => {
    expect(matchStudents(list, 'gupta comp', '').map(a => a.studentId)).toEqual(['1']);
    expect(matchStudents(list, '22it', '').map(a => a.studentId)).toEqual(['2']);
    expect(matchStudents(list, '', 'IT').map(a => a.studentId)).toEqual(['2']);
    expect(matchStudents(list, 'nobody', '')).toEqual([]);
  });
});
