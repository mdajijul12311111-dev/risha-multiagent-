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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSettings(uid, nowPast) {
  return {
    userId: uid,
    persona: "FEMALE",
    voiceSpeed: 1.0,
    ambienceMode: "OFF",
    assistantMode: "COMMAND_ONLY",
    ttsProxyUrl: "",
    commandTimeoutSec: 6,
    hangoutTimeoutSec: 180,
    liveCallTimeoutSec: 600,
    mediumTrustThreshold: 0.68,
    highTrustThreshold: 0.85,
    darkTheme: true,
    languageTag: "bn-BD",
    createdAt: nowPast,
    updatedAt: nowPast,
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

test("Unauthenticated user: cannot read or write settings or notes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set(
      validSettings(ALICE_UID, past)
    )
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      content: "Secret note",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner: valid settings create, partial update, and immutable field protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const prefsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences");

  await assertSucceeds(prefsRef.set(validSettings(ALICE_UID, created)));
  await assertSucceeds(prefsRef.get());

  // Valid partial update (HTTPS proxy, Ethan persona, updatedAt)
  await assertSucceeds(
    prefsRef.update({
      persona: "MALE",
      ttsProxyUrl: "https://tts.example.com/speak",
      displayName: "Aziz",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject HTTP proxy URL
  await assertFails(
    prefsRef.update({
      ttsProxyUrl: "http://insecure.example.com/speak",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid threshold gap
  await assertFails(
    prefsRef.update({
      mediumTrustThreshold: 0.86,
      highTrustThreshold: 0.88,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    prefsRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    prefsRef.update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    prefsRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject wrong settings doc ID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("other").set(
      validSettings(ALICE_UID, created)
    )
  );
});

test("Owner: notes create, list, update, delete & negative validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("notes");
  const created = new Date(Date.now() - 10000);

  // Empty list allowed for owner
  await assertSucceeds(notesCol.get());

  // Valid create (no `id` field)
  await assertSucceeds(
    notesCol.doc("note_1").set({
      userId: ALICE_UID,
      content: "Remember Elena voice preference",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject `@DocumentId` id field stored inside document
  await assertFails(
    notesCol.doc("note_2").set({
      id: "note_2",
      userId: ALICE_UID,
      content: "Should fail",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject empty or oversized content
  await assertFails(
    notesCol.doc("note_empty").set({
      userId: ALICE_UID,
      content: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    notesCol.doc("note_big").set({
      userId: ALICE_UID,
      content: "a".repeat(1001),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid update
  await assertSucceeds(
    notesCol.doc("note_1").update({
      content: "Updated note content",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid delete
  await assertSucceeds(notesCol.doc("note_1").delete());
});

test("Cross-user isolation: Alice cannot read, list, update, or delete Bob's data", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).collection("settings").doc("preferences").set(
      validSettings(BOB_UID, created)
    );
    await db.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").set({
      userId: BOB_UID,
      content: "Bob private note",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("preferences").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("preferences").update({
      persona: "MALE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").delete());
});
