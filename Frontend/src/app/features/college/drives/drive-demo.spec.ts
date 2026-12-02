import { chapterAt } from './drive-demo';
import { DEMO_CHAPTERS } from './drive-demo-chapters';

describe('drive demo steps', () => {
  it('are in order and start at the beginning', () => {
    expect(DEMO_CHAPTERS[0].at).toBe(0);
    DEMO_CHAPTERS.slice(1).forEach((c, i) => expect(c.at).toBeGreaterThan(DEMO_CHAPTERS[i].at));
  });

  it('highlights the step that is playing', () => {
    const steps = [{ title: 'a', short: 'a', at: 0 }, { title: 'b', short: 'b', at: 10 }, { title: 'c', short: 'c', at: 20 }];
    expect(chapterAt(steps, 0)).toBe(0);
    expect(chapterAt(steps, 9)).toBe(0);
    expect(chapterAt(steps, 10)).toBe(1);
    expect(chapterAt(steps, 500)).toBe(2);
  });
});
