const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "tgmreis-fms-rules-test";
const RULES_PATH = "./firestore.rules";

let testEnv;

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 3600000) {
  return new Date(Date.now() + offsetMs);
}

function validProfilePayload(uid, ts = pastDate()) {
  return {
    uid,
    email: "officer@tgmreis.gov.in",
    displayName: "Finance Officer",
    deskRole: "ADMIN",
    schoolName: "TGMRSJC BALKONDA BOYS-1",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBillPayload(uid, localBillId = 1, ts = pastDate()) {
  return {
    userId: uid,
    localBillId,
    billType: "DIET",
    financialYear: "2026-27",
    billMonth: "NOVEMBER",
    billYear: 2026,
    status: "DRAFT",
    grossTotal: "167790",
    itTotal: "1822",
    netTotal: "165968",
    advanceTotal: "39620",
    pmuTotal: "184798.21",
    entryCount: 6,
    pmuItemCount: 45,
    verifiedBy: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validVendorPayload(uid, localVendorId = 1, ts = pastDate()) {
  return {
    userId: uid,
    localVendorId,
    vendorName: "K.MANJULA (Veg)",
    accountNumber: "41641147632",
    ifscCode: "SBIN0020389",
    bankName: "STATE BANK OF INDIA",
    branchName: "BALKONDA",
    panNumber: "ABCDE1234F",
    defaultItPercent: "1",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBackupPayload(uid, ts = pastDate()) {
  return {
    userId: uid,
    label: "Nov 2026 Verified Backup",
    schoolName: "TGMRSJC BALKONDA BOYS-1",
    billCount: 2,
    vendorCount: 10,
    payloadJson: '{"version":1,"bills":[]}',
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAuditPayload(uid, ts = pastDate()) {
  return {
    userId: uid,
    actorEmail: "officer@tgmreis.gov.in",
    deskRole: "ADMIN",
    action: "VERIFY_APPROVE",
    entityType: "BILL",
    entityId: "1",
    details: "Approved November 2026 diet bill after compulsory checks.",
    createdAt: ts,
  };
}

describe("TGMREIS FMS Firestore Security Rules", () => {
  before(async () => {
    const rules = fs.readFileSync(RULES_PATH, "utf8");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: "127.0.0.1",
        port: 8085,
        rules,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  it("denies all unauthenticated reads and writes and unknown collections", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.doc("users/user_a").get());
    await assertFails(anonDb.doc("users/user_a").set(validProfilePayload("user_a")));
    await assertFails(anonDb.collection("users/user_a/bills").get());
    await assertFails(anonDb.doc("random_collection/doc1").set({ foo: "bar" }));
  });

  it("allows owner CRUD on user profile, blocks cross-user access and uid/createdAt mutation", async () => {
    const aliceDb = testEnv.authenticatedContext("alice_uid").firestore();
    const bobDb = testEnv.authenticatedContext("bob_uid").firestore();

    await assertSucceeds(aliceDb.doc("users/alice_uid").set(validProfilePayload("alice_uid")));
    await assertSucceeds(aliceDb.doc("users/alice_uid").get());

    // Cross-user access denied
    await assertFails(bobDb.doc("users/alice_uid").get());
    await assertFails(bobDb.doc("users/alice_uid").update({ deskRole: "OFFICER", updatedAt: pastDate(500) }));
    await assertFails(bobDb.doc("users/alice_uid").delete());

    // Listing /users collection denied
    await assertFails(aliceDb.collection("users").get());

    // Exact Kotlin update payload succeeds
    await assertSucceeds(
      aliceDb.doc("users/alice_uid").update({
        email: "officer@tgmreis.gov.in",
        displayName: "Finance Officer Updated",
        deskRole: "OFFICER",
        schoolName: "TGMRSJC BALKONDA BOYS-1",
        updatedAt: pastDate(500),
      })
    );

    // Mutating immutable uid or createdAt or invalid deskRole fails
    await assertFails(aliceDb.doc("users/alice_uid").update({ uid: "bob_uid", updatedAt: pastDate(400) }));
    await assertFails(aliceDb.doc("users/alice_uid").update({ createdAt: pastDate(90000), updatedAt: pastDate(400) }));
    await assertFails(aliceDb.doc("users/alice_uid").update({ deskRole: "SUPERUSER", updatedAt: pastDate(400) }));
  });

  it("allows owner bill create, list, update, delete and blocks invalid payloads or cross-user reads", async () => {
    const aliceDb = testEnv.authenticatedContext("alice_uid").firestore();
    const bobDb = testEnv.authenticatedContext("bob_uid").firestore();

    await assertSucceeds(
      aliceDb.doc("users/alice_uid/bills/bill_1").set(validBillPayload("alice_uid", 1))
    );

    // List query matching CloudSyncRepository.observeCloudBills()
    await assertSucceeds(
      aliceDb.collection("users/alice_uid/bills").orderBy("updatedAt", "desc").get()
    );

    // Exact Kotlin update payload
    await assertSucceeds(
      aliceDb.doc("users/alice_uid/bills/bill_1").update({
        billType: "DIET",
        financialYear: "2026-27",
        billMonth: "NOVEMBER",
        billYear: 2026,
        status: "VERIFIED",
        grossTotal: "167790",
        itTotal: "1822",
        netTotal: "165968",
        advanceTotal: "39620",
        pmuTotal: "184798.21",
        entryCount: 6,
        pmuItemCount: 45,
        verifiedBy: "Finance Officer (OFFICER)",
        updatedAt: pastDate(500),
      })
    );

    // Cross-user list and get denied
    await assertFails(bobDb.collection("users/alice_uid/bills").get());
    await assertFails(bobDb.doc("users/alice_uid/bills/bill_1").get());

    // Extra field / future timestamp / invalid status denied
    await assertFails(
      aliceDb.doc("users/alice_uid/bills/bill_2").set({
        ...validBillPayload("alice_uid", 2),
        injectedField: true,
      })
    );
    await assertFails(
      aliceDb.doc("users/alice_uid/bills/bill_3").set({
        ...validBillPayload("alice_uid", 3),
        createdAt: futureDate(),
      })
    );
    await assertFails(
      aliceDb.doc("users/alice_uid/bills/bill_4").set({
        ...validBillPayload("alice_uid", 4),
        status: "HACKED",
      })
    );

    await assertSucceeds(aliceDb.doc("users/alice_uid/bills/bill_1").delete());
  });

  it("allows owner vendor & cloud backup snapshot CRUD and enforces strict isolation", async () => {
    const aliceDb = testEnv.authenticatedContext("alice_uid").firestore();
    const bobDb = testEnv.authenticatedContext("bob_uid").firestore();

    await assertSucceeds(
      aliceDb.doc("users/alice_uid/vendors/vendor_1").set(validVendorPayload("alice_uid", 1))
    );
    await assertSucceeds(
      aliceDb.collection("users/alice_uid/vendors").orderBy("vendorName", "asc").get()
    );
    await assertSucceeds(
      aliceDb.doc("users/alice_uid/vendors/vendor_1").update({
        vendorName: "K.MANJULA (Veg)",
        accountNumber: "41641147632",
        ifscCode: "SBIN0020389",
        bankName: "STATE BANK OF INDIA",
        branchName: "BALKONDA",
        panNumber: "ABCDE1234F",
        defaultItPercent: "2",
        updatedAt: pastDate(500),
      })
    );
    await assertFails(bobDb.doc("users/alice_uid/vendors/vendor_1").get());
    await assertSucceeds(aliceDb.doc("users/alice_uid/vendors/vendor_1").delete());

    // Cloud Backup Snapshot create, list, delete
    await assertSucceeds(
      aliceDb.doc("users/alice_uid/backups/snap_1001").set(validBackupPayload("alice_uid"))
    );
    await assertSucceeds(
      aliceDb.collection("users/alice_uid/backups").orderBy("createdAt", "desc").get()
    );
    await assertFails(bobDb.doc("users/alice_uid/backups/snap_1001").get());
    await assertSucceeds(aliceDb.doc("users/alice_uid/backups/snap_1001").delete());
  });

  it("enforces append-only immutability on audit_logs", async () => {
    const aliceDb = testEnv.authenticatedContext("alice_uid").firestore();
    const bobDb = testEnv.authenticatedContext("bob_uid").firestore();

    await assertSucceeds(
      aliceDb.doc("users/alice_uid/audit_logs/log_1").set(validAuditPayload("alice_uid"))
    );
    await assertSucceeds(aliceDb.doc("users/alice_uid/audit_logs/log_1").get());
    await assertSucceeds(aliceDb.collection("users/alice_uid/audit_logs").get());

    // Updates and deletes are strictly forbidden even by the owner
    await assertFails(
      aliceDb.doc("users/alice_uid/audit_logs/log_1").update({ details: "Tampered" })
    );
    await assertFails(aliceDb.doc("users/alice_uid/audit_logs/log_1").delete());

    // Cross-user read denied
    await assertFails(bobDb.doc("users/alice_uid/audit_logs/log_1").get());
  });

  it("allows owner multi-school and desk_users CRUD, enforces username format/immutability and isolation", async () => {
    const aliceDb = testEnv.authenticatedContext("alice_uid").firestore();
    const bobDb = testEnv.authenticatedContext("bob_uid").firestore();

    const ts = pastDate();
    await assertSucceeds(
      aliceDb.doc("users/alice_uid/schools/school_2").set({
        userId: "alice_uid",
        localSchoolId: 2,
        name: "TGMRS & JC Girls-1, NIZAMABAD, NIZAMABAD District",
        shortName: "TGMRSJC NIZAMABAD GIRLS-1",
        district: "NIZAMABAD",
        category: "Residential School & Junior College",
        financialYear: "2026-27",
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertSucceeds(aliceDb.collection("users/alice_uid/schools").get());
    await assertFails(bobDb.doc("users/alice_uid/schools/school_2").get());

    await assertSucceeds(
      aliceDb.doc("users/alice_uid/desk_users/desk_user_4").set({
        userId: "alice_uid",
        localUserId: 4,
        username: "nzb_girls1_deo",
        fullName: "Ayesha Begum",
        role: "OPERATOR",
        assignedSchoolId: 2,
        assignedSchoolName: "TGMRSJC NIZAMABAD GIRLS-1",
        assignedDistrict: "NIZAMABAD",
        designation: "Data Entry Operator",
        phoneOrEmail: "9876543210",
        active: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );
    await assertSucceeds(aliceDb.collection("users/alice_uid/desk_users").get());

    // Valid update (reassignment / toggle active)
    await assertSucceeds(
      aliceDb.doc("users/alice_uid/desk_users/desk_user_4").update({
        fullName: "Ayesha Begum",
        role: "OFFICER",
        assignedSchoolId: 2,
        assignedSchoolName: "TGMRSJC NIZAMABAD GIRLS-1",
        assignedDistrict: "NIZAMABAD",
        designation: "Principal",
        phoneOrEmail: "9876543210",
        active: false,
        updatedAt: pastDate(500),
      })
    );

    // Immutable username mutation fails
    await assertFails(
      aliceDb.doc("users/alice_uid/desk_users/desk_user_4").update({
        username: "tampered_name",
        updatedAt: pastDate(400),
      })
    );
    // Invalid username characters fail on create
    await assertFails(
      aliceDb.doc("users/alice_uid/desk_users/desk_user_5").set({
        userId: "alice_uid",
        localUserId: 5,
        username: "BAD USER!",
        fullName: "Invalid User",
        role: "OPERATOR",
        assignedSchoolId: 2,
        assignedSchoolName: "TGMRSJC NIZAMABAD GIRLS-1",
        assignedDistrict: "NIZAMABAD",
        designation: "",
        phoneOrEmail: "",
        active: true,
        createdAt: ts,
        updatedAt: ts,
      })
    );
    // Cross-user isolation
    await assertFails(bobDb.collection("users/alice_uid/desk_users").get());
    await assertSucceeds(aliceDb.doc("users/alice_uid/desk_users/desk_user_4").delete());
    await assertSucceeds(aliceDb.doc("users/alice_uid/schools/school_2").delete());
  });
});
