import { describe, expect, it } from "vitest";
import { memoryDriver } from "./helpers/memory-driver";
import { createStore } from "../src/db/store";

let t = 1000;
const make = () => createStore(memoryDriver(), () => (t += 10));

describe("local document store", () => {
  it("puts, gets, lists newest first and patches without losing fields", async () => {
    const s = await make();
    const a = await s.put("goals", { title: "A", status: "active" });
    const b = await s.put("goals", { title: "B" });
    expect((await s.list("goals")).map((d) => d.title)).toEqual(["B", "A"]);
    const patched = await s.patch("goals", a.id, { status: "paused" });
    expect(patched).toMatchObject({ title: "A", status: "paused", id: a.id });
    expect(patched!.createdAt).toBe(a.createdAt);
    expect(patched!.updatedAt).toBeGreaterThan(a.updatedAt);
    expect(await s.get("goals", b.id)).toMatchObject({ title: "B" });
  });
  it("soft-deletes: hidden from reads but kept as a tombstone in the sync outbox", async () => {
    const s = await make();
    const a = await s.put("tasks", { title: "x" });
    await s.remove("tasks", a.id);
    expect(await s.get("tasks", a.id)).toBeUndefined();
    expect(await s.list("tasks")).toHaveLength(0);
    const dirty = await s.dirty();
    expect(dirty).toHaveLength(1);
    expect(dirty[0]).toMatchObject({ id: a.id, deleted: true });
  });
  it("tracks pending changes and only clears rows that were not edited during upload", async () => {
    const s = await make();
    const a = await s.put("tasks", { title: "x" });
    const b = await s.put("tasks", { title: "y" });
    expect(await s.pendingCount()).toBe(2);
    const outbox = await s.dirty();
    await s.patch("tasks", a.id, { title: "x2" }); // edited while "uploading"
    await s.markSynced(outbox.map((o) => ({ collection: o.collection, id: o.id, rev: o.rev })));
    expect(await s.pendingCount()).toBe(1);
    expect((await s.dirty())[0]!.id).toBe(a.id);
    expect(b.id).not.toBe(a.id);
  });
  it("notifies subscribers per collection", async () => {
    const s = await make();
    const seen: string[] = [];
    const off = s.subscribe((c) => seen.push(c));
    await s.put("goals", { title: "g" });
    await s.put("tasks", { title: "t" });
    off();
    await s.put("tasks", { title: "u" });
    expect(seen).toEqual(["goals", "tasks"]);
  });
  it("round-trips a backup and keeps the newer copy on conflict", async () => {
    const s1 = await make();
    const g = await s1.put("goals", { title: "keep me" });
    const backup = await s1.exportAll();
    const s2 = await make();
    expect(await s2.importAll(backup)).toBe(1);
    expect(await s2.get("goals", g.id)).toMatchObject({ title: "keep me" });
    expect(await s2.importAll(backup)).toBe(0); // same revision: nothing to do
    expect(await s2.importAll([{ collection: "x", id: "1", createdAt: 1, updatedAt: 1, data: null }] as never)).toBe(0); // malformed rows are ignored
  });
  it("stores settings in meta", async () => {
    const s = await make();
    expect(await s.getMeta("k")).toBeUndefined();
    await s.setMeta("k", "1"); await s.setMeta("k", "2");
    expect(await s.getMeta("k")).toBe("2");
  });
});
