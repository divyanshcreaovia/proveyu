import { byCompany } from './interviews';
import { canRemind } from '../services/interview-schedule.service';
import { Slot } from '../../../core/models/college.models';

const slot = (id: string, companyName: string, time: string, status: Slot['status'] = 'SCHEDULED'): Slot =>
  ({ id, driveId: 'd', companyName, applicationId: 'a' + id, startsAt: `2026-11-25T${time}:00Z`, endsAt: `2026-11-25T${time}:00Z`, status, rescheduleCount: 0 });

describe('byCompany', () => {
  it('gives one entry per company with its students in time order', () => {
    const out = byCompany([slot('2', 'Accenture', '10:00'), slot('3', 'TCS', '09:00'), slot('1', 'Accenture', '09:30')]);
    expect(out.map(c => [c.name, c.slots.map(s => s.id)])).toEqual([['TCS', ['3']], ['Accenture', ['1', '2']]]);
  });
  it('marks a company cancelled or completed only when no slot is still scheduled', () => {
    expect(byCompany([slot('1', 'A', '09:00', 'CANCELLED'), slot('2', 'A', '10:00')])[0].status).toBe('SCHEDULED');
    expect(byCompany([slot('1', 'A', '09:00', 'CANCELLED'), slot('2', 'A', '10:00', 'COMPLETED')])[0].status).toBe('COMPLETED');
    expect(byCompany([slot('1', 'A', '09:00', 'CANCELLED')])[0].status).toBe('CANCELLED');
  });
});

describe('canRemind', () => {
  const now = Date.parse('2026-11-25T09:00:00Z');
  it('is true only for a scheduled interview still ahead', () => {
    expect(canRemind(slot('1', 'A', '09:30'), now)).toBe(true);
    expect(canRemind(slot('1', 'A', '08:30'), now)).toBe(false);
    expect(canRemind(slot('1', 'A', '09:30', 'CANCELLED'), now)).toBe(false);
  });
});
