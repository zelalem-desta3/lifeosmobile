import { INNER_EDGE_CHAPTERS } from "./inner-edge";

export type Chapter = { id: string; part?: string; title: string; tool?: string; body: string[]; keyIdeas?: string[]; exercise?: string; reflection?: string; example?: string };
export type Book = {
  id: string; title: string; author: string; tagline: string; icon: string;
  /** "condensed" = your own book cut to about 7%; "notes" = original study notes written for this app. */
  kind: "condensed" | "notes";
  fullWords?: number; note: string; chapters: Chapter[];
};

const LAWS: Chapter[] = [
  { id: "read", title: "How to read this book", body: [
    "Robert Greene's 48 Laws of Power is a catalogue of how influence has been won, kept and lost, drawn from history. Read it as a field guide for seeing power moves, not as a rule book for using them. Several laws reward manipulation, and the same patterns are the ones to spot when they are aimed at you (see the Warning Pattern in The Inner Edge).",
    "These notes are original one-line summaries written for this app. They are not the book's text. For the stories and evidence behind each law, read the book itself.",
    "The laws describe recurring strategies in competitive environments, but they are not universal truths. A tactic that appears effective in one court, company or historical moment can fail badly in a modern team built on trust and shared accountability.",
    "Use a two-sided reading method: ask what behavior the law describes, then ask how to recognize it when someone uses it toward you. The defensive question is often more valuable than the tactical one.",
  ], keyIdeas: ["Study influence without treating manipulation as a virtue.", "Context determines whether a tactic is useful or destructive.", "Protect your reputation and your ability to trust others."], exercise: "Choose one law that feels relevant to your workplace. Write one ethical use, one harmful use and one warning sign that someone may be applying it against you." },
  { id: "1-12", title: "Laws 1 to 12 · Position and perception", body: [
    "1. Never make your superior feel outshone; let them look brilliant.",
    "2. Be careful with friends, who can envy and betray; a reformed rival can be a more reliable ally.",
    "3. Keep your intentions hidden so others cannot prepare against you.",
    "4. Say less than you could. Extra words reveal weakness and invite risk.",
    "5. Your reputation is your capital. Guard it and shape it deliberately.",
    "6. Attention is power. Be seen, even at a cost, rather than vanishing into the crowd.",
    "7. Get others to do the labor while you take the visible credit.",
    "8. Make people come to you; the one who moves less usually controls the pace.",
    "9. Win through demonstration, not argument. An argument leaves resentment; a result persuades.",
    "10. Moods and misfortune spread. Distance yourself from chronic complainers and the perpetually unlucky.",
    "11. Be hard to replace. Keep your skills valued so others depend on you.",
    "12. A well-timed honest or generous gesture lowers a target's guard.",
    "This group is largely about status, visibility and reputation. In a healthy workplace, the constructive lesson is to understand the responsibilities of a role, communicate contributions clearly and build a record of dependable work. Making a manager look good should never require hiding facts, accepting unfair credit or weakening colleagues.",
    "Attention can help good work travel, but attention without substance is fragile. Prefer visible evidence: documented outcomes, clear explanations, useful demonstrations and fair recognition of the people who contributed.",
  ], keyIdeas: ["Understand status without becoming controlled by it.", "Make contributions visible and share credit accurately.", "Treat reputation as a long-term record of behavior."], exercise: "Write three pieces of evidence that demonstrate your contribution to a team. Identify one colleague whose work deserves explicit recognition." },
  { id: "13-24", title: "Laws 13 to 24 · Influence and strategy", body: [
    "13. When asking for help, appeal to the other person's self-interest, not to their pity or gratitude.",
    "14. Gather information by seeming friendly; people talk freely to someone who looks harmless.",
    "15. A half-beaten enemy returns. Finish conflicts so they do not reignite.",
    "16. Strategic absence raises your value; overexposure breeds contempt.",
    "17. Unpredictability keeps others slightly off balance and cautious around you.",
    "18. Isolation makes you easy to read and attack. Stay connected and informed.",
    "19. Know who you are dealing with. Offending the wrong person is costly.",
    "20. Staying uncommitted to any one side keeps others courting you.",
    "21. Appearing less sharp than your target lowers their guard.",
    "22. A tactical surrender can buy time and turn weakness into a recovery plan.",
    "23. Concentrate your effort where it counts instead of scattering it.",
    "24. Master the social graces of the court: adapt, flatter with skill, read everyone.",
    "This group focuses on reading incentives, timing and relationships. The ethical application is to understand what each person needs, communicate in terms they can evaluate and avoid assuming that everyone has the same priorities. Gather information transparently and respect confidentiality.",
    "Do not confuse strategic patience with indecision. You can keep options open while still being honest about your current commitments. When a conflict is unavoidable, aim for a resolution that addresses the underlying issue instead of humiliating an opponent.",
  ], keyIdeas: ["Understand incentives before proposing a solution.", "Stay connected to people and information.", "Use timing and flexibility without deception."], exercise: "Before an important request, map the other person's likely priorities and constraints. Prepare a proposal that creates a fair benefit for both sides." },
  { id: "25-36", title: "Laws 25 to 36 · Image and control", body: [
    "25. Reinvent yourself rather than accept the role others assign.",
    "26. Let others do the dirty work, so your reputation stays clean.",
    "27. People need something to believe in; a clear cause creates devoted followers.",
    "28. Act boldly. Hesitation draws attention to doubt; boldness hides it.",
    "29. Plan to the final consequence, not just the first step.",
    "30. Make hard-won results look effortless.",
    "31. Offer limited choices that you have designed.",
    "32. People respond to fantasy more than to plain truth.",
    "33. Find each person's pressure point: the need, fear or desire that moves them.",
    "34. Carry yourself with the self-respect of someone worth respecting.",
    "35. Timing matters. Know when to move, wait or hurry.",
    "36. Not reacting to what you cannot have can be stronger than pursuing it.",
    "This group examines identity, presentation and control of a situation. The healthy version is to communicate with confidence, prepare carefully, make decisions at the right time and remain adaptable when evidence changes. Avoid using uncertainty or emotional pressure to make other people easier to control.",
    "A strong personal image should be supported by real capability. If presentation promises more than the work can deliver, trust eventually collapses. Build a reputation that can survive scrutiny rather than one that depends on performance alone.",
  ], keyIdeas: ["Let competence support presentation.", "Plan beyond the immediate win.", "Adapt your approach while keeping your principles stable."], exercise: "Choose one situation where you want to be more influential. Define the outcome, the boundaries you will not cross and the evidence that will show the approach worked." },
  { id: "37-48", title: "Laws 37 to 48 · Endgames", body: [
    "37. Spectacle and symbols make a lasting impression.",
    "38. Think independently, but do not needlessly provoke people with how you behave.",
    "39. Stirring emotions in others can make them careless; stay calm yourself.",
    "40. Be wary of anything that looks free. It usually has a hidden price.",
    "41. Following a great predecessor is hard. Establish your own identity.",
    "42. Remove the key troublemaker and the group often settles.",
    "43. Persuade through emotion and need, not logic alone.",
    "44. Mirroring someone's own behavior back can disarm and unsettle them.",
    "45. Argue for change, but introduce it gradually so people can adjust.",
    "46. Seeming flawless invites envy. A visible, harmless flaw makes you approachable.",
    "47. Do not overreach after winning. Know when enough is enough.",
    "48. Stay adaptable. A fixed form is easy to target; a fluid one is not.",
    "The final group concerns conflict, symbolism, reputation and the danger of overreach. In practice, the strongest move may be to de-escalate, clarify a misunderstanding or stop once the objective has been achieved. Winning a short contest is not worth destroying a valuable relationship.",
    "Use influence to improve coordination, not to create dependency or fear. Ask whether the people affected understand the decision, have room to disagree and can see how the result serves a legitimate purpose.",
  ], keyIdeas: ["Know when to stop and preserve the relationship.", "Use symbols and stories honestly.", "Stay flexible in methods and consistent in ethics."], exercise: "Review a recent disagreement. Identify the point where you could have reduced tension without abandoning your legitimate needs." },
];

const TALK: Chapter[] = [
  { id: "scope", title: "What this is", body: [
    "Leil Lowndes' How to Talk to Anyone collects 92 small, practical habits for making conversation easier and more memorable. These notes are original and group the main ideas in my own words; they do not list all 92 tricks. The book has the full set with examples.",
  ] },
  { id: "first", title: "The first seconds", body: [
    "People form an impression almost instantly, so make the first moment count. Let a warm smile arrive slowly and then fully, as if you are genuinely pleased to see them (the book calls it the Flooding Smile).",
    "Give real eye contact. Look long enough to notice something small, like the color of their eyes, so your gaze feels attentive rather than scanning (Sticky Eyes).",
    "Show up prepared. Think of one or two things you could talk about before you walk in, so you are not starting from a blank.",
  ] },
  { id: "small-talk", title: "Small talk without the dread", body: [
    "Treat small talk as a doorway. The topic matters less than showing interest. Ask open questions that invite a story rather than yes or no.",
    "Listen for the thing they care about and follow it. People light up when asked about something they love, and the conversation carries itself.",
    "Share a little about yourself so it feels mutual. A conversation is a trade, not an interview.",
  ] },
  { id: "special", title: "Make the other person feel important", body: [
    "When someone speaks, give them your full attention. Turn your whole body toward them and set aside your phone (the Big Baby Pivot).",
    "Use their name, and use their own words and phrases when you answer. It signals you heard them.",
    "Listen for what is behind the words: feelings, worries, hopes. Responding to that makes people feel understood in a way facts alone cannot.",
    "Give sincere, specific compliments, and credit others in public when they deserve it.",
  ] },
  { id: "groups", title: "Rooms, groups and networking", body: [
    "Approach people who look open: standing alone, or in a group with a gap. Join at the edge, listen first, then add something relevant.",
    "In a group, include everyone with your eyes and a question. Introduce people to each other and say one interesting thing about each, which gives them an easy topic.",
    "Do not corner anyone. Move on gracefully by thanking them and mentioning something you enjoyed about the talk.",
    "A useful conversation has rhythm: offer a small piece of information, ask a question, listen to the answer and respond to what was actually said. If you only ask questions, the exchange can feel like an interview. If you only tell stories, it becomes a monologue. Alternate between curiosity and appropriate self-disclosure.",
    "When you enter a group, listen for the current subject before changing it. A short relevant contribution is usually more welcome than trying to become the center of attention. If you do not know much about the topic, ask a sincere question rather than pretending expertise.",
  ] },
  { id: "confidence", title: "Confidence without performance", part: "Presence", body: [
    "Confidence in conversation is not the absence of nerves. It is the ability to stay present while nerves are there. Slow your pace slightly, breathe normally and focus on understanding the person rather than monitoring how you appear.",
    "Prepare a few genuine conversation openings connected to the setting. A useful opening notices something shared, asks for a perspective or offers a small relevant observation. Avoid scripted compliments that could be said to anyone.",
    "If you do not know what to say, be comfortable with a short pause. Ask a follow-up question or acknowledge what you heard. You do not need to fill every silence with a clever line.",
  ], keyIdeas: ["Presence is more useful than trying to look impressive.", "Use sincere, context-specific openings.", "A pause is not automatically a failure."], exercise: "Start one conversation this week using a context-specific observation and a genuine question. Record what made the exchange feel natural." },
  { id: "boundaries", title: "Read signals and respect boundaries", part: "Social awareness", body: [
    "Conversation is cooperative. Notice whether the other person is engaged, distracted, rushed or ready to leave. Short answers, repeated glances away and closed body language can indicate that the moment is not right, though no single signal proves what someone feels.",
    "Give people an easy way to decline. If they do not respond to an invitation or do not continue a conversation, accept that information without repeated pressure. Respect makes future interaction safer and more comfortable.",
    "Digital communication needs the same care. Match the level of detail to the relationship, avoid sending repeated messages to force a reply and make your intention clear when asking for time or help.",
  ], keyIdeas: ["Read patterns, not one isolated gesture.", "Respect a person's time and right to decline.", "Clear intentions reduce awkwardness."], exercise: "Think of a recent interaction. Identify one sign of engagement and one possible sign of limited availability. What respectful adjustment could you make?" },
  { id: "close", title: "Endings and follow-up", body: [
    "People remember how a conversation ended. Finish warmly and specifically, and say what you will do next if there is a next step.",
    "Follow up within a day or two with something personal from your chat. A short message with a detail they mentioned shows you were listening.",
    "Practice one habit at a time. Pick a single trick this week, use it in three conversations, then add another.",
  ] },
];

const ATOMIC: Chapter[] = [
  { id: "scope", title: "What this is", body: [
    "James Clear's Atomic Habits argues that small changes, repeated, compound into remarkable results. These are original study notes in my own words, not the book's text. The book contains the research, stories and full detail.",
  ] },
  { id: "one-percent", title: "Small gains compound", body: [
    "Getting 1% better each day sounds trivial, but the effect compounds over a year. The reverse is also true: tiny slips, repeated, quietly pull you down.",
    "Focus on your system, the daily process, more than on the goal. Winners and losers often share the same goals; the difference is the system.",
    "Progress often shows up late. Expect a quiet stretch where effort seems to produce nothing before results appear.",
  ] },
  { id: "identity", title: "Identity first", body: [
    "Habits stick when they match who you believe you are. Instead of aiming at an outcome (“I want to run a marathon”), aim at an identity (“I am a runner”).",
    "Each repetition is a vote for that identity. You do not need a majority of votes on day one, only the next one.",
  ] },
  { id: "loop", title: "The habit loop and the four laws", body: [
    "Every habit follows four steps: cue, craving, response, reward. To build a habit, work each step; to break one, invert each step.",
    "Build a good habit by making it obvious, attractive, easy and satisfying.",
    "Break a bad habit by making it invisible, unattractive, difficult and unsatisfying.",
  ] },
  { id: "obvious", title: "Law 1 · Make it obvious", body: [
    "Notice your current habits first. Write down the day's routines, without judging, so the automatic becomes visible.",
    "Use an implementation intention: “I will [behavior] at [time] in [place].” A specific plan beats a vague wish.",
    "Stack a new habit onto an existing one: “After I pour my coffee, I will write one sentence.”",
    "Design your environment. Put the cue where you will see it: a book on the pillow, fruit on the counter, the phone out of the bedroom.",
  ] },
  { id: "attractive", title: "Law 2 · Make it attractive", body: [
    "We do what feels rewarding. Pair a habit you need with one you enjoy (temptation bundling), such as a favorite podcast only while exercising.",
    "Join groups where your desired behavior is normal. We copy the people around us.",
    "Reframe the habit by its benefit: “I get to” instead of “I have to.”",
  ] },
  { id: "easy", title: "Law 3 · Make it easy", body: [
    "Reduce friction for good habits and add friction to bad ones. Prepare tomorrow's workout clothes tonight; unplug the TV.",
    "Use the two-minute rule: scale any habit down to something that takes two minutes. “Read before bed” becomes “read one page.” The goal is to start, then expand.",
    "Automate what you can: scheduled savings, reminders, defaults.",
  ] },
  { id: "satisfying", title: "Law 4 · Make it satisfying", body: [
    "The brain favors immediate rewards. Add a small, instant reward after the habit so it feels finished, such as checking a box.",
    "Track your habit visibly. A streak is motivating, and the record itself becomes a reward.",
    "Never miss twice. One slip is an accident; two begins a new habit. Get back on the next day, even with a tiny version.",
    "An accountability partner or a written commitment makes failure carry a social cost.",
  ] },
  { id: "mastery", title: "Staying with it", body: [
    "Work at a challenge that is just beyond your current ability, hard enough to engage and not so hard that you quit.",
    "Review regularly. Ask what is working, what is not and what to adjust, and keep the habit flexible without abandoning the identity.",
    "Boredom is the real test. Professionals show up when it is dull. That is how habits become part of you.",
  ] },
  { id: "tracking", title: "Track, recover and review", part: "Consistency", body: [
    "A simple habit tracker makes repetition visible. Track the behavior you control rather than only the outcome you hope for. A person cannot directly control every scale reading, sales result or response from another person, but can record the planned action and whether it happened.",
    "Missing a day is information, not a verdict. Ask what interrupted the routine and whether the habit was too large, poorly timed or dependent on a fragile cue. Make the next repetition easier to begin, then return to the normal version when ready.",
    "Review the habit every week. Keep what is working, adjust what is not and remove tracking that has become more work than the behavior itself. The system should serve the life you want to build.",
  ], keyIdeas: ["Track actions you can control.", "Treat missed repetitions as feedback.", "Review the system without abandoning the identity."], exercise: "Choose one habit and track it for 14 days. When you miss, write the obstacle and one adjustment rather than restarting the whole plan." },
];

const RICH_DAD: Chapter[] = [
  { id: "mindset", title: "Two ways of thinking about money", part: "Foundations", body: [
    "Robert Kiyosaki uses the contrast between two father figures to examine how beliefs shape financial decisions. The useful lesson is not that every employee is financially careless or every business owner is wise. It is that income, security, ownership and risk are understood differently depending on the questions a person has learned to ask.",
    "A salary can provide stability, but income alone does not create financial resilience. A person can earn more each year and still remain vulnerable if every increase is absorbed by higher spending, debt and obligations.",
    "Treat the book's stories as prompts for examining your own assumptions, not as universal financial laws. Local taxes, employment conditions, regulation and access to capital matter.",
  ], keyIdeas: ["Income is not the same as wealth.", "Learn how money moves before taking financial risks.", "Question inherited beliefs about work, security and ownership."], exercise: "Write down the three strongest beliefs you learned about money growing up. For each, record one way it has helped you and one way it may limit your choices.", reflection: "If your income stopped for two months, which parts of your current lifestyle would remain sustainable?" },
  { id: "cashflow", title: "Understand cash flow", part: "Financial literacy", body: [
    "The book repeatedly returns to cash flow: money entering, money leaving and the obligations that remain. A useful personal balance sheet separates what produces income or utility from what consumes cash. The distinction is about the effect on your finances, not the label attached to an item.",
    "A home can be both a place to live and a major expense. A vehicle can support work and also create insurance, fuel, maintenance and loan costs. Evaluate the whole cash-flow picture instead of assuming that an expensive possession automatically represents wealth.",
    "Track recurring expenses and debt payments. The goal is not to avoid every liability; it is to understand their cost, purpose, risk and effect on future choices.",
  ], keyIdeas: ["Measure net cash flow, not appearances.", "Include maintenance, interest, taxes and fees in ownership costs.", "A positive monthly surplus creates options."], exercise: "Create a one-month cash-flow table with income, fixed costs, variable costs, debt payments and savings. Identify one recurring cost to review." },
  { id: "assets", title: "Build productive assets carefully", part: "Ownership", body: [
    "Kiyosaki encourages readers to build or acquire assets that can generate income. In practical terms, this means understanding the economics of an investment before buying it: expected cash flow, capital required, operating costs, liquidity, taxes and the possibility of loss.",
    "An asset is not automatically a good investment. A business can lose money; property can sit vacant; a portfolio can fall in value. A disciplined investor asks what could go wrong, how much can be lost and whether the investment still makes sense under conservative assumptions.",
    "Start by building financial knowledge and a cash reserve. Avoid borrowing to invest in something you do not understand, and do not confuse a persuasive success story with evidence that the same result is likely for you.",
  ], keyIdeas: ["Study the underlying cash flows.", "Understand downside risk before upside potential.", "Diversification and liquidity matter."], exercise: "Choose one asset class to research. Write a one-page note covering how it earns money, its major costs, how it can lose value and what local rules apply." },
  { id: "skills", title: "Financial education and earning power", part: "Capability", body: [
    "Financial literacy includes reading basic statements, understanding interest, evaluating contracts and recognizing incentives. These skills help a person distinguish a real opportunity from a sales pitch.",
    "The book also argues for developing skills beyond a narrow job description: communication, negotiation, leadership, sales, systems thinking and the ability to learn. These capabilities can increase options, whether you remain employed, freelance or build a business.",
    "Do not treat quitting a job as proof of courage. A stable income can fund learning, savings and a carefully tested side project. Design a transition around evidence and runway rather than pressure or fantasy.",
  ], keyIdeas: ["Financial literacy protects decision quality.", "Transferable skills increase earning options.", "Test business ideas before depending on them."], exercise: "Pick one skill that could increase your income in the next six months. Define a weekly practice schedule and one measurable proof of progress." },
  { id: "plan", title: "A cautious personal money system", part: "Application", body: [
    "The most useful way to apply the book is to create a repeatable money review. Know your monthly baseline, maintain an emergency reserve appropriate to your circumstances, pay attention to high-cost debt and set a realistic savings target.",
    "Before making an investment, write down the reason for buying, the expected return, the time horizon, the fees, the exit conditions and the maximum loss you can tolerate. Compare the choice with simpler alternatives.",
    "The book is motivational and sometimes overstates the ease of entrepreneurship or property investing. Use it to ask better questions, then verify financial decisions with reliable local information and qualified advice where needed.",
  ], keyIdeas: ["Build a budget before building a portfolio.", "Keep a written investment thesis and risk limit.", "Prefer repeatable habits over dramatic financial moves."], exercise: "Schedule a 30-minute monthly money review. Update cash flow, debt, savings, upcoming obligations and one financial learning goal." },
];

const EAT_FROG: Chapter[] = [
  { id: "frog", title: "Identify the real frog", part: "Priorities", body: [
    "Brian Tracy's central metaphor is to begin with the task that matters most and is easiest to postpone. The 'frog' is not necessarily the most unpleasant task. It is the task whose completion would create the greatest meaningful progress.",
    "A crowded task list can create the illusion of productivity. Answering messages and polishing small details feels satisfying, but it may leave the most consequential work untouched. The first discipline is choosing what deserves the first hour.",
  ], keyIdeas: ["Choose impact before convenience.", "Name the single task that would make today valuable.", "Separate urgent noise from important progress."], exercise: "Write your three most important outcomes for tomorrow. Circle the one that would make the biggest difference if completed." },
  { id: "clarity", title: "Set clear goals and outcomes", part: "Preparation", body: [
    "A task becomes easier to start when its finish line is visible. Replace 'work on my project' with a concrete deliverable such as 'write and test the login validation function'. Define what done means before opening the laptop.",
    "Break large outcomes into visible next actions. If the next action is still vague, break it down again until it can be started without another planning session.",
  ], keyIdeas: ["Write outcomes in specific language.", "Define the next physical or digital action.", "Estimate time and resources honestly."], exercise: "Rewrite one vague goal as a deliverable with a clear acceptance condition and a first 15-minute action." },
  { id: "sequence", title: "Plan and sequence the work", part: "Execution", body: [
    "Planning turns a large responsibility into a sequence. Make a short list, identify dependencies and decide what must happen first. A plan does not need to predict every interruption; it needs to make the next useful action obvious.",
    "Apply the 80/20 idea carefully: a small number of activities often produce a large share of results. Review where your time actually goes and compare it with the outcomes you say matter.",
  ], keyIdeas: ["Plan the day before it begins.", "Work in dependency order.", "Protect high-value work from low-value interruptions."], exercise: "Create a five-step sequence for one important project. Mark dependencies and identify the first step you can complete today." },
  { id: "focus", title: "Focus, discipline and momentum", part: "Execution", body: [
    "Once you begin the important task, stay with it long enough to make meaningful progress. Switching between tasks carries a cost: you must reload context, remember decisions and rebuild concentration.",
    "Use a bounded focus block, remove the easiest distractions and keep a capture list for unrelated thoughts. If the task feels too large, commit to a short start rather than waiting for motivation.",
    "Discipline is easier when the environment supports it. Prepare files, tools and materials before the work session, and decide in advance what you will do when you get stuck.",
    "When attention slips, do not spend ten minutes criticizing yourself. Notice the distraction, record anything important and return to the next visible action. The skill is not never losing focus; it is reducing the time between noticing and returning.",
    "Use a realistic stopping point. A focused block should end with a short note describing the next step, so restarting tomorrow requires less mental effort.",
    "For work that requires research or debugging, define a question for the session instead of promising yourself that you will finish everything. Record the evidence you found, what remains uncertain and the next experiment. This keeps difficult work moving without pretending every problem has a quick answer.",
  ], keyIdeas: ["Single-tasking reduces context switching.", "Prepare the environment before the session.", "A small start can break avoidance."], exercise: "Complete one 40-minute focus block on your chosen frog. Record what interrupted you and remove one interruption before the next session." },
  { id: "review", title: "Measure and improve your system", part: "Consistency", body: [
    "A productivity system should be reviewed against completed outcomes, not the number of boxes checked. At the end of the day, identify what moved forward, what consumed time and what should change tomorrow.",
    "Avoid turning urgency into a permanent operating style. Rest, realistic capacity and recovery support sustained performance. If every day requires heroic effort, the plan is probably overloaded.",
  ], keyIdeas: ["Review results rather than busyness.", "Carry unfinished work forward deliberately.", "Protect recovery so the system remains sustainable."], exercise: "For five workdays, record your planned frog, actual start time, focused minutes and outcome. Adjust the plan based on the pattern." },
];

const FRIENDS: Chapter[] = [
  { id: "principle", title: "The foundation: genuine interest", part: "Human connection", body: [
    "Dale Carnegie's central message is that relationships improve when people feel respected and understood. The practical test is whether your attention is genuine. Techniques used only to obtain compliance eventually feel hollow; curiosity and consideration create a stronger foundation.",
    "People naturally care about their own concerns. Rather than treating that as a flaw, use it as a starting point: learn what matters to someone, listen carefully and connect your contribution to a shared purpose.",
  ], keyIdeas: ["Show sincere interest rather than performing charm.", "Respect is more persuasive than contempt.", "Treat people as individuals, not instruments."], exercise: "In your next conversation, ask two open questions and listen without planning your reply. Summarize one thing you understood." },
  { id: "listen", title: "Listen so people feel heard", part: "Communication", body: [
    "Good listening is active. Give the other person room to finish, notice the concern beneath the words and ask a follow-up question before offering advice. Do not turn every story into a story about yourself.",
    "Remembering a person's name and relevant details can signal care, but accuracy matters more than theatrical repetition. If you forget something, ask again honestly rather than pretending.",
  ], keyIdeas: ["Do not interrupt to win the floor.", "Ask follow-up questions that show you heard the details.", "Reflect the concern before proposing a solution."], exercise: "Have a five-minute conversation in which your goal is to understand, not impress. Afterwards write the person's main concern in one sentence." },
  { id: "disagreement", title: "Disagree without humiliating", part: "Conflict", body: [
    "A disagreement becomes harder when either person feels attacked. Begin with the part you can honestly acknowledge, distinguish facts from interpretations and explain your view without labeling the other person foolish or dishonest.",
    "If you made a mistake, admit it clearly. If the other person has a valid point, say so. This does not require surrendering your standards; it keeps the discussion focused on the issue rather than a contest for status.",
  ], keyIdeas: ["Avoid needless arguments over ego.", "Admit mistakes early and plainly.", "Criticize the problem or behavior, not the person's worth."], exercise: "Rewrite one recent disagreement as a neutral statement of facts, impact and request. Remove insults, assumptions and mind-reading." },
  { id: "influence", title: "Encourage cooperation and ownership", part: "Influence", body: [
    "People are more likely to support a plan when they can see their concerns represented and have a meaningful role in shaping it. Ask for ideas, explain the reason behind a decision and give credit where it is due.",
    "Persuasion is not the same as manipulation. Be clear about trade-offs and do not manufacture agreement. A decision that people understand, even if they disagree, is more durable than one extracted through pressure.",
  ], keyIdeas: ["Invite participation before finalizing a plan when possible.", "Connect proposals to shared interests.", "Give specific and deserved recognition."], exercise: "For one team task, ask a colleague what would make the plan workable for them. Incorporate one useful suggestion and acknowledge the contribution." },
  { id: "practice", title: "Turn principles into daily behavior", part: "Application", body: [
    "Relationship skills grow through repeated ordinary moments: greeting people with attention, listening without distraction, acknowledging effort, correcting privately and keeping promises.",
    "Do not use praise as a trick or avoid every difficult conversation. Kindness and honesty belong together. When feedback is necessary, make it specific, proportionate and oriented toward improvement.",
    "A practical relationship audit asks three questions: do I keep my promises, do I listen when the other person disagrees and do I repair small misunderstandings before they harden? These behaviors matter more than memorizing clever lines.",
    "Influence is strongest when the other person remains free to choose. Explain your reasoning, disclose relevant limits and accept a no without punishment. That is how persuasion can coexist with trust.",
    "In professional settings, small acts of reliability accumulate: arrive prepared, follow through on agreed actions, share credit and raise problems early. These behaviors make your words more credible because people can compare them with a consistent record.",
    "A strong relationship is not one in which you always agree. It is one where people can be honest, disagree respectfully, repair mistakes and still trust each other's intentions. That standard is more useful than trying to make every person like you.",
  ], keyIdeas: ["Consistency builds trust more than grand gestures.", "Praise specifically and truthfully.", "Combine warmth with clear boundaries."], exercise: "Choose one relationship habit for seven days. Track a real action each day and note how it affected the quality of the interaction." },
];

const AGREEMENTS: Chapter[] = [
  { id: "scope", title: "What this is", body: [
    "Don Miguel Ruiz's The Four Agreements offers four commitments for freeing yourself from limiting beliefs and the habits that create needless conflict. These are original notes with practical prompts, in my own words. They are not the book's text.",
  ] },
  { id: "word", title: "1 · Be impeccable with your word", body: [
    "We use words carelessly: gossip, self-criticism, offhand cruelty. Words carry power, and speech aimed at fear poisons both the speaker and the listener.",
    "Speak with integrity. Say what you mean, mean what you say, and use language toward truth and care rather than judgment.",
    "Practice: for one day, notice every time you criticize yourself or speak badly about someone absent. Replace it with something true and kind or say nothing.",
  ] },
  { id: "personal", title: "2 · Don't take anything personally", body: [
    "What others say and do reflects their own world, not a verdict on you. Taking things personally is a major source of needless suffering and defensiveness, and it shuts down real conversation.",
    "When someone is sharp with you, assume it is about their day, their fears or their story. You may still set a boundary, but you do not have to carry it.",
    "Practice: next time you feel stung, pause and ask, “What might be going on for them?” and “What part of this, if any, is useful to me?”",
  ] },
  { id: "assumptions", title: "3 · Don't make assumptions", body: [
    "Much conflict comes from believing we know what someone means, wants or feels, then reacting to the story we invented. Silence gets filled with fiction.",
    "The fix is simple: ask questions, and say plainly what you want. Clear communication replaces guesswork.",
    "Practice: before reacting to a message or a mood, write down what you actually know versus what you are assuming, and then ask one clarifying question.",
  ] },
  { id: "best", title: "4 · Always do your best", body: [
    "Your best changes from day to day: energy, health and mood all vary. Do what you can in the moment without punishing yourself for not being perfect.",
    "Doing your best, whatever that looks like today, removes the cycle of judgment and regret that blocks honest communication and action.",
    "Practice: at the end of the day, ask, “Given what I had today, did I do my best?” Accept the answer and begin again tomorrow.",
  ] },
  { id: "together", title: "Putting them together", body: [
    "The agreements work as a set. Honest words and no assumptions make communication clean; not taking things personally keeps you steady; doing your best keeps you moving without self-attack.",
    "Pick one agreement for a week. Practice it in small, real situations instead of trying to master all four at once.",
  ] },
];

export const BOOKS: Book[] = [
  { id: "inner-edge", title: "The Inner Edge", author: "Zelalem Desta", icon: "flash-outline", kind: "condensed", fullWords: 60067,
    tagline: "A practical psychology of influence, discipline and self-mastery.",
    note: "Your book, condensed to about 7% of the full manuscript, using your own chapters, tools and takeaways.", chapters: INNER_EDGE_CHAPTERS },
  { id: "48-laws", title: "The 48 Laws of Power", author: "Robert Greene", icon: "trophy-outline", kind: "notes",
    tagline: "How power is gained, guarded and lost.", note: "Original one-line summaries of all 48 laws, written for this app.", chapters: LAWS },
  { id: "talk-to-anyone", title: "How to Talk to Anyone", author: "Leil Lowndes", icon: "chatbubbles-outline", kind: "notes",
    tagline: "Small habits that make conversation easier.", note: "Original study notes on the book's main ideas, not all 92 tricks.", chapters: TALK },
  { id: "atomic-habits", title: "Atomic Habits", author: "James Clear", icon: "repeat-outline", kind: "notes",
    tagline: "Tiny changes, remarkable results.", note: "Original study notes on the four laws of behavior change.", chapters: ATOMIC },
  { id: "rich-dad", title: "Rich Dad Poor Dad", author: "Robert T. Kiyosaki", icon: "cash-outline", kind: "notes",
    tagline: "Financial literacy, cash flow and ownership.", note: "An original practical study guide. It is not financial advice or a substitute for the book.", chapters: RICH_DAD },
  { id: "eat-that-frog", title: "Eat That Frog!", author: "Brian Tracy", icon: "time-outline", kind: "notes",
    tagline: "Prioritize the work that matters most.", note: "Original productivity notes, examples and implementation exercises.", chapters: EAT_FROG },
  { id: "how-to-win-friends", title: "How to Win Friends and Influence People", author: "Dale Carnegie", icon: "people-outline", kind: "notes",
    tagline: "Build trust through genuine human connection.", note: "Original communication and relationship study notes, not the book's text.", chapters: FRIENDS },
  { id: "four-agreements", title: "The Four Agreements", author: "Don Miguel Ruiz", icon: "heart-outline", kind: "notes",
    tagline: "A practical code for personal freedom.", note: "Original notes and practice prompts for the four agreements.", chapters: AGREEMENTS },
];

export const wordsOf = (chapters: Chapter[]): number => chapters.reduce((n, ch) => n + ch.body.reduce((m, p) => m + p.split(/\s+/).filter(Boolean).length, 0), 0);
export const getBook = (id: string): Book | undefined => BOOKS.find((b) => b.id === id);
/** Percent of the full text that the condensed edition represents (only for books with a known full length). */
export const condensedPercent = (b: Book): number | null => (b.fullWords ? Math.round((wordsOf(b.chapters) / b.fullWords) * 1000) / 10 : null);
export const readMinutes = (chapters: Chapter[]): number => Math.max(1, Math.round(wordsOf(chapters) / 220));
