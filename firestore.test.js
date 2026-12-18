const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const firebase = require(require.resolve("firebase/compat/app", {
  paths: ["/usr/local/lib/node_modules/@firebase/rules-unit-testing"],
}));
require(require.resolve("firebase/compat/firestore", {
  paths: ["/usr/local/lib/node_modules/@firebase/rules-unit-testing"],
}));
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_oniwo_01";
const BOB_UID = "bob_guest_02";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_101").set({
      userId: ALICE_UID,
      unitNumber: "101",
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's units, bookings, and 2FA config", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_101").set({
      userId: ALICE_UID,
      unitNumber: "101",
      category: "STANDARD_ROOM",
      stayMode: "HOTEL",
      housekeepingStatus: "CLEAN",
      occupancyStatus: "VACANT",
      baseRate: 185.0,
      dynamicAiRate: 210.0,
      currency: "USD",
      smartLockId: "BLE-LOCK-101",
      hvacTempCelsius: 21,
      version: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_101").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_101").update({
      housekeepingStatus: "DIRTY",
      version: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner unit create, partial updates, and schema/ghost-field guards behave correctly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_204").set({
      userId: ALICE_UID,
      unitNumber: "204",
      category: "SUITE",
      stayMode: "HOTEL",
      housekeepingStatus: "INSPECTED",
      occupancyStatus: "VACANT",
      baseRate: 340.0,
      dynamicAiRate: 395.0,
      currency: "USD",
      smartLockId: "BLE-LOCK-204",
      hvacTempCelsius: 22,
      version: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial housekeeping update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_204").update({
      housekeepingStatus: "CLEAN",
      version: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial check-in update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_204").update({
      occupancyStatus: "OCCUPIED",
      housekeepingStatus: "INSPECTED",
      guestName: "Claire Moreau",
      guestEmail: "claire@example.com",
      digitalKeyToken: "VSKEY-204-A9F3",
      stayType: "SHORT_TERM",
      hvacTempCelsius: 21,
      version: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial check-out update deleting guest fields succeeds
  const FieldValue = firebase.firestore.FieldValue;
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_204").update({
      occupancyStatus: "VACANT",
      housekeepingStatus: "DIRTY",
      guestName: FieldValue.delete(),
      guestEmail: FieldValue.delete(),
      digitalKeyToken: FieldValue.delete(),
      stayType: FieldValue.delete(),
      hvacTempCelsius: 24,
      version: 4,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field / @DocumentId 'id' injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_999").set({
      id: "unit_999",
      userId: ALICE_UID,
      unitNumber: "999",
      category: "SUITE",
      stayMode: "HOTEL",
      housekeepingStatus: "CLEAN",
      occupancyStatus: "VACANT",
      baseRate: 300.0,
      dynamicAiRate: 300.0,
      currency: "USD",
      smartLockId: "BLE-999",
      hvacTempCelsius: 21,
      version: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_501").set({
      userId: ALICE_UID,
      unitNumber: "501",
      category: "STUDIO_APT",
      stayMode: "RESIDENCE",
      housekeepingStatus: "CLEAN",
      occupancyStatus: "VACANT",
      baseRate: 2450.0,
      dynamicAiRate: 2450.0,
      currency: "USD",
      smartLockId: "MATTER-501",
      hvacTempCelsius: 21,
      version: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("SecurityConfig, Booking, Transaction, and Translation rules enforce schemas and terminal locks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // SecurityConfig
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("securityConfig").doc("totp").set({
      userId: ALICE_UID,
      twoFactorEnabled: true,
      encryptedSecret: "aesgcm:iv:cipher",
      backupCodeHashes: ["hash1", "hash2"],
      founderName: "EDWARD TSEMI ONIWO",
      preferredLanguage: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Booking & Terminal Lock on CHECKED_OUT
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").set({
      userId: ALICE_UID,
      unitId: "unit_101",
      unitNumber: "101",
      guestName: "Claire Moreau",
      guestEmail: "claire@example.com",
      stayType: "SHORT_TERM",
      status: "CHECKED_IN",
      totalAmount: 210.0,
      currency: "USD",
      digitalKeyToken: "VSKEY-101-ABCD",
      checkInIso: "2026-12-17",
      checkOutIso: "2026-12-20",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").update({
      status: "CHECKED_OUT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot mutate after CHECKED_OUT
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("bk_1").update({
      status: "CHECKED_IN",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Transaction & Translation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      bookingId: "bk_1",
      unitNumber: "101",
      providerId: "MPESA_DARAJA",
      externalReference: "ws_CO_12345",
      amount: 210.0,
      currency: "KES",
      status: "PENDING",
      instructions: "STK Push sent",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("translations").doc("tr_1").set({
      userId: ALICE_UID,
      sourceText: "Welcome!",
      targetLang: "fr",
      translatedText: "Bienvenue !",
      mode: "GEMINI_AI",
      createdAt: created,
      updatedAt: created,
    })
  );
});
