const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validNazrPayload(uid, overrides = {}) {
  const created = new Date(Date.now() - 10000);
  return {
    userId: uid,
    title: "ختم صلوات برای سلامتی",
    intention: "سلامتی و عاقبت‌به‌خیری خانواده",
    category: "PRAYER",
    status: "ACTIVE",
    conditionType: "UNCONDITIONAL",
    targetCount: 1000,
    completedCount: 100,
    unitLabel: "صلوات",
    reminderEnabled: true,
    reminderFrequency: "DAILY",
    reminderHour: 9,
    reminderMinute: 30,
    dueDateMillis: 0,
    vowDateMillis: Date.now() - 86400000,
    fulfilledDateMillis: 0,
    notes: "هر روز صبح بعد از نماز",
    createdAt: created,
    updatedAt: created,
    ...overrides,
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

test("Unauthenticated user cannot read, list, or write nazrs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ref = unauthDb.collection("users").doc(ALICE_UID).collection("nazrs");
  await assertFails(ref.get());
  await assertFails(ref.doc("nazr_1").get());
  await assertFails(ref.doc("nazr_1").set(validNazrPayload(ALICE_UID)));
});

test("Owner can create, read, list, update progress, toggle reminder, edit, and delete nazr", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("nazrs");
  const docRef = col.doc("nazr_1");

  // Create
  await assertSucceeds(docRef.set(validNazrPayload(ALICE_UID)));

  // List (exact Kotlin repository query)
  await assertSucceeds(col.get());

  // Get
  await assertSucceeds(docRef.get());

  // Partial update: progress & status
  await assertSucceeds(
    docRef.update({
      completedCount: 1000,
      status: "FULFILLED",
      fulfilledDateMillis: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: reminder toggle
  await assertSucceeds(
    docRef.update({
      reminderEnabled: false,
      reminderFrequency: "NONE",
      reminderHour: 20,
      reminderMinute: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial update: full edit
  await assertSucceeds(
    docRef.update({
      title: "ختم ۱۴۰۰۰ صلوات",
      intention: "شفای بیماران",
      category: "PRAYER",
      status: "ACTIVE",
      conditionType: "CONDITIONAL",
      targetCount: 14000,
      completedCount: 500,
      unitLabel: "صلوات",
      reminderEnabled: true,
      reminderFrequency: "WEEKLY",
      reminderHour: 18,
      reminderMinute: 15,
      dueDateMillis: Date.now() + 86400000 * 30,
      vowDateMillis: Date.now() - 86400000,
      fulfilledDateMillis: 0,
      notes: "پنجشنبه‌ها",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Delete
  await assertSucceeds(docRef.delete());
});

test("Cross-user access is completely denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("nazrs")
      .doc("bob_nazr")
      .set(validNazrPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("nazrs");
  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_nazr").get());
  await assertFails(
    bobCol.doc("bob_nazr").update({
      completedCount: 200,
      status: "ACTIVE",
      fulfilledDateMillis: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobCol.doc("bob_nazr").delete());
  await assertFails(bobCol.doc("injected").set(validNazrPayload(BOB_UID)));
});

test("Schema, ghost fields, immutable fields, and bounds are strictly enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("nazrs");

  // Reject redundant @DocumentId 'id' key on create
  await assertFails(
    col.doc("bad_id_field").set(validNazrPayload(ALICE_UID, { id: "bad_id_field" }))
  );

  // Reject ghost field on create
  await assertFails(
    col.doc("ghost").set(validNazrPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject completedCount > targetCount
  await assertFails(
    col
      .doc("bad_count")
      .set(validNazrPayload(ALICE_UID, { targetCount: 10, completedCount: 11 }))
  );

  // Reject reminderEnabled = true with reminderFrequency = 'NONE'
  await assertFails(
    col.doc("bad_reminder").set(
      validNazrPayload(ALICE_UID, {
        reminderEnabled: true,
        reminderFrequency: "NONE",
      })
    )
  );

  // Reject future createdAt timestamp
  await assertFails(
    col.doc("future_ts").set(
      validNazrPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Reject invalid category enum
  await assertFails(
    col.doc("bad_cat").set(validNazrPayload(ALICE_UID, { category: "INVALID" }))
  );

  // Reject immutable createdAt mutation on update
  await assertSucceeds(col.doc("valid_doc").set(validNazrPayload(ALICE_UID)));
  await assertFails(
    col.doc("valid_doc").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject userId spoofing on update
  await assertFails(
    col.doc("valid_doc").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
