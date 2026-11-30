import { useEffect, useMemo, useState } from "react";
import { Pressable, Text, TextInput, View } from "react-native";
import { Stack, useLocalSearchParams } from "expo-router";
import { Ionicons } from "@expo/vector-icons";
import { Bar, Body, Btn, Card, Chip, Eyebrow, Pill, Row, Screen, Title } from "../../src/ui/kit";
import { c } from "../../src/ui/theme";
import { useApp, useCollection } from "../../src/state/AppProvider";
import { condensedPercent, getBook, readMinutes, wordsOf } from "../../src/data/books";
import { nextUnread, percentDone, toggleDone, type Progress } from "../../src/lib/book-progress";
import type { Doc } from "../../src/db/store";

const SIZES = [15, 17, 19, 22] as const;
type ReaderNote = Doc & { bookId: string; chapterId: string; text: string };
type Bookmark = Doc & { bookId: string; chapterId: string };

export default function BookScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { store } = useApp();
  const book = getBook(String(id));
  const { items: progressRows } = useCollection<Doc & Progress>("book-progress");
  const { items: notes } = useCollection<ReaderNote>("book-notes");
  const { items: bookmarks } = useCollection<Bookmark>("bookmarks");
  const progress = progressRows.find((i) => i.id === book?.id);
  const [open, setOpen] = useState<string | null>(null);
  const [size, setSize] = useState<number>(17);
  const [noteDraft, setNoteDraft] = useState("");
  const [noteStatus, setNoteStatus] = useState("");
  useEffect(() => { void store.getMeta("reader.size").then((v) => { const n = Number(v); if ((SIZES as readonly number[]).includes(n)) setSize(n); }); }, [store]);
  const ids = useMemo(() => book?.chapters.map((ch) => ch.id) ?? [], [book]);
  const currentNote = notes.find((n) => n.bookId === book?.id && n.chapterId === open);
  const currentBookmark = bookmarks.find((b) => b.bookId === book?.id && b.chapterId === open);
  useEffect(() => { setNoteDraft(currentNote?.text ?? ""); setNoteStatus(""); }, [currentNote?.updatedAt, open]);

  if (!book) return <Screen><Stack.Screen options={{ title: "Book" }} /><Title>Book not found</Title><Body muted>This book is not in your library.</Body></Screen>;
  const pct = percentDone(progress, ids);
  const cp = condensedPercent(book);
  const idx = open ? ids.indexOf(open) : -1;
  const chapter = idx >= 0 ? book.chapters[idx] : null;
  async function saveProgress(next: Progress) { await store.put("book-progress", next); }
  const openChapter = (cid: string) => { setOpen(cid); void saveProgress({ id: book!.id, done: progress?.done ?? [], last: cid }); };
  const changeSize = (n: number) => { setSize(n); void store.setMeta("reader.size", String(n)); };
  async function saveNote() {
    if (!chapter) return;
    const existing = notes.find((n) => n.bookId === book!.id && n.chapterId === chapter.id);
    if (!noteDraft.trim()) { setNoteStatus("Write a note before saving."); return; }
    await store.put("book-notes", { id: existing?.id ?? `${book!.id}:${chapter.id}`, bookId: book!.id, chapterId: chapter.id, text: noteDraft.trim() });
    setNoteStatus("Your note is saved on this device.");
  }
  async function toggleBookmark() {
    if (!chapter) return;
    if (currentBookmark) await store.remove("bookmarks", currentBookmark.id);
    else await store.put("bookmarks", { id: `${book!.id}:${chapter.id}`, bookId: book!.id, chapterId: chapter.id });
  }

  if (chapter) {
    const isDone = progress?.done.includes(chapter.id) ?? false;
    return (
      <Screen>
        <Stack.Screen options={{ title: book.title }} />
        <Pressable accessibilityRole="button" accessibilityLabel="Back to chapters" onPress={() => setOpen(null)} style={{ flexDirection: "row", alignItems: "center", gap: 5, marginBottom: 14 }}>
          <Ionicons name="chevron-back" size={18} color={c.accent} /><Text style={{ color: c.accent, fontWeight: "800" }}>All chapters</Text>
        </Pressable>
        <Eyebrow>{chapter.part ?? book.author}</Eyebrow>
        <Text accessibilityRole="header" style={{ color: c.text, fontSize: 27, fontWeight: "800", letterSpacing: -0.5, lineHeight: 34, marginBottom: 12 }}>{chapter.title}</Text>
        <Row wrap style={{ marginBottom: 14 }}>
          <Pill label={`${idx + 1} / ${ids.length}`} />
          <Pill label={`${readMinutes([chapter])} min`} />
          <Chip label={currentBookmark ? "Bookmarked" : "Bookmark"} on={!!currentBookmark} onPress={() => void toggleBookmark()} />
        </Row>
        <Row wrap style={{ marginBottom: 16 }}>
          <Body muted style={{ fontSize: 12 }}>Reading size</Body>
          {SIZES.map((n, i) => <Chip key={n} label={["A", "A+", "A++", "A+++" ][i]} on={size === n} onPress={() => changeSize(n)} />)}
        </Row>
        {chapter.tool ? <Card tone="accent"><Eyebrow>Framework / tool</Eyebrow><Body style={{ color: c.text, fontWeight: "800", fontSize: 17 }}>{chapter.tool}</Body></Card> : null}
        <View style={{ backgroundColor: c.surface, borderWidth: 1, borderColor: c.line, borderRadius: 18, paddingHorizontal: 18, paddingVertical: 20, marginBottom: 14 }}>
          {chapter.body.map((para, i) => <Text key={i} selectable style={{ color: c.text, fontFamily: "serif", fontSize: size, lineHeight: Math.round(size * 1.78), marginBottom: i === chapter.body.length - 1 ? 0 : 19 }}>{para}</Text>)}
        </View>
        {chapter.keyIdeas?.length ? <Card tone="accent">
          <Eyebrow>Key ideas to remember</Eyebrow>
          {chapter.keyIdeas.map((idea, i) => <Row key={i} style={{ alignItems: "flex-start", marginTop: 8 }}><Text style={{ color: c.accent, fontWeight: "900" }}>•</Text><Body style={{ flex: 1, color: c.text }}>{idea}</Body></Row>)}
        </Card> : null}
        {chapter.example ? <Card><Eyebrow>Worked example</Eyebrow><Body style={{ color: c.text }}>{chapter.example}</Body></Card> : null}
        {chapter.exercise ? <Card tone="warn"><Eyebrow>Put it into practice</Eyebrow><Body style={{ color: c.text }}>{chapter.exercise}</Body></Card> : null}
        {chapter.reflection ? <Card><Eyebrow>Reflection</Eyebrow><Body style={{ color: c.text, fontStyle: "italic" }}>{chapter.reflection}</Body></Card> : null}
        <Card>
          <Eyebrow>Your private reading notes</Eyebrow>
          <Body muted style={{ fontSize: 12, marginBottom: 9 }}>Capture your own examples, questions and decisions. Notes stay in your local LIFEOS library.</Body>
          <TextInput value={noteDraft} onChangeText={setNoteDraft} multiline textAlignVertical="top" placeholder="What stood out? How will you apply it?" placeholderTextColor={c.muted} style={{ minHeight: 110, borderWidth: 1, borderColor: c.line, borderRadius: 12, padding: 12, color: c.text, backgroundColor: c.surface2, fontSize: 15, lineHeight: 22 }} />
          <Btn small label="Save my note" onPress={() => void saveNote()} />
          {noteStatus ? <Body muted style={{ fontSize: 12, marginTop: 7 }}>{noteStatus}</Body> : null}
        </Card>
        <Btn label={isDone ? "Completed · tap to undo" : "Mark chapter as read"} kind={isDone ? "secondary" : "primary"} onPress={() => void saveProgress(toggleDone(progress, book!.id, chapter.id))} />
        <Row style={{ marginTop: 12, justifyContent: "space-between" }}>
          <Btn small kind="secondary" label="Previous" disabled={idx === 0} onPress={() => openChapter(ids[idx - 1])} />
          <Btn small kind="secondary" label="Next chapter" disabled={idx === ids.length - 1} onPress={() => openChapter(ids[idx + 1])} />
        </Row>
      </Screen>
    );
  }

  const resumeId = nextUnread(progress, ids);
  let lastPart = "";
  return (
    <Screen>
      <Stack.Screen options={{ title: book.title }} />
      <Eyebrow>{book.author}</Eyebrow>
      <Title sub={book.tagline}>{book.title}</Title>
      <Card tone={book.kind === "condensed" ? "accent" : undefined}>
        <Row wrap style={{ marginBottom: 9 }}>
          <Pill label={`${wordsOf(book.chapters).toLocaleString()} words`} />
          <Pill label={`${readMinutes(book.chapters)} min read`} />
          {cp !== null ? <Pill label={`≈${cp}% of ${book.fullWords?.toLocaleString()} words`} tone="ok" /> : <Pill label="Original study edition" tone="info" />}
        </Row>
        <Body muted style={{ fontSize: 13, marginBottom: 12 }}>{book.note}</Body>
        <Bar value={pct} />
        <Body muted style={{ fontSize: 12, marginTop: 7, marginBottom: 10 }}>{pct}% of chapters completed</Body>
        <Btn label={pct === 0 ? "Start reading" : pct === 100 ? "Read again" : "Continue reading"} onPress={() => openChapter(pct === 100 ? ids[0] : (progress?.last && !(progress.done ?? []).includes(progress.last) ? progress.last : resumeId ?? ids[0]))} />
      </Card>
      {book.chapters.map((ch, i) => {
        const showPart = ch.part && ch.part !== lastPart; if (ch.part) lastPart = ch.part;
        const done = progress?.done.includes(ch.id) ?? false;
        const savedBookmark = bookmarks.some((b) => b.bookId === book.id && b.chapterId === ch.id);
        const savedNote = notes.some((n) => n.bookId === book.id && n.chapterId === ch.id);
        return (
          <View key={ch.id}>
            {showPart ? <View style={{ marginTop: 12, marginBottom: 7 }}><Eyebrow>{ch.part}</Eyebrow></View> : null}
            <Pressable accessibilityRole="button" accessibilityLabel={`${ch.title}${done ? ", read" : ""}`} onPress={() => openChapter(ch.id)} style={({ pressed }) => ({ opacity: pressed ? 0.82 : 1 })}>
              <Card style={{ marginBottom: 8, paddingVertical: 14 }}>
                <Row style={{ gap: 10 }}>
                  <Ionicons name={done ? "checkmark-circle" : "book-outline"} size={22} color={done ? c.accent : c.muted} />
                  <View style={{ flex: 1, gap: 4 }}>
                    <Body style={{ color: c.text, fontWeight: "800" }}>{i + 1}. {ch.title}</Body>
                    <Text numberOfLines={2} style={{ color: c.muted, fontSize: 12, lineHeight: 17 }}>{ch.body[0]}</Text>
                    <Row wrap>
                      {ch.tool ? <Pill label="Framework" /> : null}
                      {ch.exercise ? <Pill label="Exercise" tone="info" /> : null}
                      {savedBookmark ? <Pill label="Bookmarked" tone="ok" /> : null}
                      {savedNote ? <Pill label="Has note" /> : null}
                    </Row>
                  </View>
                  <Ionicons name="chevron-forward" size={18} color={c.muted} />
                </Row>
              </Card>
            </Pressable>
          </View>
        );
      })}
    </Screen>
  );
}
