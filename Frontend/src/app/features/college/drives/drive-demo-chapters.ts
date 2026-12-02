/** short: what fits under the number when all steps share one line. */
export interface DemoChapter { title: string; short: string; at: number; }

export const DEMO_VIDEO = 'videos/drive-demo.mp4';

/** The second at which each step's caption appears in the video. Update these when the video is recorded or encoded again. */
export const DEMO_CHAPTERS: DemoChapter[] = [
  { title: 'Create the drive', short: 'Create', at: 0 },
  { title: 'Check eligibility and publish', short: 'Publish', at: 44.75 },
  { title: 'Applications', short: 'Applications', at: 62 },
  { title: 'Shortlist', short: 'Shortlist', at: 88.75 },
  { title: 'Selection rounds', short: 'Rounds', at: 103.75 },
  { title: 'Interviews', short: 'Interviews', at: 154.25 },
  { title: 'Final results', short: 'Results', at: 205.5 },
  { title: 'Record offers', short: 'Offers', at: 232.75 },
  { title: 'Company access', short: 'Company', at: 258 },
  { title: 'Finish the drive', short: 'Finish', at: 269.75 },
];
