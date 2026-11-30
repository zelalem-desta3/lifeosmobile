import type { Href } from "expo-router";
import { Ionicons } from "@expo/vector-icons";

export type FeatureId = "strategist" | "finance" | "knowledge" | "skills" | "projects" | "focus" | "wellbeing";
export type FeatureField = { key: string; label: string; placeholder: string; multiline?: boolean; keyboard?: "default" | "numeric" | "decimal-pad"; required?: boolean; maxLength?: number };
export type FeatureConfig = {
  id: FeatureId; title: string; eyebrow: string; description: string; collection: string;
  icon: keyof typeof Ionicons.glyphMap; accent: string; fields: FeatureField[];
  statusLabels: string[]; emptyTitle: string; emptyHint: string;
};

export const FEATURE_CONFIGS: Record<FeatureId, FeatureConfig> = {
  strategist: {
    id: "strategist", title: "AI Strategy Studio", eyebrow: "PERSONAL INTELLIGENCE", description: "Turn an important ambition into a clear strategy, assumptions, obstacles and next actions. Use the existing AI Coach to challenge and refine your plan.", collection: "strategy_plans", icon: "sparkles-outline", accent: "strategy",
    fields: [
      { key: "title", label: "What outcome are you pursuing?", placeholder: "e.g. Move into a senior security engineering role", required: true, maxLength: 120 },
      { key: "why", label: "Why does this matter?", placeholder: "Your reason and desired impact", multiline: true, maxLength: 1000 },
      { key: "success", label: "How will you measure success?", placeholder: "A measurable result or clear evidence", multiline: true, maxLength: 600 },
      { key: "nextAction", label: "Next action (within 48 hours)", placeholder: "The smallest meaningful action", required: true, maxLength: 300 },
      { key: "obstacles", label: "Main obstacles and assumptions", placeholder: "What could block progress? What are you assuming?", multiline: true, maxLength: 1000 },
      { key: "reviewDate", label: "Review date (YYYY-MM-DD)", placeholder: "2026-12-01", maxLength: 10 },
    ], statusLabels: ["Draft", "Active", "On hold", "Completed"], emptyTitle: "No strategies yet", emptyHint: "Start with one outcome that matters and define its next action.",
  },
  finance: {
    id: "finance", title: "Finance Intelligence", eyebrow: "PERSONAL RESOURCES", description: "Track cash flow, budgets and savings locally. Amounts are recorded in the currency you choose; projections are planning aids, not financial advice.", collection: "finance_entries", icon: "wallet-outline", accent: "finance",
    fields: [
      { key: "title", label: "Transaction", placeholder: "e.g. Monthly salary or groceries", required: true, maxLength: 120 },
      { key: "amount", label: "Amount", placeholder: "0.00", keyboard: "decimal-pad", required: true, maxLength: 18 },
      { key: "currency", label: "Currency code", placeholder: "ETB, USD, EUR…", maxLength: 3 },
      { key: "category", label: "Category", placeholder: "Income, rent, food, transport…", maxLength: 60 },
      { key: "date", label: "Date (YYYY-MM-DD)", placeholder: new Date().toISOString().slice(0, 10), maxLength: 10 },
      { key: "note", label: "Note", placeholder: "Optional context", multiline: true, maxLength: 500 },
    ], statusLabels: ["Expense", "Income", "Transfer"], emptyTitle: "No transactions yet", emptyHint: "Add an income or expense to start understanding your cash flow.",
  },
  knowledge: {
    id: "knowledge", title: "Second Brain", eyebrow: "PERSONAL KNOWLEDGE", description: "Capture ideas, lessons and research; connect each note to a project or goal so knowledge turns into action.", collection: "knowledge_notes", icon: "library-outline", accent: "knowledge",
    fields: [
      { key: "title", label: "Note title", placeholder: "A useful idea worth keeping", required: true, maxLength: 140 },
      { key: "body", label: "Your note", placeholder: "Write the insight in your own words…", multiline: true, required: true, maxLength: 5000 },
      { key: "tags", label: "Tags (comma-separated)", placeholder: "career, security, learning", maxLength: 240 },
      { key: "source", label: "Source or reference", placeholder: "Book, URL, person, project…", maxLength: 500 },
      { key: "nextAction", label: "How could you apply it?", placeholder: "One practical action", maxLength: 400 },
    ], statusLabels: ["Inbox", "Reviewed", "Applied", "Archived"], emptyTitle: "Your second brain is ready", emptyHint: "Save a useful idea, then review and apply it.",
  },
  skills: {
    id: "skills", title: "Skill Development", eyebrow: "GROWTH ENGINE", description: "Track demonstrated competence, deliberate practice and evidence—not just courses watched.", collection: "skill_tracks", icon: "school-outline", accent: "skills",
    fields: [
      { key: "title", label: "Skill", placeholder: "e.g. Network automation with Python", required: true, maxLength: 120 },
      { key: "level", label: "Current level (0–5)", placeholder: "1", keyboard: "numeric", maxLength: 1 },
      { key: "targetLevel", label: "Target level (1–5)", placeholder: "4", keyboard: "numeric", maxLength: 1 },
      { key: "practice", label: "Weekly practice target (hours)", placeholder: "5", keyboard: "decimal-pad", maxLength: 6 },
      { key: "evidence", label: "Evidence of competence", placeholder: "Projects, labs, assessments or work outcomes", multiline: true, maxLength: 1000 },
      { key: "nextAction", label: "Next practice task", placeholder: "What will you build or practice next?", maxLength: 400 },
    ], statusLabels: ["Learning", "Practicing", "Demonstrated", "Paused"], emptyTitle: "No skill tracks yet", emptyHint: "Choose one skill and define what proof of improvement looks like.",
  },
  projects: {
    id: "projects", title: "Project Execution", eyebrow: "DELIVERY SYSTEM", description: "Break a major outcome into deliverables, owners, deadlines and blockers. Keep projects independent from your personal task list while linking them to goals when useful.", collection: "execution_projects", icon: "layers-outline", accent: "projects",
    fields: [
      { key: "title", label: "Project name", placeholder: "A concrete project outcome", required: true, maxLength: 140 },
      { key: "objective", label: "Definition of done", placeholder: "What must be true for this project to be complete?", multiline: true, maxLength: 1000 },
      { key: "milestone", label: "Next milestone", placeholder: "The next verifiable deliverable", maxLength: 300 },
      { key: "dueDate", label: "Target date (YYYY-MM-DD)", placeholder: "2026-12-15", maxLength: 10 },
      { key: "blockers", label: "Risks or blockers", placeholder: "Dependencies, risks, missing decisions…", multiline: true, maxLength: 1000 },
      { key: "nextAction", label: "Next action", placeholder: "A task small enough to start", required: true, maxLength: 300 },
    ], statusLabels: ["Not started", "In progress", "Blocked", "Completed"], emptyTitle: "No projects in execution", emptyHint: "Add a project with a clear definition of done and next milestone.",
  },
  focus: {
    id: "focus", title: "Time & Focus", eyebrow: "ATTENTION MANAGEMENT", description: "Run deliberate focus sessions, record what you worked on and review planned versus actual time. Protect attention without glorifying overwork.", collection: "focus_sessions", icon: "timer-outline", accent: "focus",
    fields: [
      { key: "title", label: "Focus session", placeholder: "The one outcome for this session", required: true, maxLength: 140 },
      { key: "minutes", label: "Minutes focused", placeholder: "25", keyboard: "numeric", required: true, maxLength: 4 },
      { key: "category", label: "Area", placeholder: "Deep work, study, admin…", maxLength: 60 },
      { key: "quality", label: "Focus quality (1–5)", placeholder: "4", keyboard: "numeric", maxLength: 1 },
      { key: "note", label: "Reflection", placeholder: "What helped or interrupted your focus?", multiline: true, maxLength: 500 },
    ], statusLabels: ["Completed", "Interrupted"], emptyTitle: "No focus sessions yet", emptyHint: "Start a timed session or record a completed focus block.",
  },
  wellbeing: {
    id: "wellbeing", title: "Life Balance", eyebrow: "SUSTAINABLE PROGRESS", description: "Use private self-reported check-ins to notice patterns in energy, stress and recovery. This is a reflection tool, not a medical assessment.", collection: "wellbeing_checkins", icon: "leaf-outline", accent: "wellbeing",
    fields: [
      { key: "title", label: "Check-in title", placeholder: "Daily reflection", required: true, maxLength: 100 },
      { key: "energy", label: "Energy (1–5)", placeholder: "3", keyboard: "numeric", maxLength: 1 },
      { key: "stress", label: "Stress (1–5)", placeholder: "2", keyboard: "numeric", maxLength: 1 },
      { key: "sleep", label: "Sleep (hours)", placeholder: "7.5", keyboard: "decimal-pad", maxLength: 5 },
      { key: "movement", label: "Movement / recovery", placeholder: "Walk, exercise, rest…", maxLength: 300 },
      { key: "note", label: "Reflection", placeholder: "What do you need more or less of?", multiline: true, maxLength: 1000 },
    ], statusLabels: ["Logged", "Needs attention"], emptyTitle: "Start with a check-in", emptyHint: "A short honest reflection is more useful than a perfect score.",
  },
};

export const FEATURE_LINKS: Array<{ id: FeatureId | "command" | "vault" | "decisions" | "simulator"; title: string; detail: string; href: Href; icon: keyof typeof Ionicons.glyphMap }> = [
  { id: "command", title: "Command Center", detail: "Your whole-life overview", href: "/command-center", icon: "grid-outline" },
  { id: "strategist", title: "AI Strategy Studio", detail: "Turn ambition into an executable strategy", href: "/ai-strategist", icon: "sparkles-outline" },
  { id: "finance", title: "Finance Intelligence", detail: "Cash flow, savings and budgets", href: "/finance", icon: "wallet-outline" },
  { id: "knowledge", title: "Second Brain", detail: "Capture and apply knowledge", href: "/second-brain", icon: "library-outline" },
  { id: "skills", title: "Skill Development", detail: "Practice, evidence and proficiency", href: "/skills", icon: "school-outline" },
  { id: "projects", title: "Project Execution", detail: "Milestones, risks and delivery", href: "/projects", icon: "layers-outline" },
  { id: "decisions", title: "Decision Intelligence", detail: "Compare options and learn from outcomes", href: "/decisions", icon: "git-compare-outline" },
  { id: "focus", title: "Time & Focus", detail: "Timed deep-work sessions", href: "/focus", icon: "timer-outline" },
  { id: "wellbeing", title: "Life Balance", detail: "Energy, stress and recovery check-ins", href: "/wellbeing", icon: "leaf-outline" },
  { id: "simulator", title: "Future Simulator", detail: "Explore long-term scenarios", href: "/future-simulator", icon: "telescope-outline" },
  { id: "vault", title: "Secure Vault", detail: "Passwords, keys and recovery codes", href: "/vault", icon: "shield-checkmark-outline" },
];
