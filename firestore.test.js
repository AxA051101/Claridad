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

function validTransactionPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    type: "EXPENSE",
    amountCents: 4550,
    title: "Supermercado semanal",
    category: "FOOD",
    note: "Frutas y verduras",
    dateEpochDay: 20800,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validEvaluationPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    itemName: "Audífonos inalámbricos",
    amountCents: 12000,
    category: "SHOPPING",
    urgency: "WANT",
    verdict: "WAIT",
    score: 58,
    headline: "Mejor esperar al próximo mes",
    reasoning: "Representa una porción relevante de tu saldo disponible actual.",
    impactSummary: "Usa el 18% de tu balance libre del mes.",
    smartTip: "Aplica la regla de las 48 horas antes de decidir.",
    decision: "PENDING",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validPreferencesPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    currencyCode: "MXN",
    savingsGoalPercent: 20,
    monthlyBudgetCents: 1500000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set(validTransactionPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("evaluations").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .get()
  );
});

test("Owner can create, list, update, and delete valid transactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txCol = aliceDb.collection("users").doc(ALICE_UID).collection("transactions");

  // Create without optional note (mirrors filterValues { it != null })
  const createPayload = validTransactionPayload(ALICE_UID);
  delete createPayload.note;
  await assertSucceeds(txCol.doc("tx_1").set(createPayload));

  // Create income transaction with note
  await assertSucceeds(
    txCol.doc("tx_2").set(
      validTransactionPayload(ALICE_UID, {
        type: "INCOME",
        category: "SALARY",
        title: "Quincena",
        amountCents: 250000,
      })
    )
  );

  // List query matching Kotlin repository
  await assertSucceeds(txCol.get());

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    txCol.doc("tx_1").update({
      title: "Supermercado orgánico",
      amountCents: 5200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete succeeds
  await assertSucceeds(txCol.doc("tx_1").delete());
});

test("Transactions reject invalid payloads, shadow fields, mismatched categories, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceTxCol = aliceDb.collection("users").doc(ALICE_UID).collection("transactions");

  await assertSucceeds(
    aliceTxCol.doc("tx_valid").set(validTransactionPayload(ALICE_UID))
  );

  // Shadow field / @DocumentId 'id' field rejected
  await assertFails(
    aliceTxCol.doc("tx_shadow").set({
      ...validTransactionPayload(ALICE_UID),
      id: "tx_shadow",
    })
  );

  // Mismatched type vs category (INCOME with FOOD) rejected
  await assertFails(
    aliceTxCol.doc("tx_bad_cat").set(
      validTransactionPayload(ALICE_UID, {
        type: "INCOME",
        category: "FOOD",
      })
    )
  );

  // Zero or negative amount rejected
  await assertFails(
    aliceTxCol.doc("tx_zero").set(validTransactionPayload(ALICE_UID, { amountCents: 0 }))
  );

  // Future timestamp rejected
  await assertFails(
    aliceTxCol.doc("tx_future").set(
      validTransactionPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceTxCol.doc("tx_valid").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write rejected
  const bobViewOfAlice = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions");
  await assertFails(bobViewOfAlice.get());
  await assertFails(bobViewOfAlice.doc("tx_valid").get());
  await assertFails(bobViewOfAlice.doc("tx_valid").delete());
});

test("Evaluations allow create, terminal decision lock, and block further edits or spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const evalCol = aliceDb.collection("users").doc(ALICE_UID).collection("evaluations");

  await assertSucceeds(evalCol.doc("eval_1").set(validEvaluationPayload(ALICE_UID)));
  await assertSucceeds(evalCol.get());

  // Transition PENDING -> SAVED succeeds
  await assertSucceeds(
    evalCol.doc("eval_1").update({
      decision: "SAVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: SAVED -> BOUGHT fails
  await assertFails(
    evalCol.doc("eval_1").update({
      decision: "BOUGHT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Mutating AI fields rejected
  await assertSucceeds(evalCol.doc("eval_2").set(validEvaluationPayload(ALICE_UID)));
  await assertFails(
    evalCol.doc("eval_2").update({
      score: 100,
      decision: "BOUGHT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("evaluations").get()
  );
});

test("Preferences allow owner create/update and reject invalid currency or cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const prefDoc = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings")
    .doc("preferences");

  await assertSucceeds(prefDoc.set(validPreferencesPayload(ALICE_UID)));
  await assertSucceeds(prefDoc.get());
  await assertSucceeds(
    prefDoc.update({
      currencyCode: "USD",
      savingsGoalPercent: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unsupported currency rejected
  await assertFails(
    prefDoc.update({
      currencyCode: "BTC",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-preferences doc ID rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("other")
      .set(validPreferencesPayload(ALICE_UID))
  );

  // Cross-user rejected
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .get()
  );
});
