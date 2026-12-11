const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid, extra = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Learner",
    nativeLanguageCode: "ar",
    activeTargetLanguageCode: "en",
    enrolledLanguages: ["en", "de"],
    cefrLevel: "A1",
    placementCompleted: false,
    xp: 0,
    hearts: 5,
    streakDays: 1,
    streakFreezeCount: 1,
    lastActiveDate: "2026-12-11",
    lessonsCompletedCount: 0,
    wordsLearnedCount: 0,
    leaderboardOptIn: true,
    league: "Bronze",
    notificationsEnabled: true,
    reminderHour: 19,
    reminderMinute: 0,
    createdAt: past,
    updatedAt: past,
    ...extra,
  };
}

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertFails(unauthDb.collection("leaderboard").where("visible", "==", true).get());
  await assertFails(unauthDb.collection("customContent").where("published", "==", true).get());
});

test("Owner can create and partially update profile; ghost fields and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 120,
      hearts: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow/ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(
      validUserProfile(BOB_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's profile and subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vocabulary").doc("word_1").set({
      userId: ALICE_UID,
      languageCode: "en",
      term: "Hello",
      translation: "مرحبا",
      phonetic: "/həˈloʊ/",
      exampleSentence: "Hello, how are you?",
      topic: "Greetings",
      difficulty: "A1",
      favorite: true,
      srsIntervalDays: 1,
      srsEaseFactor: 2.5,
      nextReviewEpochDay: 20433,
      reviewCount: 1,
      learnedDate: "2026-12-11",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vocabulary").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ xp: 9999, updatedAt: past }));
});

test("Leaderboard enforces visible==true on list queries and owner-only writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      targetLanguageCode: "en",
      cefrLevel: "A2",
      xp: 350,
      dailyXp: 50,
      weeklyXp: 200,
      streakDays: 5,
      league: "Silver",
      visible: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered query succeeds
  await assertSucceeds(bobDb.collection("leaderboard").where("visible", "==", true).get());
  // Unfiltered query fails
  await assertFails(bobDb.collection("leaderboard").get());
  // Bob cannot overwrite Alice's entry
  await assertFails(bobDb.collection("leaderboard").doc(ALICE_UID).update({ xp: 0, updatedAt: past }));
});

test("Conversations, lessonProgress, and reports follow strict rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("sess_1").set({
      userId: ALICE_UID,
      languageCode: "en",
      persona: "Friendly Cafe Barista",
      topic: "Ordering Coffee",
      level: "A1",
      summary: "Practiced polite ordering.",
      messages: [{ role: "user", text: "Hello, one coffee please." }],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("en_u1_l1").set({
      userId: ALICE_UID,
      languageCode: "en",
      unitId: "u1",
      lessonId: "l1",
      scorePercent: 95,
      xpEarned: 25,
      completed: true,
      attempts: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      userId: ALICE_UID,
      targetId: "en_u1_l1",
      reason: "Typo in hint",
      status: "open",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Non-owner cannot list all reports without userId filter
  await assertFails(aliceDb.collection("reports").get());
  await assertSucceeds(aliceDb.collection("reports").where("userId", "==", ALICE_UID).get());
});

test("Admin checks prevent email spoofing when email_verified is false", async () => {
  const spoofedDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "altarykh69@gmail.com",
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "altarykh69@gmail.com",
    email_verified: true,
  }).firestore();
  const past = new Date(Date.now() - 5000);

  const contentPayload = {
    authorId: ADMIN_UID,
    contentType: "lesson",
    languageCode: "en",
    title: "Airport Check-in",
    body: "Where is gate B4?",
    translation: "أين البوابة B4؟",
    level: "A2",
    published: true,
    createdAt: past,
    updatedAt: past,
  };

  await assertFails(spoofedDb.collection("customContent").doc("c_1").set(contentPayload));
  await assertSucceeds(realAdminDb.collection("customContent").doc("c_1").set(contentPayload));
});
