/**
 * Tiny, dependency-free, XSS-safe Markdown parser for AI Coach replies.
 *
 * It produces a plain AST (never HTML strings), so the renderer can build React
 * elements directly and never needs dangerouslySetInnerHTML. Only http(s) and
 * mailto links are ever emitted. Supported: headings, paragraphs, nested
 * bullet / numbered lists (`*`, `-`, `+`, `•`, `1.`), bold, italic, inline code,
 * fenced code, block quotes, horizontal rules, simple pipe tables and links.
 */

export type Inline =
  | { t: "text"; v: string }
  | { t: "strong"; c: Inline[] }
  | { t: "em"; c: Inline[] }
  | { t: "code"; v: string }
  | { t: "link"; href: string; c: Inline[] }
  | { t: "br" };

export type ListItem = { c: Inline[]; children: Block[] };
export type Block =
  | { t: "p"; c: Inline[] }
  | { t: "h"; level: 1 | 2 | 3 | 4; c: Inline[] }
  | { t: "list"; ordered: boolean; items: ListItem[] }
  | { t: "quote"; c: Block[] }
  | { t: "code"; lang?: string; v: string }
  | { t: "hr" }
  | { t: "table"; head: Inline[][]; rows: Inline[][][] };

const MAX_DEPTH = 6;
const ESCAPABLE = /[\\`*_{}\[\]()#+\-.!|>~]/;
const SAFE_LINK = /^\[([^\]\n]+)\]\(((?:https?:\/\/|mailto:)[^\s)]+)\)/;
const AUTO_LINK = /^https?:\/\/[^\s<>]*[^\s<>.,;:!?'")\]]/;

export function parseInline(src: string, depth = 0): Inline[] {
  const out: Inline[] = [];
  let buf = "";
  let i = 0;
  const flush = () => { if (buf) { out.push({ t: "text", v: buf }); buf = ""; } };

  while (i < src.length) {
    const ch = src.charAt(i);

    if (ch === "\\" && i + 1 < src.length && ESCAPABLE.test(src.charAt(i + 1))) { buf += src.charAt(i + 1); i += 2; continue; }

    if (ch === "`") {
      const end = src.indexOf("`", i + 1);
      if (end > i + 1) { flush(); out.push({ t: "code", v: src.slice(i + 1, end) }); i = end + 1; continue; }
    }

    if (depth < MAX_DEPTH && (src.startsWith("**", i) || src.startsWith("__", i))) {
      const marker = src.slice(i, i + 2);
      const end = src.indexOf(marker, i + 2);
      if (end > i + 2 && !/^\s/.test(src.charAt(i + 2))) {
        flush(); out.push({ t: "strong", c: parseInline(src.slice(i + 2, end), depth + 1) }); i = end + 2; continue;
      }
    }

    if (depth < MAX_DEPTH && (ch === "*" || ch === "_")) {
      const prev = i > 0 ? src.charAt(i - 1) : " ";
      const next = i + 1 < src.length ? src.charAt(i + 1) : " ";
      const opensWord = ch === "*" || !/[A-Za-z0-9]/.test(prev);
      if (!/\s/.test(next) && next !== ch && opensWord) {
        let end = i + 1;
        let found = -1;
        while ((end = src.indexOf(ch, end)) !== -1) {
          const before = src.charAt(end - 1);
          const after = end + 1 < src.length ? src.charAt(end + 1) : " ";
          if (!/\s/.test(before) && (ch === "*" || !/[A-Za-z0-9]/.test(after)) && after !== ch) { found = end; break; }
          end += 1;
        }
        if (found > i + 1) { flush(); out.push({ t: "em", c: parseInline(src.slice(i + 1, found), depth + 1) }); i = found + 1; continue; }
      }
    }

    if (ch === "[") {
      const m = SAFE_LINK.exec(src.slice(i));
      if (m) { flush(); out.push({ t: "link", href: m[2] ?? "", c: parseInline(m[1] ?? "", depth + 1) }); i += m[0].length; continue; }
    }

    if (ch === "h" && (src.startsWith("http://", i) || src.startsWith("https://", i))) {
      const m = AUTO_LINK.exec(src.slice(i));
      if (m) { flush(); out.push({ t: "link", href: m[0], c: [{ t: "text", v: m[0] }] }); i += m[0].length; continue; }
    }

    if (ch === "\n") { flush(); out.push({ t: "br" }); i += 1; continue; }

    buf += ch; i += 1;
  }
  flush();
  return out;
}

type RawListLine = { indent: number; ordered: boolean; text: string };
const LIST_RE = /^(\s*)([*+\-•]|\d{1,3}[.)])\s+(.*)$/;
const HR_RE = /^\s{0,3}(?:(?:\*\s*){3,}|(?:-\s*){3,}|(?:_\s*){3,})$/;
const HEADING_RE = /^\s{0,3}(#{1,6})\s+(.*?)\s*#*\s*$/;
const FENCE_RE = /^\s{0,3}(```|~~~)\s*([\w+-]*)\s*$/;
const TABLE_SEP_RE = /^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)*\|?\s*$/;

function indentOf(line: string): number { return line.match(/^[ \t]*/)![0].replace(/\t/g, "    ").length; }
function splitRow(line: string): string[] {
  const trimmed = line.trim().replace(/^\|/, "").replace(/\|$/, "");
  return trimmed.split("|").map((cell) => cell.trim());
}

function buildList(lines: RawListLine[], depth = 0): Block {
  const first = lines[0]!;
  const base = first.indent;
  const ordered = first.ordered;
  const items: ListItem[] = [];
  let i = 0;
  while (i < lines.length) {
    const line = lines[i]!;
    if (line.indent <= base + 1 || items.length === 0 || depth >= MAX_DEPTH) {
      items.push({ c: parseInline(line.text), children: [] });
      i += 1;
    } else {
      const nested: RawListLine[] = [];
      while (i < lines.length && lines[i]!.indent > base + 1) { nested.push(lines[i]!); i += 1; }
      items[items.length - 1]!.children.push(buildList(nested, depth + 1));
    }
  }
  return { t: "list", ordered, items };
}

export function parseMarkdown(source: string, depth = 0): Block[] {
  const lines = source.replace(/\r\n?/g, "\n").split("\n");
  const blocks: Block[] = [];
  let i = 0;

  while (i < lines.length) {
    const line = lines[i]!;
    if (!line.trim()) { i += 1; continue; }

    const fence = FENCE_RE.exec(line);
    if (fence) {
      const body: string[] = [];
      i += 1;
      while (i < lines.length && !lines[i]!.trim().startsWith(fence[1]!)) { body.push(lines[i]!); i += 1; }
      i += 1;
      blocks.push({ t: "code", lang: fence[2] || undefined, v: body.join("\n") });
      continue;
    }

    const heading = HEADING_RE.exec(line);
    if (heading) {
      blocks.push({ t: "h", level: Math.min(4, (heading[1] ?? "#").length) as 1 | 2 | 3 | 4, c: parseInline(heading[2] ?? "") });
      i += 1; continue;
    }

    if (HR_RE.test(line)) { blocks.push({ t: "hr" }); i += 1; continue; }

    if (line.includes("|") && i + 1 < lines.length && TABLE_SEP_RE.test(lines[i + 1]!) && lines[i + 1]!.includes("-")) {
      const head = splitRow(line).map((cell) => parseInline(cell));
      const rows: Inline[][][] = [];
      i += 2;
      while (i < lines.length && lines[i]!.trim() && lines[i]!.includes("|")) { rows.push(splitRow(lines[i]!).map((cell) => parseInline(cell))); i += 1; }
      blocks.push({ t: "table", head, rows });
      continue;
    }

    if (line.trimStart().startsWith(">") && depth < MAX_DEPTH) {
      const quoted: string[] = [];
      while (i < lines.length && lines[i]!.trimStart().startsWith(">")) { quoted.push(lines[i]!.replace(/^\s*>\s?/, "")); i += 1; }
      blocks.push({ t: "quote", c: parseMarkdown(quoted.join("\n"), depth + 1) });
      continue;
    }

    if (LIST_RE.test(line)) {
      const raw: RawListLine[] = [];
      // Switching between bullet and numbered markers at the top level starts a new list.
      const continuesList = (candidate: string) => {
        const cm = LIST_RE.exec(candidate);
        if (!cm || HR_RE.test(candidate)) return false;
        if (!raw.length) return true;
        return indentOf(candidate) > raw[0]!.indent + 1 || /\d/.test(cm[2] ?? "") === raw[0]!.ordered;
      };
      while (i < lines.length) {
        const current = lines[i]!;
        const m = LIST_RE.exec(current);
        if (m && continuesList(current)) {
          raw.push({ indent: indentOf(current), ordered: /\d/.test(m[2] ?? ""), text: m[3] ?? "" });
          i += 1;
        } else if (m) {
          break;
        } else if (!current.trim()) {
          // A blank line continues the list only if another list item follows.
          let j = i + 1;
          while (j < lines.length && !lines[j]!.trim()) j += 1;
          if (j < lines.length && continuesList(lines[j]!)) { i = j; } else break;
        } else if (indentOf(current) > 0 && raw.length) {
          raw[raw.length - 1]!.text += `\n${current.trim()}`;
          i += 1;
        } else break;
      }
      if (raw.length) { blocks.push(buildList(raw)); continue; }
    }

    // Paragraph: consume until a blank line or the start of another block.
    const para: string[] = [];
    while (i < lines.length) {
      const current = lines[i]!;
      if (!current.trim() || FENCE_RE.test(current) || HEADING_RE.test(current) || LIST_RE.test(current) || current.trimStart().startsWith(">")) break;
      if (para.length && HR_RE.test(current)) break;
      para.push(current.trim());
      i += 1;
    }
    if (para.length) blocks.push({ t: "p", c: parseInline(para.join("\n")) });
    else i += 1;
  }
  return blocks;
}


/** Normalize model formatting noise while preserving intentional Markdown. */
export function normalizeDisplayMarkdown(source: string): string {
  return source
    .replace(/\r\n?/g, "\n")
    .replace(/[\u200B-\u200D\uFEFF]/g, "")
    // Some providers serialize Markdown as escaped text (\\###, \\*\\*bold\\*\\*).
    // Restore only common Markdown block/inline markers at syntax boundaries.
    .replace(/^([ \t]*)\\(#{1,6})(?=\s)/gm, "$1$2")
    .replace(/^([ \t]*)\\([*+>-])(?=\s)/gm, "$1$2")
    .replace(/\\([*_`])/g, "$1")
    .replace(/^([ \t]*)\\([0-9]{1,3}[.)])(?=\s)/gm, "$1$2")
    .replace(/^\s*[-=]{4,}\s*$/gm, "---")
    .replace(/^\s*([*]{2}|[_]{2})\s*$/gm, "")
    .replace(/(^|[\s(])\*{2}(?=\s|$)/g, "$1")
    .replace(/(^|[\s(])_{2}(?=\s|$)/g, "$1")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

/** Flatten inline nodes to plain text (used for task titles, clipboard text and tests). */
export function inlineToText(nodes: Inline[]): string {
  return nodes.map((n) => n.t === "text" ? n.v : n.t === "code" ? n.v : n.t === "br" ? " " : inlineToText(n.c)).join("");
}
