import { TODO_COPY } from './todo-card';

describe('dashboard tasks in plain words', () => {
  it('has words for every task the server can send', () => {
    ['interviewsToday', 'interviewsToClose', 'resultsPending', 'nocWaiting', 'offersWaiting', 'documentsToVerify', 'deadlinesSoon', 'draftDrives', 'followUps']
      .forEach(key => expect(TODO_COPY[key]?.help).toBeTruthy());
  });

  it('counts one and many correctly', () => {
    expect(TODO_COPY['draftDrives'].title(1)).toBe('1 drive students cannot see yet');
    expect(TODO_COPY['followUps'].title(2)).toBe('Follow up with 2 companies');
  });
});
