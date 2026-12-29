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

  // Valid partial update (HTTPS proxy, Ethan persona, voiceLockTtlMinutes, updatedAt)
  await assertSucceeds(
    prefsRef.update({
      persona: "MALE",
      ttsProxyUrl: "https://tts.example.com/speak",
      voiceLockTtlMinutes: 5,
      displayName: "Aziz",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid every-action (0) and 30m timeouts
  await assertSucceeds(
    prefsRef.update({
      voiceLockTtlMinutes: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    prefsRef.update({
      voiceLockTtlMinutes: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid voiceLockTtlMinutes value or type
  await assertFails(
    prefsRef.update({
      voiceLockTtlMinutes: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    prefsRef.update({
      voiceLockTtlMinutes: "15",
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

  // Singleton collection listing must be blocked even for owner
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").get()
  );
});

test("Owner: notes create, list, update, delete & negative validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("notes");
  const created = new Date(Date.now() - 10000);

  // Empty list allowed for owner (including ordered + paginated query matching observeNotes)
  await assertSucceeds(notesCol.get());
  await assertSucceeds(notesCol.orderBy("createdAt", "desc").limit(30).get());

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
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("voice_enrollments").doc("primary").get()
  );
});

test("Voice enrollments: owner salted SHA-256 enroll/update/delete & strict validation", async () => {
  const created = new Date(Date.now() - 10000);
  const hash1 = "a".repeat(64);
  const hash2 = "b".repeat(64);
  const salt = "0123456789abcdef0123456789abcdef";

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("voice_enrollments").doc("primary").set({
      userId: ALICE_UID,
      persona: "FEMALE",
      saltHex: salt,
      sampleHashes: [hash1],
      sampleCount: 1,
      linkedToSession: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const enrollRef = aliceDb.collection("users").doc(ALICE_UID).collection("voice_enrollments").doc("primary");

  // Valid create
  await assertSucceeds(
    enrollRef.set({
      userId: ALICE_UID,
      persona: "FEMALE",
      saltHex: salt,
      sampleHashes: [hash1],
      sampleCount: 1,
      linkedToSession: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid update adding second sample hash
  await assertSucceeds(
    enrollRef.update({
      persona: "BOTH",
      sampleHashes: [hash1, hash2],
      sampleCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid hash format
  await assertFails(
    enrollRef.update({
      sampleHashes: ["not-a-valid-sha256-hash"],
      sampleCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mismatched sampleCount
  await assertFails(
    enrollRef.update({
      sampleHashes: [hash1],
      sampleCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject oversized list (>10)
  await assertFails(
    enrollRef.update({
      sampleHashes: Array(11).fill(hash1),
      sampleCount: 11,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject shadow field
  await assertFails(
    enrollRef.update({
      rawAudioBase64: "should_be_rejected",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject wrong doc ID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("voice_enrollments").doc("other").set({
      userId: ALICE_UID,
      persona: "MALE",
      saltHex: salt,
      sampleHashes: [hash1],
      sampleCount: 1,
      linkedToSession: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Singleton collection listing must be blocked even for owner
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("voice_enrollments").get()
  );

  // Valid delete/revoke
  await assertSucceeds(enrollRef.delete());
});

test("Voice verification state: encrypted AES-256-GCM schema, anti-rollback & isolation", async () => {
  const created = new Date(Date.now() - 10000);
  const validIv = "AAAAAAAAAAAAAAAA"; // 16 Base64 chars (12 bytes)
  const validCiphertext = "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB"; // 32 Base64 chars
  const validAad = "c".repeat(64);

  function validEnvelope(uid, rev = 1, state = "ACTIVE") {
    return {
      userId: uid,
      schemaVersion: 1,
      keyId: "ak_v1_0123456789abcdef",
      algorithm: "AES-256-GCM",
      ivBase64: validIv,
      ciphertextBase64: validCiphertext,
      aadDigestHex: validAad,
      payloadState: state,
      syncRevision: rev,
      createdAt: created,
      updatedAt: created,
    };
  }

  // Unauthenticated denied
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("voice_verification_state").doc("primary").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("voice_verification_state").doc("primary").set(
      validEnvelope(ALICE_UID)
    )
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const stateRef = aliceDb.collection("users").doc(ALICE_UID).collection("voice_verification_state").doc("primary");

  // Reject initial create with syncRevision != 1
  await assertFails(stateRef.set(validEnvelope(ALICE_UID, 2)));

  // Reject wrong doc ID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("voice_verification_state").doc("secondary").set(
      validEnvelope(ALICE_UID, 1)
    )
  );

  // Reject unsupported algorithm
  await assertFails(
    stateRef.set({ ...validEnvelope(ALICE_UID, 1), algorithm: "AES-128-CBC" })
  );

  // Reject invalid AAD digest
  await assertFails(
    stateRef.set({ ...validEnvelope(ALICE_UID, 1), aadDigestHex: "short" })
  );

  // Reject invalid payloadState
  await assertFails(
    stateRef.set({ ...validEnvelope(ALICE_UID, 1), payloadState: "UNKNOWN" })
  );

  // Reject shadow field
  await assertFails(
    stateRef.set({ ...validEnvelope(ALICE_UID, 1), rawVerified: true })
  );

  // Valid create
  await assertSucceeds(stateRef.set(validEnvelope(ALICE_UID, 1, "ACTIVE")));
  await assertSucceeds(stateRef.get());

  // Singleton list denied even for owner
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("voice_verification_state").get()
  );

  // Cross-user Bob cannot read, update, or delete Alice's state
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const bobRefToAlice = bobDb.collection("users").doc(ALICE_UID).collection("voice_verification_state").doc("primary");
  await assertFails(bobRefToAlice.get());
  await assertFails(
    bobRefToAlice.update({
      payloadState: "LOCKED",
      syncRevision: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobRefToAlice.delete());

  // Anti-rollback: cannot reuse revision 1 or skip to revision 3
  await assertFails(
    stateRef.update({
      ciphertextBase64: "CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC",
      payloadState: "LOCKED",
      syncRevision: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    stateRef.update({
      ciphertextBase64: "CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC",
      payloadState: "LOCKED",
      syncRevision: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid monotonic update (rev 1 -> 2)
  await assertSucceeds(
    stateRef.update({
      ciphertextBase64: "CCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC",
      payloadState: "LOCKED",
      syncRevision: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot mutate immutable algorithm or schemaVersion
  await assertFails(
    stateRef.update({
      schemaVersion: 2,
      syncRevision: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid delete
  await assertSucceeds(stateRef.delete());
});

test("Audit events: append-only high-risk log schema, ordered query & isolation", async () => {
  const created = new Date(Date.now() - 10000);
  function validAuditEvent(uid, overrides = {}) {
    return {
      userId: uid,
      riskLevel: "HIGH_RISK",
      gateStatus: "BLOCKED",
      category: "Call",
      summary: "[VOICE_LOCK] নিরাপত্তা: কল ডায়াল ব্লক করা হয়েছে।",
      createdAt: created,
      ...overrides,
    };
  }

  // Unauthenticated denied
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const unauthCol = unauthDb.collection("users").doc(ALICE_UID).collection("audit_events");
  await assertFails(unauthCol.get());
  await assertFails(unauthCol.doc("evt_1").set(validAuditEvent(ALICE_UID)));

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCol = aliceDb.collection("users").doc(ALICE_UID).collection("audit_events");

  // Valid create + ordered limit(25) query matching observeAuditEvents
  await assertSucceeds(aliceCol.doc("evt_1").set(validAuditEvent(ALICE_UID)));
  await assertSucceeds(
    aliceCol.doc("evt_2").set(
      validAuditEvent(ALICE_UID, {
        riskLevel: "MEDIUM_RISK",
        gateStatus: "AWAITING_CONFIRM",
        category: "Settings",
        summary: "[SECURITY] সিস্টেম: কনফার্মেশন অপেক্ষমাণ।",
        createdAt: new Date(Date.now() - 5000),
      })
    )
  );
  await assertSucceeds(aliceCol.orderBy("createdAt", "desc").limit(25).get());

  // Append-only: update must be denied even for owner
  await assertFails(
    aliceCol.doc("evt_1").update({
      gateStatus: "ALLOWED",
    })
  );

  // Invalid riskLevel, gateStatus, and shadow field denied
  await assertFails(
    aliceCol.doc("evt_bad_risk").set(validAuditEvent(ALICE_UID, { riskLevel: "LOW_RISK" }))
  );
  await assertFails(
    aliceCol.doc("evt_bad_gate").set(validAuditEvent(ALICE_UID, { gateStatus: "INFO" }))
  );
  await assertFails(
    aliceCol.doc("evt_shadow").set(validAuditEvent(ALICE_UID, { rawAudio: "nope" }))
  );

  // Cross-user Bob cannot read, list, update, or delete Alice's audit events
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const bobCol = bobDb.collection("users").doc(ALICE_UID).collection("audit_events");
  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("evt_1").get());
  await assertFails(bobCol.doc("evt_1").set(validAuditEvent(BOB_UID)));
  await assertFails(bobCol.doc("evt_1").delete());

  // Owner can delete their own audit event
  await assertSucceeds(aliceCol.doc("evt_1").delete());
});


