import { Drive } from '../../../core/models/college.models';
import { driveNextStep, driveStage } from './drive-detail';

const drive = (status: Drive['status'], counts: Record<string, number> = {}, extra: Partial<Drive> = {}) =>
  ({ status, applicationCounts: counts, roundsCount: 1, offersCount: 0, ...extra }) as Drive;

describe('drive next step', () => {
  it('walks a drive from draft to complete', () => {
    expect(driveNextStep(drive('DRAFT'))?.tab).toBe('Eligibility');
    expect(driveNextStep(drive('PUBLISHED'))?.tab).toBe('Eligibility');
    expect(driveNextStep(drive('PUBLISHED', { APPLIED: 4 }, { roundsCount: 0 }))?.tab).toBe('Rounds');
    expect(driveNextStep(drive('PUBLISHED', { APPLIED: 4 }))?.tab).toBe('Applicants');
    expect(driveNextStep(drive('PUBLISHED', { SHORTLISTED: 3 }))?.text).toContain('Start round 1 with 3');
    expect(driveNextStep(drive('ONGOING', { IN_PROCESS: 2 }))?.tab).toBe('Rounds');
    expect(driveNextStep(drive('ONGOING', { SELECTED: 2 }, { offersCount: 1 }))?.text).toContain('offers for 1');
    expect(driveNextStep(drive('ONGOING', { SELECTED: 2 }, { offersCount: 2 }))?.text).toContain('Complete drive');
    expect(driveNextStep(drive('COMPLETED'))).toBeNull();
  });

  it('marks the stage reached', () => {
    expect(driveStage(drive('DRAFT'))).toBe(0);
    expect(driveStage(drive('PUBLISHED'))).toBe(1);
    expect(driveStage(drive('ONGOING', { IN_PROCESS: 1 }))).toBe(2);
    expect(driveStage(drive('ONGOING', { SELECTED: 1 }))).toBe(3);
    expect(driveStage(drive('COMPLETED'))).toBe(4);
  });
});
