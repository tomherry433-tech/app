const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_med_123";
const BOB_UID = "bob_med_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function validProfile(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    fullName: "Dr. Ayesha",
    email: "ayesha@example.com",
    examType: "MDCAT",
    subjects: ["Biology", "Chemistry", "Physics"],
    targetExamDate: "2026-12-31",
    dailyStudyHours: 4.0,
    preferredSlot: "MORNING",
    dailyMcqGoal: 50,
    onboardingDone: true,
    streakDays: 1,
    lastStudyDate: "2026-12-11",
    notificationsEnabled: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validChapter(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    subject: "Biology",
    title: "Chapter 5 - Cell Biology",
    sourceType: "PHOTO",
    pageCount: 2,
    extractedText: "Mitochondria produce ATP through oxidative phosphorylation.",
    clarityWarning: "",
    importantPoints: ["Cell is the basic unit of life.", "Mitochondria produce ATP."],
    chapterSummary: "Overview of cellular organelles and homeostasis.",
    revisionNotes: "Review cristae and ATP synthase.",
    mcqs: [
      {
        id: "mcq_1",
        question: "Which organelle is known as the powerhouse of the cell?",
        options: ["Nucleus", "Mitochondria", "Ribosome", "Lysosome"],
        correctIndex: 1,
        explanation: "Mitochondria generate ATP.",
        difficulty: "EASY",
        topic: "Organelles",
      },
    ],
    qaItems: [
      {
        id: "qa_1",
        question: "What is homeostasis?",
        answer: "Maintenance of a stable internal environment.",
        category: "SHORT",
        topic: "Homeostasis",
      },
    ],
    completed: false,
    revisionStage: 0,
    nextRevisionDate: "2026-12-12",
    createdAt: now,
    updatedAt: now,
  };
}

function validSchedule(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    subject: "Biology",
    chapterTitle: "Chapter 5 - Cell Biology",
    dayOfWeek: 0,
    scheduledDate: "2026-12-11",
    hour: 8,
    minute: 0,
    durationMinutes: 45,
    breakMinutes: 5,
    repeatMode: "DAILY",
    alarmEnabled: true,
    alarmRequestCode: 10042,
    status: "UPCOMING",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any user data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("chapters").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("schedules").get());
});

test("User profile create, partial update, shadow field block, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      streakDays: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      streakDays: 3,
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Reject cross-user access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ fullName: "Hacked", updatedAt: new Date(Date.now() - 500) }));
});

test("Chapters CRUD, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chapters").doc("chap_1").set(validChapter(ALICE_UID))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("chapters").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chapters").doc("chap_1").update({
      completed: true,
      revisionStage: 1,
      nextRevisionDate: "2026-12-14",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' inside body
  const withId = { ...validChapter(ALICE_UID), id: "chap_2" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("chapters").doc("chap_2").set(withId)
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chapters").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chapters").doc("chap_1").delete());
});

test("Schedules, FocusSessions, Mistakes, MockTests, and PdfExports CRUD & bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Schedule
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("sched_1").set(validSchedule(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("sched_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Focus Session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      subject: "Biology",
      chapterTitle: "Chapter 5",
      durationMinutes: 25,
      topicCompleted: true,
      dateKey: "2026-12-11",
      createdAt: now,
    })
  );
  // Sessions are immutable
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").update({ durationMinutes: 90 })
  );

  // Mistake Item
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("mistakes").doc("mis_1").set({
      userId: ALICE_UID,
      subject: "Biology",
      chapterTitle: "Chapter 5",
      topic: "Organelles",
      question: "Which organelle produces ATP?",
      options: ["Nucleus", "Mitochondria", "Ribosome", "Lysosome"],
      correctIndex: 1,
      selectedIndex: 0,
      explanation: "Mitochondria generate ATP via oxidative phosphorylation.",
      difficulty: "EASY",
      mastered: false,
      reviewCount: 0,
      nextRevisionDate: "2026-12-12",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("mistakes").doc("mis_1").update({
      mastered: true,
      reviewCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Mock Test Record
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("mock_tests").doc("mock_1").set({
      userId: ALICE_UID,
      title: "Biology Chapter 5 Quiz",
      subject: "Biology",
      mode: "CHAPTER",
      totalQuestions: 10,
      correctCount: 8,
      wrongCount: 2,
      durationSeconds: 300,
      weakTopics: ["Cellular Respiration"],
      dateKey: "2026-12-11",
      createdAt: now,
    })
  );

  // PDF Export Record
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pdf_exports").doc("pdf_1").set({
      userId: ALICE_UID,
      title: "Cell Biology Study Package",
      subject: "Biology",
      chapterTitle: "Chapter 5",
      packageMode: "COMPLETE",
      fileName: "cell_biology_package.pdf",
      localFilePath: "/data/user/0/app/files/pdfs/cell_biology_package.pdf",
      pageCount: 4,
      createdAt: now,
    })
  );

  // Cross-user list denial across subcollections
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("schedules").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mistakes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mock_tests").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("pdf_exports").get());
});

test("Schedule create and immediate full-field update succeed even with minor server clock skew", async () => {
  const uid = "4RvAyrPzVoa9Uo8tV4IyXkWC0v42";
  const schedId = "vORI8M3soVg5AZDdgKWu";
  const userDb = testEnv.authenticatedContext(uid).firestore();
  const slightSkew = new Date(Date.now() + 1500);

  await assertSucceeds(
    userDb.collection("users").doc(uid).collection("schedules").doc(schedId).set({
      ...validSchedule(uid),
      createdAt: slightSkew,
      updatedAt: slightSkew,
    })
  );

  await assertSucceeds(
    userDb.collection("users").doc(uid).collection("schedules").doc(schedId).update({
      subject: "Biology",
      chapterTitle: "Chapter 5 - Cell Biology",
      dayOfWeek: 0,
      scheduledDate: "2026-12-11",
      hour: 9,
      minute: 30,
      durationMinutes: 60,
      breakMinutes: 5,
      repeatMode: "DAILY",
      alarmEnabled: false,
      alarmRequestCode: 1001,
      status: "UPCOMING",
      updatedAt: new Date(Date.now() + 2000),
    })
  );
});
