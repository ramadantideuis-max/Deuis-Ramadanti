const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_emp_01";
const BOB_UID = "bob_emp_02";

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

function validProfilePayload(uid, now) {
  return {
    userId: uid,
    fullName: "Budi Santoso",
    email: "budi@perusahaan.co.id",
    employeeId: "EMP-1024",
    department: "Operasional",
    position: "Staf Senior",
    workStartTime: "08:00",
    workEndTime: "17:00",
    workModeDefault: "WFO",
    createdAt: now,
    updatedAt: now,
  };
}

function validCheckInPayload(uid, dateKey, now) {
  return {
    userId: uid,
    dateKey,
    checkInTime: "07:55:12",
    checkInEpochMs: now.getTime(),
    workMode: "WFO",
    status: "TEPAT_WAKTU",
    locationLabel: "Jakarta Pusat",
    note: "Mulai kerja pagi",
    createdAt: now,
    updatedAt: now,
  };
}

function validLeavePayload(uid, now) {
  return {
    userId: uid,
    type: "CUTI",
    startDate: "2026-12-24",
    endDate: "2026-12-25",
    daysCount: 2,
    reason: "Keperluan keluarga akhir tahun",
    status: "MENUNGGU",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("attendance").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("leaveRequests").get()
  );
});

test("User profile: owner create, partial update, immutable email/createdAt, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );

  // Owner read succeeds; list denied; cross-user read denied
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      department: "Teknologi",
      position: "Engineer",
      workModeDefault: "WFH",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject email mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "spoof@evil.com",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Future Time",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Attendance: check-in, check-out, edit note, reject tampering and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const dateKey = "2026-12-19";
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc(dateKey);

  // Empty collection list succeeds for owner, fails for other user
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("attendance").get()
  );

  // Reject extra `id` field
  await assertFails(
    ref.set({ id: dateKey, ...validCheckInPayload(ALICE_UID, dateKey, created) })
  );

  // Valid check-in
  await assertSucceeds(ref.set(validCheckInPayload(ALICE_UID, dateKey, created)));

  // Reject check-in time tampering
  await assertFails(
    ref.update({
      checkInTime: "07:00:00",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid check-out
  const checkOutNow = new Date(Date.now() - 2000);
  await assertSucceeds(
    ref.update({
      checkOutTime: "17:05:00",
      checkOutEpochMs: checkOutNow.getTime(),
      durationMinutes: 540,
      status: "TEPAT_WAKTU",
      checkOutLocationLabel: "Jakarta Pusat",
      updatedAt: checkOutNow,
    })
  );

  // Reject duplicate check-out mutation once checked out
  await assertFails(
    ref.update({
      checkOutTime: "18:00:00",
      checkOutEpochMs: Date.now() - 1000,
      durationMinutes: 600,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid note-only edit after check-out
  await assertSucceeds(
    ref.update({
      note: "Menyelesaikan laporan bulanan",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject deleting attendance record
  await assertFails(ref.delete());

  // Cross-user read & write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("attendance").doc(dateKey).get()
  );
});

test("Leave requests: create pending, update/delete pending, reject self-approval and editing finalized", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("leaveRequests");

  // Reject self-approved creation
  await assertFails(
    col.doc("req_bad").set({ ...validLeavePayload(ALICE_UID, now), status: "DISETUJUI" })
  );

  // Reject invalid date range
  await assertFails(
    col.doc("req_bad_date").set({
      ...validLeavePayload(ALICE_UID, now),
      startDate: "2026-12-28",
      endDate: "2026-12-25",
    })
  );

  // Valid pending request creation
  await assertSucceeds(col.doc("req_1").set(validLeavePayload(ALICE_UID, now)));

  // List matches repository query
  await assertSucceeds(col.orderBy("createdAt", "desc").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("leaveRequests").get()
  );

  // Owner can edit reason while pending
  await assertSucceeds(
    col.doc("req_1").update({
      reason: "Cuti tahunan bersama keluarga",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner cannot self-approve
  await assertFails(
    col.doc("req_1").update({
      status: "DISETUJUI",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can cancel/delete pending request
  await assertSucceeds(col.doc("req_1").delete());

  // Approved request is terminal (cannot edit or delete)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaveRequests")
      .doc("req_approved")
      .set({ ...validLeavePayload(ALICE_UID, now), status: "DISETUJUI" });
  });
  await assertFails(
    col.doc("req_approved").update({
      reason: "Ubah setelah disetujui",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(col.doc("req_approved").delete());
});
