const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_northstar_001";
const BOB_UID = "bob_northstar_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureDate = (offsetMs = 60000) => new Date(Date.now() + offsetMs);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// --- 1. UNAUTHENTICATED & CROSS-USER ISOLATION ---

test("Unauthenticated users cannot read or write any Phase 1 or Phase 2 collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const collections = [
    "tasks",
    "projects",
    "goals",
    "planner_blocks",
    "captures",
    "ai_messages",
    "focus_sessions",
    "focus_rules",
    "focus_schedules",
    "research_items",
    "scholarships",
    "finance_entries",
    "finance_goals",
    "career_items",
    "venture_items",
    "weekly_reviews",
  ];

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  for (const col of collections) {
    await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection(col).get());
  }
});

test("Cross-user isolation denies reading or mutating another user's private records", async () => {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(BOB_UID).collection("finance_entries").doc("f1").set({
      userId: BOB_UID,
      entryType: "INCOME",
      title: "Fellowship Stipend",
      category: "Stipend",
      amountCents: 250000,
      currency: "USD",
      date: "2026-12-01",
      createdAt: ts,
      updatedAt: ts,
    });
    await adminDb.collection("users").doc(BOB_UID).collection("scholarships").doc("s1").set({
      userId: BOB_UID,
      name: "Rhodes Scholarship",
      institution: "Oxford",
      status: "IN_PROGRESS",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("finance_entries").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("finance_entries").doc("f1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("scholarships").doc("s1").delete());
});

// --- 2. PHASE 1 CORE SMOKE & SECURITY BOUNDS ---

test("Phase 1 core collections enforce ownership, schema, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Abubakar",
      email: "abubakar@example.com",
      dailyFocusHours: 6,
      onboardingCompleted: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");
  await assertSucceeds(
    tasksRef.doc("t1").set({
      userId: ALICE_UID,
      title: "Draft chapter 3",
      priority: "CRITICAL",
      status: "TODO",
      category: "Research",
      recurrence: "NONE",
      estimatedMinutes: 60,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(tasksRef.doc("t1").update({ status: "DONE", updatedAt: pastDate(1000) }));
  await assertFails(
    tasksRef.doc("t2").set({
      id: "t2",
      userId: ALICE_UID,
      title: "Forbidden id field",
      priority: "LOW",
      status: "TODO",
      category: "General",
      recurrence: "NONE",
      estimatedMinutes: 15,
      createdAt: created,
      updatedAt: created,
    })
  );
});

// --- 3. DEEP FOCUS / POMODORO SESSIONS ---

test("Focus sessions: create, update, list, delete, and bounds validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("focus_sessions");

  await assertSucceeds(
    ref.doc("fs_1").set({
      userId: ALICE_UID,
      title: "Thesis Methodology Sprint",
      preset: "DEEP_50_10",
      focusMinutes: 50,
      actualSeconds: 3000,
      date: "2026-12-04",
      linkedTaskId: "t1",
      linkedBlockId: "",
      completed: true,
      notes: "Drafted 900 words with zero distractions.",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.get());
  await assertSucceeds(
    ref.doc("fs_1").update({
      notes: "Completed all tables too.",
      updatedAt: pastDate(1000),
    })
  );
  // Reject invalid preset & future timestamp
  await assertFails(
    ref.doc("fs_bad").set({
      userId: ALICE_UID,
      title: "Bad preset",
      preset: "INVALID",
      focusMinutes: 25,
      actualSeconds: 1500,
      date: "2026-12-04",
      completed: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    ref.doc("fs_future").set({
      userId: ALICE_UID,
      title: "Future",
      preset: "CLASSIC_25_5",
      focusMinutes: 25,
      actualSeconds: 1500,
      date: "2026-12-04",
      completed: true,
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );
  await assertSucceeds(ref.doc("fs_1").delete());
});

// --- 4. ACADEMIC & RESEARCH WORKSPACE ---

test("Research items: milestones, literature, notes, supervisor meetings CRUD & validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("research_items");

  await assertSucceeds(
    ref.doc("res_1").set({
      userId: ALICE_UID,
      itemType: "SUPERVISOR_MEETING",
      title: "Committee Review Prep",
      authorsOrSpeaker: "Prof. Sarah Lin",
      venueOrTopic: "Chapter 3 Evaluation",
      date: "2026-12-04",
      status: "COMPLETED",
      notes: "Confirmed baseline ablation study metrics.",
      actionItems: ["Run latency benchmark", "Update Table 2"],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.get());
  await assertSucceeds(ref.doc("res_1").update({ status: "REVIEWED", updatedAt: pastDate(1000) }));
  await assertFails(
    ref.doc("res_bad").set({
      userId: ALICE_UID,
      itemType: "UNKNOWN_TYPE",
      title: "Bad",
      status: "PLANNED",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.doc("res_1").delete());
});

// --- 5. SCHOLARSHIPS & OPPORTUNITIES ---

test("Scholarships: create, toggle completedDocs, update status, and reject invalid enum", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("scholarships");

  await assertSucceeds(
    ref.doc("sch_1").set({
      userId: ALICE_UID,
      name: "Gates Cambridge Scholarship",
      institution: "University of Cambridge",
      fundingDetails: "Full tuition + maintenance allowance",
      deadline: "2026-12-20",
      status: "IN_PROGRESS",
      eligibilityNotes: "International PhD applicants with leadership record.",
      requiredDocs: ["CV", "Personal Statement", "Research Proposal", "References"],
      completedDocs: ["CV"],
      portalUrl: "https://gatescambridge.org",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.get());
  await assertSucceeds(
    ref.doc("sch_1").update({
      status: "SUBMITTED",
      completedDocs: ["CV", "Personal Statement", "Research Proposal", "References"],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    ref.doc("sch_bad").set({
      userId: ALICE_UID,
      name: "Bad",
      institution: "Inst",
      status: "PENDING_UNKNOWN",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.doc("sch_1").delete());
});

// --- 6. PERSONAL FINANCE ---

test("Finance entries & goals: integer cents, positive amount enforcement, and CRUD", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const entriesRef = aliceDb.collection("users").doc(ALICE_UID).collection("finance_entries");
  const goalsRef = aliceDb.collection("users").doc(ALICE_UID).collection("finance_goals");

  await assertSucceeds(
    entriesRef.doc("fin_1").set({
      userId: ALICE_UID,
      entryType: "EXPENSE",
      title: "Cloud GPU Compute Credits",
      category: "Research/Books",
      amountCents: 12500,
      currency: "USD",
      date: "2026-12-04",
      notes: "Model evaluation runs",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(entriesRef.get());
  // Zero or negative amountCents rejected
  await assertFails(
    entriesRef.doc("fin_bad").set({
      userId: ALICE_UID,
      entryType: "EXPENSE",
      title: "Zero",
      category: "Other",
      amountCents: 0,
      currency: "USD",
      date: "2026-12-04",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    goalsRef.doc("fg_1").set({
      userId: ALICE_UID,
      goalType: "SAVINGS",
      name: "Emergency Runway Fund",
      category: "Savings",
      targetCents: 500000,
      savedCents: 150000,
      currency: "USD",
      targetDate: "2027-06-01",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(goalsRef.get());
  await assertSucceeds(
    goalsRef.doc("fg_1").update({
      savedCents: 200000,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(entriesRef.doc("fin_1").delete());
  await assertSucceeds(goalsRef.doc("fg_1").delete());
});

// --- 7. CAREER & BUSINESS VENTURES ---

test("Career items & Venture items: create, progress/status updates, and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const careerRef = aliceDb.collection("users").doc(ALICE_UID).collection("career_items");
  const ventureRef = aliceDb.collection("users").doc(ALICE_UID).collection("venture_items");

  await assertSucceeds(
    careerRef.doc("car_1").set({
      userId: ALICE_UID,
      itemType: "PORTFOLIO",
      title: "Northstar Personal OS Case Study",
      providerOrStack: "Kotlin, Compose, Firebase",
      status: "ACTIVE",
      progressPercent: 70,
      targetDate: "2026-12-30",
      notes: "Document architecture decisions.",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(careerRef.get());
  await assertSucceeds(
    careerRef.doc("car_1").update({
      progressPercent: 90,
      status: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    ventureRef.doc("ven_1").set({
      userId: ALICE_UID,
      itemType: "CONTENT",
      ventureName: "Northstar Labs",
      title: "Launch Thread: Building an AI Chief of Staff",
      roleOrChannel: "LinkedIn & Substack",
      contactInfo: "",
      status: "SCHEDULED",
      scheduledDate: "2026-12-08",
      notes: "Share screenshots of real workflows.",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ventureRef.get());
  await assertSucceeds(ventureRef.doc("ven_1").update({ status: "PUBLISHED", updatedAt: pastDate(1000) }));
  await assertSucceeds(careerRef.doc("car_1").delete());
  await assertSucceeds(ventureRef.doc("ven_1").delete());
});

// --- 8. WEEKLY REVIEWS ---

test("Weekly reviews: create, update, list, delete, and energy bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("weekly_reviews");

  await assertSucceeds(
    ref.doc("wr_1").set({
      userId: ALICE_UID,
      weekStartDate: "2026-11-30",
      wins: "Completed 4 deep focus blocks and finalized methodology draft.",
      blockers: "Delayed advisor feedback on appendix figures.",
      nextWeekPriorities: "Submit Gates Cambridge draft and ship v2.",
      energyRating: 4,
      tasksCompletedCount: 9,
      focusMinutesLogged: 320,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.get());
  await assertFails(
    ref.doc("wr_bad").set({
      userId: ALICE_UID,
      weekStartDate: "2026-11-30",
      wins: "Invalid rating",
      energyRating: 9,
      tasksCompletedCount: 0,
      focusMinutesLogged: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.doc("wr_1").delete());
});

// --- 9. TOTAL FOCUS RULES & SCHEDULES ---

test("Focus rules & schedules: create, update, blocked attempt increment, and bounds checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const rulesRef = aliceDb.collection("users").doc(ALICE_UID).collection("focus_rules");
  const schedRef = aliceDb.collection("users").doc(ALICE_UID).collection("focus_schedules");

  await assertSucceeds(
    rulesRef.doc("rule_ig").set({
      userId: ALICE_UID,
      packageName: "com.instagram.android",
      appLabel: "Instagram",
      category: "SOCIAL",
      dailyLimitMinutes: 20,
      blockDuringFocus: true,
      requireIntentionPause: true,
      pauseSeconds: 15,
      hiddenFromHome: true,
      pinnedEssential: false,
      blockedAttempts: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(rulesRef.get());
  await assertSucceeds(
    rulesRef.doc("rule_ig").update({
      blockedAttempts: 3,
      updatedAt: pastDate(1000),
    })
  );
  // Reject invalid category and out-of-bounds pauseSeconds
  await assertFails(
    rulesRef.doc("rule_bad").set({
      userId: ALICE_UID,
      packageName: "com.example.bad",
      appLabel: "Bad",
      category: "UNKNOWN",
      dailyLimitMinutes: 10,
      blockDuringFocus: true,
      requireIntentionPause: true,
      pauseSeconds: 2,
      hiddenFromHome: true,
      pinnedEssential: false,
      blockedAttempts: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    schedRef.doc("sched_morning").set({
      userId: ALICE_UID,
      name: "Morning Deep Work",
      startMinutes: 480,
      endMinutes: 690,
      daysOfWeek: ["MON", "TUE", "WED", "THU", "FRI"],
      strictMode: true,
      autoDnd: true,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(schedRef.get());
  await assertSucceeds(
    schedRef.doc("sched_morning").update({
      enabled: false,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    schedRef.doc("sched_bad").set({
      userId: ALICE_UID,
      name: "Invalid time",
      startMinutes: 1500,
      endMinutes: 600,
      strictMode: true,
      autoDnd: false,
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(rulesRef.doc("rule_ig").delete());
  await assertSucceeds(schedRef.doc("sched_morning").delete());
});

