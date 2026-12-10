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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSettings() {
  return {
    topics: [0, 1, 2],
    count: "10",
    custom: 10,
    mode: "study",
    shuffle: true,
    shuffleChoices: true,
  };
}

function validRun(finished) {
  const run = {
    mode: "study",
    index: 0,
    entries: [{ id: "0-0", order: [0, 1, 2, 3], pick: 1, checked: true }],
  };
  if (finished !== undefined) {
    run.finished = finished;
  }
  return run;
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

test("Unauthenticated user cannot read or write profile, stats, or history", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      theme: "system",
      settings: validSettings(),
      marks: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("questionStats").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
});

test("Owner can create, read, and partially update user profile; ghost fields and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      theme: "glass",
      settings: validSettings(),
      marks: ["0-0"],
      session: validRun(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update of theme and marks preserves createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      theme: "dark",
      marks: ["0-0", "0-1"],
      session: null,
      result: validRun(Date.now()),
      updatedAt: updated,
    })
  );

  // Reject mutating createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: updated,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      theme: "light",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject listing /users root collection
  await assertFails(aliceDb.collection("users").get());
});

test("Owner can create, list, and update questionStats; invalid hits or cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("questionStats")
      .doc("0-0")
      .set({
        userId: ALICE_UID,
        questionId: "0-0",
        attempts: 1,
        hits: 0,
        lastCorrect: false,
        step: 0,
        dueMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("questionStats").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("questionStats")
      .doc("0-0")
      .update({
        attempts: 2,
        hits: 1,
        lastCorrect: true,
        step: 1,
        dueMillis: Date.now() + 86400000,
        updatedAt: updated,
      })
  );

  // Invalid: hits > attempts
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("questionStats")
      .doc("0-0")
      .update({
        attempts: 2,
        hits: 3,
        updatedAt: updated,
      })
  );

  // Cross-user read/list/write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("questionStats").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("questionStats")
      .doc("0-0")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("questionStats")
      .doc("0-0")
      .delete()
  );
});

test("Owner can create, list, and delete history attempts; updates are forbidden", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("attempt_1")
      .set({
        userId: ALICE_UID,
        mode: "exam",
        dateMillis: Date.now(),
        total: 10,
        answered: 9,
        right: 8,
        createdAt: created,
      })
  );

  // Matches Kotlin query: orderBy("dateMillis", DESCENDING).limit(60)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .orderBy("dateMillis", "desc")
      .limit(60)
      .get()
  );

  // Immutable: update forbidden
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("attempt_1")
      .update({ right: 10 })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("history").get()
  );

  // Owner delete allowed (used when importing progress backup)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("attempt_1")
      .delete()
  );
});
