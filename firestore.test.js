const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function validProfilePayload(uid, createdAt, updatedAt = createdAt) {
  return {
    userId: uid,
    fullName: "Amina Rahman",
    email: "amina@example.com",
    dailyGoalMinutes: 60,
    language: "bn",
    currentStreak: 7,
    longestStreak: 21,
    totalStudyDays: 45,
    totalFocusMinutes: 2700,
    createdAt,
    updatedAt,
  };
}

test("Unauthenticated users cannot read or write profiles, streaks, achievements, or restrictions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("streakDays").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("achievements").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("restrictions").get()
  );
});

test("Authenticated owner can create and partially update own profile, and API key fields are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Valid partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 90,
      currentStreak: 8,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost/secret field such as geminiApiKey
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      geminiApiKey: "AIzaFakeSecret",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 45,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Listing /users collection is denied even for authenticated users
  await assertFails(aliceDb.collection("users").get());
});

test("Strict cross-user isolation blocks Bob from reading or writing Alice's profile and subcollections", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("streakDays").doc("2026-12-14").set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      completedMinutes: 60,
      goalMinutes: 60,
      goalMet: true,
      recoveryUsed: false,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(ALICE_UID).collection("achievements").doc("first_focus").set({
      userId: ALICE_UID,
      badgeId: "first_focus",
      unlockedAtMillis: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ fullName: "Hijacked" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("streakDays").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("streakDays").doc("2026-12-14").get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("achievements").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("restrictions").get());
});

test("Authenticated owner can create, update, and list own streakDays, achievements, and restrictions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Streak day
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("streakDays").doc("2026-12-14").set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      completedMinutes: 60,
      goalMinutes: 60,
      goalMet: true,
      recoveryUsed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("streakDays").get()
  );

  // Invalid dateKey mismatch must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("streakDays").doc("2026-12-15").set({
      userId: ALICE_UID,
      dateKey: "2026-12-14",
      completedMinutes: 60,
      goalMinutes: 60,
      goalMet: true,
      recoveryUsed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Achievement
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("first_focus").set({
      userId: ALICE_UID,
      badgeId: "first_focus",
      unlockedAtMillis: Date.now() - 2000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("achievements").get()
  );

  // Restriction rule
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("restrictions").doc("rule_1").set({
      userId: ALICE_UID,
      title: "Block Instagram 30 days",
      restrictionType: "BLOCK_FOR_DURATION",
      targets: ["Instagram"],
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("restrictions").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("restrictions").doc("rule_1").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
