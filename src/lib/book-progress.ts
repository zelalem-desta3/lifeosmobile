export type Progress = { id: string; done: string[]; last?: string };

export function toggleDone(p: Progress | undefined, bookId: string, chapterId: string): Progress {
  const done = new Set(p?.done ?? []);
  if (done.has(chapterId)) done.delete(chapterId); else done.add(chapterId);
  return { id: bookId, done: [...done], last: chapterId };
}
export const percentDone = (p: Progress | undefined, chapterIds: string[]): number => {
  if (!chapterIds.length) return 0;
  const set = new Set(p?.done ?? []);
  return Math.round((chapterIds.filter((id) => set.has(id)).length / chapterIds.length) * 100);
};
export const nextUnread = (p: Progress | undefined, chapterIds: string[]): string | undefined => {
  const set = new Set(p?.done ?? []);
  return chapterIds.find((id) => !set.has(id)) ?? chapterIds[0];
};
