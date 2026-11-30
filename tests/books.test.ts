import { describe, expect, it } from "vitest";
import { BOOKS, condensedPercent, getBook, wordsOf } from "../src/data/books";
import { nextUnread, percentDone, toggleDone } from "../src/lib/book-progress";

describe("book library", () => {
  it("has all eight requested books with unique ids", () => {
    expect(BOOKS.map((b) => b.id)).toEqual(["inner-edge", "48-laws", "talk-to-anyone", "atomic-habits", "rich-dad", "eat-that-frog", "how-to-win-friends", "four-agreements"]);
    for (const b of BOOKS) {
      const ids = b.chapters.map((c) => c.id);
      expect(new Set(ids).size).toBe(ids.length);
      for (const ch of b.chapters) { expect(ch.title.length).toBeGreaterThan(2); expect(ch.body.length).toBeGreaterThan(0); expect(ch.body.every((p) => p.trim().length > 0)).toBe(true); }
    }
  });
  it("The Inner Edge condensed edition is about 7% of the full text", () => {
    const b = getBook("inner-edge")!;
    const pct = condensedPercent(b)!;
    expect(pct).toBeGreaterThan(6.5); expect(pct).toBeLessThan(8);
    expect(b.chapters.some((c) => c.id === "ninety")).toBe(true);
    for (const part of ["Part I", "Part II", "Part III", "Part IV", "Part V"]) expect(b.chapters.some((c) => c.part?.startsWith(part))).toBe(true);
  });
  it("covers all 48 laws exactly once", () => {
    const text = getBook("48-laws")!.chapters.flatMap((c) => c.body).join("\n");
    for (let n = 1; n <= 48; n += 1) expect(text.match(new RegExp(`(^|\\n)${n}\\. `))).not.toBeNull();
    expect((text.match(/(^|\n)\d+\. /g) ?? []).length).toBe(48);
  });
  it("covers the four agreements and the four laws of habit change", () => {
    const fa = getBook("four-agreements")!.chapters.map((c) => c.title).join(" ");
    for (const t of ["impeccable", "personally", "assumptions", "best"]) expect(fa.toLowerCase()).toContain(t);
    const ah = getBook("atomic-habits")!.chapters.map((c) => c.title).join(" ");
    for (const t of ["obvious", "attractive", "easy", "satisfying"]) expect(ah.toLowerCase()).toContain(t);
  });
  it("includes practical, substantial original study guides for the added titles", () => {
    for (const id of ["rich-dad", "eat-that-frog", "how-to-win-friends"]) {
      const book = getBook(id)!;
      expect(book.chapters.length).toBeGreaterThanOrEqual(5);
      expect(book.chapters.reduce((n, ch) => n + ch.body.join(" ").split(/\s+/).length, 0)).toBeGreaterThan(400);
      expect(book.chapters.some((ch) => Boolean(ch.exercise))).toBe(true);
    }
  });
  it("notes books make no percentage claim", () => { expect(condensedPercent(getBook("atomic-habits")!)).toBeNull(); expect(wordsOf(getBook("atomic-habits")!.chapters)).toBeGreaterThan(300); });
});

describe("reading progress", () => {
  const ids = ["a", "b", "c"];
  it("toggles chapters and computes percent and resume point", () => {
    let p = toggleDone(undefined, "x", "a");
    expect(p.done).toEqual(["a"]); expect(percentDone(p, ids)).toBe(33); expect(nextUnread(p, ids)).toBe("b");
    p = toggleDone(p, "x", "b"); p = toggleDone(p, "x", "c");
    expect(percentDone(p, ids)).toBe(100); expect(nextUnread(p, ids)).toBe("a");
    p = toggleDone(p, "x", "a");
    expect(p.done).not.toContain("a"); expect(percentDone(p, ids)).toBe(67);
  });
  it("handles empty books", () => { expect(percentDone(undefined, [])).toBe(0); });
});
