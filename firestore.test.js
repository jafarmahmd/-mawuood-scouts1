const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_supervisor";
const ADMIN_EMAIL = "jafarmahmd1998@gmail.com";
const CAT_UID = "cat_leader_1";
const LEADER_G1_UID = "leader_g1";
const ADMIN_G1_UID = "admin_g1";
const LEADER_G2_UID = "leader_g2";
const PENDING_UID = "pending_new_user";

const G1 = "liwa_al_hamd";
const G2 = "imam_ali";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = () => new Date(Date.now() - 5000);
const futureDate = () => new Date(Date.now() + 60000);

async function seedUsersAndGroups() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate();
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "المشرف العام",
      role: "GENERAL_SUPERVISOR",
      status: "approved",
      groupId: "",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(CAT_UID).set({
      uid: CAT_UID,
      email: "cat@example.com",
      displayName: "قائد الفئة",
      role: "CATEGORY_LEADER",
      status: "approved",
      groupId: "",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(LEADER_G1_UID).set({
      uid: LEADER_G1_UID,
      email: "lg1@example.com",
      displayName: "قائد لواء الحمد",
      role: "GROUP_LEADER",
      status: "approved",
      groupId: G1,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(ADMIN_G1_UID).set({
      uid: ADMIN_G1_UID,
      email: "ag1@example.com",
      displayName: "إداري لواء الحمد",
      role: "GROUP_ADMIN",
      status: "approved",
      groupId: G1,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(LEADER_G2_UID).set({
      uid: LEADER_G2_UID,
      email: "lg2@example.com",
      displayName: "قائد الإمام علي",
      role: "GROUP_LEADER",
      status: "approved",
      groupId: G2,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(PENDING_UID).set({
      uid: PENDING_UID,
      email: "new@example.com",
      displayName: "مستخدم جديد",
      role: "UNASSIGNED",
      status: "pending",
      groupId: "",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("groups").doc(G1).set({
      groupId: G1,
      name: "فرقة لواء الحمد (المقر)",
      shortName: "لواء الحمد",
      headquarters: true,
      orderIndex: 1,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("groups").doc(G2).set({
      groupId: G2,
      name: "فرقة الإمام علي ابن أبي طالب",
      shortName: "الإمام علي",
      headquarters: false,
      orderIndex: 2,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

function scoutPayload(groupId, groupName, createdBy) {
  const ts = pastDate();
  return {
    scoutCode: "MW-1001",
    fullName: "علي حسين محمد",
    birthDate: "2012-05-14",
    phone: "07701234567",
    guardianName: "حسين محمد",
    guardianPhone: "07709998877",
    joinDate: "2024-01-10",
    groupId,
    groupName,
    scoutLevel: "SCOUT",
    specialty: "الإسعافات الأولية",
    notes: "ملاحظة اختبار",
    status: "active",
    previousGroups: [],
    previousLevels: [],
    transferDates: [],
    createdBy,
    createdByName: "قائد الفرقة",
    version: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
    await seedUsersAndGroups();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("groups").get());
  await assertFails(unauth.collection("scouts").get());
  await assertFails(unauth.collection("fundPayments").get());
  await assertFails(unauth.collection("auditLogs").get());
});

test("New user must start pending/UNASSIGNED and cannot self-approve or spoof admin email", async () => {
  const newDb = testEnv.authenticatedContext("fresh_uid", { email: "fresh@example.com", email_verified: true }).firestore();
  const ts = pastDate();

  // Valid pending registration
  await assertSucceeds(newDb.collection("users").doc("fresh_uid").set({
    uid: "fresh_uid",
    email: "fresh@example.com",
    displayName: "كشاف جديد",
    role: "UNASSIGNED",
    status: "pending",
    groupId: "",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Self-escalation blocked
  await assertFails(newDb.collection("users").doc("fresh_uid").update({
    status: "approved",
    role: "GENERAL_SUPERVISOR",
    updatedAt: ts,
  }));

  // Unverified spoof of admin email blocked
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").doc("spoof_uid").set({
    uid: "spoof_uid",
    email: ADMIN_EMAIL,
    displayName: "محتال",
    role: "GENERAL_SUPERVISOR",
    status: "approved",
    groupId: "",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Pending user cannot read scouts, groups, or funds
  const pendingDb = testEnv.authenticatedContext(PENDING_UID).firestore();
  await assertFails(pendingDb.collection("scouts").where("groupId", "==", G1).get());
  await assertFails(pendingDb.collection("groups").doc(G1).get());
});

test("Bootstrapped verified General Supervisor approves users and sees all groups", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate();

  await assertSucceeds(adminDb.collection("users").doc(PENDING_UID).update({
    status: "approved",
    role: "GROUP_ADMIN",
    groupId: G2,
    approvedBy: ADMIN_UID,
    updatedAt: ts,
  }));
  await assertSucceeds(adminDb.collection("groups").get());
  await assertSucceeds(adminDb.collection("scouts").get());

  // Simulate pre-existing pending doc for jafarmahmd2022@gmail.com from before rule update
  const secondAdminUid = "second_admin_2022";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(secondAdminUid).set({
      uid: secondAdminUid,
      email: "jafarmahmd2022@gmail.com",
      displayName: "المشرف العام",
      role: "UNASSIGNED",
      status: "pending",
      groupId: "",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const secondAdminDb = testEnv.authenticatedContext(secondAdminUid, {
    email: "jafarmahmd2022@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(secondAdminDb.collection("users").doc(secondAdminUid).update({
    status: "approved",
    role: "GENERAL_SUPERVISOR",
    groupId: "",
    updatedAt: ts,
  }));
  await assertSucceeds(secondAdminDb.collection("groups").get());
});

test("Strict group isolation across G1 and G2 for Group Leader and Group Admin", async () => {
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const lg2 = testEnv.authenticatedContext(LEADER_G2_UID).firestore();
  const cat = testEnv.authenticatedContext(CAT_UID).firestore();

  // G1 leader adds scout in G1 -> succeeds
  await assertSucceeds(lg1.collection("scouts").doc("s1").set(scoutPayload(G1, "فرقة لواء الحمد (المقر)", LEADER_G1_UID)));
  // G1 leader tries to add scout in G2 -> fails
  await assertFails(lg1.collection("scouts").doc("s2").set(scoutPayload(G2, "فرقة الإمام علي ابن أبي طالب", LEADER_G1_UID)));
  // G1 admin cannot create scout -> fails
  await assertFails(ag1.collection("scouts").doc("s3").set(scoutPayload(G1, "فرقة لواء الحمد (المقر)", ADMIN_G1_UID)));

  // G1 admin & Category Leader can read G1 scout; G2 leader CANNOT read G1 scout
  await assertSucceeds(ag1.collection("scouts").where("groupId", "==", G1).get());
  await assertSucceeds(cat.collection("scouts").get());
  await assertFails(lg2.collection("scouts").doc("s1").get());
  await assertFails(lg2.collection("scouts").where("groupId", "==", G1).get());
  // Unfiltered query by group leader must fail
  await assertFails(lg1.collection("scouts").get());
});

test("Attendance recording works for Group Admin & Leader; isolated across groups", async () => {
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const lg2 = testEnv.authenticatedContext(LEADER_G2_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(ag1.collection("attendanceSessions").doc("sess1").set({
    groupId: G1,
    title: "الاجتماع الأسبوعي",
    sessionDate: "2026-12-21",
    sessionTime: "16:00",
    location: "المقر",
    notes: "",
    presentCount: 1,
    absentCount: 0,
    excusedCount: 0,
    recordedBy: ADMIN_G1_UID,
    recordedByName: "إداري لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(ag1.collection("attendanceRecords").doc("sess1_s1").set({
    sessionId: "sess1",
    groupId: G1,
    scoutId: "s1",
    scoutName: "علي حسين",
    sessionDate: "2026-12-21",
    status: "present",
    notes: "",
    recordedBy: ADMIN_G1_UID,
    recordedByName: "إداري لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertFails(lg2.collection("attendanceRecords").doc("sess1_s1").get());
});

test("Financial integrity: IQD bounds enforced, non-deletable, Group Admin blocked", async () => {
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate();

  const validPayment = {
    groupId: G1,
    scoutId: "s1",
    scoutName: "علي حسين",
    year: 2026,
    month: 12,
    week: 1,
    amountIqd: 5000,
    status: "paid",
    paymentDate: "2026-12-21",
    periodKey: `${G1}_s1_2026_12_1`,
    notes: "دفعة الأسبوع الأول",
    recordedBy: LEADER_G1_UID,
    recordedByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  };

  await assertSucceeds(lg1.collection("fundPayments").doc("pay1").set(validPayment));
  // Amount below 1000 or above 30000 for paid -> fails
  await assertFails(lg1.collection("fundPayments").doc("pay_low").set({ ...validPayment, amountIqd: 500 }));
  await assertFails(lg1.collection("fundPayments").doc("pay_high").set({ ...validPayment, amountIqd: 50000 }));
  // Group Admin blocked from fund read/write
  await assertFails(ag1.collection("fundPayments").where("groupId", "==", G1).get());
  await assertFails(ag1.collection("fundPayments").doc("pay2").set({ ...validPayment, recordedBy: ADMIN_G1_UID }));
  // Group Admin and cross-group leader CANNOT delete financial records
  const lg2 = testEnv.authenticatedContext(LEADER_G2_UID).firestore();
  const catDb = testEnv.authenticatedContext(CAT_UID).firestore();
  await assertFails(ag1.collection("fundPayments").doc("pay1").delete());
  await assertFails(lg2.collection("fundPayments").doc("pay1").delete());
  // Group leader can void a payment with a reason
  await assertSucceeds(lg1.collection("fundPayments").doc("pay1").update({
    voided: true,
    voidReason: "خطأ في الإدخال",
    updatedAt: ts,
  }));
  // Own-group leader, category leader, and general supervisor CAN delete group fund records (group fund reset)
  await assertSucceeds(lg1.collection("fundPayments").doc("pay1").delete());
  await assertSucceeds(catDb.collection("fundPayments").doc("pay_cat").set({ ...validPayment, recordedBy: CAT_UID }));
  await assertSucceeds(catDb.collection("fundPayments").doc("pay_cat").delete());
  await assertSucceeds(adminDb.collection("fundPayments").doc("pay_sup").set({ ...validPayment, recordedBy: ADMIN_UID }));
  await assertSucceeds(adminDb.collection("fundPayments").doc("pay_sup").delete());

  // Audit logs immutable
  await assertSucceeds(lg1.collection("auditLogs").doc("log1").set({
    groupId: G1,
    groupName: "فرقة لواء الحمد (المقر)",
    entityType: "fundPayment",
    entityId: "pay1",
    action: "CREATE",
    actorId: LEADER_G1_UID,
    actorName: "قائد لواء الحمد",
    actorRole: "GROUP_LEADER",
    beforeSummary: "",
    afterSummary: "تسديد 5000 د.ع",
    createdAt: ts,
  }));
  await assertFails(lg1.collection("auditLogs").doc("log1").update({ action: "TAMPER" }));
  await assertFails(adminDb.collection("auditLogs").doc("log1").delete());
  await assertFails(ag1.collection("auditLogs").where("groupId", "==", G1).get());
});

test("Rejects future timestamps and @DocumentId 'id' field poisoning", async () => {
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const badTs = scoutPayload(G1, "فرقة لواء الحمد (المقر)", LEADER_G1_UID);
  badTs.createdAt = futureDate();
  badTs.updatedAt = futureDate();
  await assertFails(lg1.collection("scouts").doc("bad_ts").set(badTs));

  const badId = { ...scoutPayload(G1, "فرقة لواء الحمد (المقر)", LEADER_G1_UID), id: "bad_id" };
  await assertFails(lg1.collection("scouts").doc("bad_id").set(badId));
});

test("Pre-authorized emails: supervisor CRUD, verified auto-approval, anti-spoofing, and suspension safety", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const ts = pastDate();

  const authEmail = "authorized.leader@example.com";
  const authDoc = {
    email: authEmail,
    displayName: "قائد مرخّص",
    role: "GROUP_LEADER",
    groupId: G2,
    notes: "تمت إضافته مسبقاً",
    addedBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  };

  // Non-supervisor cannot write or list authorizedEmails
  await assertFails(lg1.collection("authorizedEmails").doc(authEmail).set(authDoc));
  await assertFails(lg1.collection("authorizedEmails").get());

  // Supervisor cannot create GROUP_LEADER without groupId or invalid email
  await assertFails(adminDb.collection("authorizedEmails").doc(authEmail).set({ ...authDoc, groupId: "" }));
  await assertFails(adminDb.collection("authorizedEmails").doc("bad-email").set({ ...authDoc, email: "bad-email" }));

  // Supervisor creates valid pre-authorized email
  await assertSucceeds(adminDb.collection("authorizedEmails").doc(authEmail).set(authDoc));
  await assertSucceeds(adminDb.collection("authorizedEmails").get());

  // Pre-authorized user with verified email can read ONLY their own entry
  const newUid = "preauth_new_uid";
  const newDb = testEnv.authenticatedContext(newUid, {
    email: "Authorized.Leader@Example.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(newDb.collection("authorizedEmails").doc(authEmail).get());
  await assertFails(newDb.collection("authorizedEmails").doc("other@example.com").get());
  await assertFails(newDb.collection("authorizedEmails").get());

  // Cannot spoof higher role or wrong groupId
  await assertFails(newDb.collection("users").doc(newUid).set({
    uid: newUid,
    email: "Authorized.Leader@Example.com",
    displayName: "قائد مرخّص",
    role: "GENERAL_SUPERVISOR",
    status: "approved",
    groupId: "",
    approvedBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertFails(newDb.collection("users").doc(newUid).set({
    uid: newUid,
    email: "Authorized.Leader@Example.com",
    displayName: "قائد مرخّص",
    role: "GROUP_LEADER",
    status: "approved",
    groupId: G1,
    approvedBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Unverified email cannot use pre-authorized allowlist
  const unverifiedUid = "preauth_unverified_uid";
  const unverifiedDb = testEnv.authenticatedContext(unverifiedUid, {
    email: authEmail,
    email_verified: false,
  }).firestore();
  await assertFails(unverifiedDb.collection("users").doc(unverifiedUid).set({
    uid: unverifiedUid,
    email: authEmail,
    displayName: "غير موثق",
    role: "GROUP_LEADER",
    status: "approved",
    groupId: G2,
    approvedBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Valid verified pre-authorized user creates approved profile directly & reads G2
  await assertSucceeds(newDb.collection("users").doc(newUid).set({
    uid: newUid,
    email: "Authorized.Leader@Example.com",
    displayName: "قائد مرخّص",
    role: "GROUP_LEADER",
    status: "approved",
    groupId: G2,
    approvedBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(newDb.collection("groups").doc(G2).get());
  await assertFails(newDb.collection("groups").doc(G1).get());

  // Existing pending user upgrades automatically; suspended user stays blocked
  const pendingPreauthEmail = "pending.upgraded@example.com";
  await assertSucceeds(adminDb.collection("authorizedEmails").doc(pendingPreauthEmail).set({
    ...authDoc,
    email: pendingPreauthEmail,
    role: "GROUP_ADMIN",
    groupId: G1,
  }));
  const pendingUpgradeUid = "pending_upgrade_uid";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(pendingUpgradeUid).set({
      uid: pendingUpgradeUid,
      email: pendingPreauthEmail,
      displayName: "مستخدم منتظر",
      role: "UNASSIGNED",
      status: "pending",
      groupId: "",
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const pendingUpgradeDb = testEnv.authenticatedContext(pendingUpgradeUid, {
    email: pendingPreauthEmail,
    email_verified: true,
  }).firestore();
  await assertSucceeds(pendingUpgradeDb.collection("users").doc(pendingUpgradeUid).update({
    role: "GROUP_ADMIN",
    status: "approved",
    groupId: G1,
    approvedBy: ADMIN_UID,
    updatedAt: ts,
  }));

  // Suspended user CANNOT bypass ban even if email is still in authorizedEmails
  const suspendedEmail = "suspended.user@example.com";
  await assertSucceeds(adminDb.collection("authorizedEmails").doc(suspendedEmail).set({
    ...authDoc,
    email: suspendedEmail,
    role: "GROUP_ADMIN",
    groupId: G1,
  }));
  const suspendedUid = "suspended_preauth_uid";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(suspendedUid).set({
      uid: suspendedUid,
      email: suspendedEmail,
      displayName: "معلق",
      role: "GROUP_ADMIN",
      status: "suspended",
      groupId: G1,
      createdAt: ts,
      updatedAt: ts,
    });
  });
  const suspendedDb = testEnv.authenticatedContext(suspendedUid, {
    email: suspendedEmail,
    email_verified: true,
  }).firestore();
  await assertFails(suspendedDb.collection("users").doc(suspendedUid).update({
    role: "GROUP_ADMIN",
    status: "approved",
    groupId: G1,
    approvedBy: ADMIN_UID,
    updatedAt: ts,
  }));

  // Supervisor can delete authorized email; non-supervisor cannot
  await assertFails(lg1.collection("authorizedEmails").doc(authEmail).delete());
  await assertSucceeds(adminDb.collection("authorizedEmails").doc(authEmail).delete());
});

test("Activity attendance link, excuseReason, ratings, phase, and HTTPS PDF URL validation", async () => {
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const lg2 = testEnv.authenticatedContext(LEADER_G2_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(lg1.collection("activities").doc("act1").set({
    groupId: G1,
    activityType: "مخيم كشفي",
    title: "مخيم الربيع",
    location: "الحديقة الكشفية",
    activityDate: "2026-12-20",
    startTime: "08:00",
    endTime: "16:00",
    status: "active",
    phase: "completed",
    categoryId: "SCOUT",
    linkedSessionId: "sess_act1",
    presentCount: 2,
    absentCount: 0,
    excusedCount: 1,
    pdfReportUrl: "https://drive.google.com/file/d/example",
    pdfReportTitle: "تقرير مخيم الربيع",
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    version: 1,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Non-HTTPS PDF URL rejected
  await assertFails(lg1.collection("activities").doc("act_bad_url").set({
    groupId: G1,
    activityType: "مخيم كشفي",
    title: "رابط غير آمن",
    location: "المقر",
    activityDate: "2026-12-20",
    startTime: "08:00",
    endTime: "12:00",
    status: "active",
    pdfReportUrl: "http://insecure.example.com/file.pdf",
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    version: 1,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Attendance record with excuseReason & 3-option rating
  await assertSucceeds(lg1.collection("attendanceRecords").doc("sess_act1_s1").set({
    sessionId: "sess_act1",
    groupId: G1,
    scoutId: "s1",
    scoutName: "علي حسين",
    sessionDate: "2026-12-20",
    status: "excused",
    excuseReason: "ظرف عائلي",
    rating: "good",
    activityId: "act1",
    categoryId: "SCOUT",
    recordedBy: LEADER_G1_UID,
    recordedByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Invalid rating rejected
  await assertFails(lg1.collection("attendanceRecords").doc("sess_act1_s2").set({
    sessionId: "sess_act1",
    groupId: G1,
    scoutId: "s2",
    scoutName: "حسن علي",
    sessionDate: "2026-12-20",
    status: "present",
    rating: "excellent",
    recordedBy: LEADER_G1_UID,
    recordedByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Group 2 cannot delete or read Group 1 activity
  await assertFails(lg2.collection("activities").doc("act1").get());
  await assertFails(lg2.collection("activities").doc("act1").delete());
  // Group 1 leader can delete their own group's activity
  await assertSucceeds(lg1.collection("activities").doc("act1").delete());
});

test("Strict notification admin_only & auditLogs 'all' isolation", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const ts = pastDate();

  // Supervisor writes admin_only notification
  await assertSucceeds(adminDb.collection("notifications").doc("n_admin").set({
    groupId: "admin_only",
    title: "طلب تسجيل جديد",
    body: "بانتظار موافقة المشرف العام",
    type: "auth",
    createdBy: ADMIN_UID,
    createdAt: ts,
  }));
  await assertSucceeds(adminDb.collection("notifications").doc("n_admin").get());
  // Group leader cannot read admin_only notification or create 'all' notification
  await assertFails(lg1.collection("notifications").doc("n_admin").get());
  await assertFails(lg1.collection("notifications").doc("n_spoof").set({
    groupId: "all",
    title: "تعميم غير مصرح",
    body: "محاولة تعميم",
    type: "general",
    createdBy: LEADER_G1_UID,
    createdAt: ts,
  }));

  // Group leader cannot create audit log with groupId == 'all'
  await assertFails(lg1.collection("auditLogs").doc("log_all").set({
    groupId: "all",
    groupName: "الكل",
    entityType: "system",
    entityId: "sys1",
    action: "SPOOF",
    actorId: LEADER_G1_UID,
    actorName: "قائد لواء الحمد",
    actorRole: "GROUP_LEADER",
    beforeSummary: "",
    afterSummary: "bad",
    createdAt: ts,
  }));
});

test("Growth collections (badges, evaluations, careerEvents, challenges, tasks) CRUD & strict group isolation", async () => {
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const lg2 = testEnv.authenticatedContext(LEADER_G2_UID).firestore();
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const ts = pastDate();

  // 1. scoutBadges
  await assertSucceeds(lg1.collection("scoutBadges").doc("b1").set({
    groupId: G1,
    scoutId: "s1",
    scoutName: "علي حسين",
    badgeTitle: "شارة الإسعافات الأولية",
    category: "مهارة",
    earnedDate: "2026-12-15",
    categoryId: "SCOUT",
    awardedBy: LEADER_G1_UID,
    awardedByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(ag1.collection("scoutBadges").doc("b1").get());
  await assertFails(lg2.collection("scoutBadges").doc("b1").get());
  await assertFails(lg2.collection("scoutBadges").doc("b1").delete());

  // 2. scoutEvaluations
  await assertSucceeds(lg1.collection("scoutEvaluations").doc("e1").set({
    groupId: G1,
    scoutId: "s1",
    scoutName: "علي حسين",
    year: 2026,
    month: 12,
    commitmentScore: 3,
    disciplineScore: 3,
    participationScore: 2,
    overallRating: "good",
    categoryId: "SCOUT",
    evaluatedBy: LEADER_G1_UID,
    evaluatedByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertFails(lg2.collection("scoutEvaluations").doc("e1").get());

  // 3. careerEvents (immutable)
  await assertSucceeds(lg1.collection("careerEvents").doc("c1").set({
    groupId: G1,
    scoutId: "s1",
    scoutName: "علي حسين",
    eventType: "badge",
    title: "حصل على شارة الإسعافات",
    eventDate: "2026-12-15",
    categoryId: "SCOUT",
    recordedBy: LEADER_G1_UID,
    recordedByName: "قائد لواء الحمد",
    createdAt: ts,
  }));
  await assertFails(lg1.collection("careerEvents").doc("c1").update({ title: "تعديل" }));
  await assertFails(lg2.collection("careerEvents").doc("c1").get());

  // 4. scoutChallenges
  await assertSucceeds(lg1.collection("scoutChallenges").doc("ch1").set({
    groupId: G1,
    title: "تحدي القراءة الأسبوعي",
    points: 20,
    completedScoutIds: ["s1"],
    status: "active",
    categoryId: "SCOUT",
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertFails(lg2.collection("scoutChallenges").doc("ch1").get());

  // 5. scoutTasks
  await assertSucceeds(lg1.collection("scoutTasks").doc("t1").set({
    groupId: G1,
    title: "تجهيز مستلزمات المخيم",
    priority: "high",
    phase: "planning",
    categoryId: "SCOUT",
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertFails(lg2.collection("scoutTasks").doc("t1").get());
  await assertSucceeds(lg1.collection("scoutTasks").doc("t1").delete());
});

test("Supervisor can delete other user accounts but not self", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  await assertFails(adminDb.collection("users").doc(ADMIN_UID).delete());
  await assertFails(lg1.collection("users").doc(PENDING_UID).delete());
  await assertSucceeds(adminDb.collection("users").doc(PENDING_UID).delete());
});

test("Scout responsibility, experienceLevel, activity plannedMonth, and group reset expense isolation", async () => {
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const lg2 = testEnv.authenticatedContext(LEADER_G2_UID).firestore();
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const catDb = testEnv.authenticatedContext(CAT_UID).firestore();
  const ts = pastDate();

  // Valid responsibility & experienceLevel
  await assertSucceeds(lg1.collection("scouts").doc("s_roles").set({
    ...scoutPayload(G1, "فرقة لواء الحمد (المقر)", LEADER_G1_UID),
    responsibility: "first_corporal",
    experienceLevel: "experienced",
  }));
  await assertSucceeds(lg1.collection("scouts").doc("s_roles").update({
    responsibility: "media_officer",
    experienceLevel: "new",
    updatedAt: ts,
  }));
  // Invalid responsibility / experienceLevel rejected
  await assertFails(lg1.collection("scouts").doc("s_bad_role").set({
    ...scoutPayload(G1, "فرقة لواء الحمد (المقر)", LEADER_G1_UID),
    responsibility: "commander_invalid",
  }));
  await assertFails(lg1.collection("scouts").doc("s_bad_exp").set({
    ...scoutPayload(G1, "فرقة لواء الحمد (المقر)", LEADER_G1_UID),
    experienceLevel: "master",
  }));

  // Valid plannedMonth (1..12) vs out-of-range (13)
  await assertSucceeds(lg1.collection("activities").doc("act_plan_5").set({
    groupId: G1,
    activityType: "ورشة تدريبية",
    title: "نشاط مخطط لشهر أيار",
    location: "المقر",
    activityDate: "2026-05-10",
    startTime: "15:00",
    endTime: "18:00",
    status: "active",
    phase: "planning",
    plannedMonth: 5,
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    version: 1,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertFails(lg1.collection("activities").doc("act_plan_13").set({
    groupId: G1,
    activityType: "ورشة تدريبية",
    title: "شهر غير صحيح",
    location: "المقر",
    activityDate: "2026-05-10",
    startTime: "15:00",
    endTime: "18:00",
    status: "active",
    phase: "planning",
    plannedMonth: 13,
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    version: 1,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Fund expense reset isolation: G1 leader deletes G1 expense only, G2 leader & GROUP_ADMIN denied
  await assertSucceeds(lg1.collection("fundExpenses").doc("exp_g1").set({
    groupId: G1,
    reason: "تجهيز قرطاسية",
    amountIqd: 10000,
    expenseDate: "2026-12-20",
    responsibleName: "قائد لواء الحمد",
    recordedBy: LEADER_G1_UID,
    recordedByName: "قائد لواء الحمد",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertFails(lg2.collection("fundExpenses").doc("exp_g1").delete());
  await assertFails(ag1.collection("fundExpenses").doc("exp_g1").delete());
  await assertSucceeds(lg1.collection("fundExpenses").doc("exp_g1").delete());
  await assertSucceeds(catDb.collection("fundExpenses").doc("exp_cat").set({
    groupId: G2,
    reason: "مصروف فرقة أخرى",
    amountIqd: 5000,
    expenseDate: "2026-12-20",
    responsibleName: "قائد الفئة",
    recordedBy: CAT_UID,
    recordedByName: "قائد الفئة",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(catDb.collection("fundExpenses").doc("exp_cat").delete());
});

test("Google Drive folder metadata allowed on groups/settings with strict RBAC", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const catDb = testEnv.authenticatedContext(CAT_UID).firestore();
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const ts = pastDate();

  // Supervisor sets Drive config in settings/app_config
  await assertSucceeds(adminDb.collection("settings").doc("app_config").set({
    orgName: "جمعية كشافة الموعود الإسلامية",
    motto: "كن دائماً مستعداً",
    defaultMonthlyFeeIqd: 5000,
    minFeeIqd: 1000,
    maxFeeIqd: 30000,
    activeYear: 2026,
    githubRepo: "",
    driveEnabled: true,
    driveRootFolderId: "rootFolder123",
    driveBackupFolderId: "backupFolder456",
    driveOwnerEmail: ADMIN_EMAIL,
    updatedBy: ADMIN_UID,
    updatedAt: ts,
  }));

  // GROUP_ADMIN and GROUP_LEADER blocked from writing settings Drive config
  await assertFails(ag1.collection("settings").doc("app_config").update({
    driveEnabled: false,
    updatedAt: ts,
  }));
  await assertFails(lg1.collection("settings").doc("app_config").update({
    driveRootFolderId: "spoofed",
    updatedAt: ts,
  }));

  // Supervisor and Category Leader can update group Drive folder IDs
  await assertSucceeds(adminDb.collection("groups").doc(G1).update({
    driveFolderId: "grp1Folder",
    driveMediaFolderId: "grp1MediaFolder",
    driveFundFolderId: "grp1FundFolder",
    updatedAt: ts,
  }));
  await assertSucceeds(catDb.collection("groups").doc(G2).update({
    driveFolderId: "grp2Folder",
    driveMediaFolderId: "grp2MediaFolder",
    driveFundFolderId: "grp2FundFolder",
    updatedAt: ts,
  }));

  // GROUP_ADMIN and GROUP_LEADER blocked from changing group Drive folder IDs
  await assertFails(ag1.collection("groups").doc(G1).update({
    driveFundFolderId: "hijacked",
    updatedAt: ts,
  }));
  await assertFails(lg1.collection("groups").doc(G1).update({
    driveMediaFolderId: "hijacked",
    updatedAt: ts,
  }));

  // Arbitrary unknown fields on settings rejected
  await assertFails(adminDb.collection("settings").doc("app_config").update({
    unexpectedField: "bad",
    updatedAt: ts,
  }));
});

test("Scout optional school and location fields obey validation and group RBAC", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const lg2 = testEnv.authenticatedContext(LEADER_G2_UID).firestore();
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const ts = pastDate();

  // Existing scout without any school/location fields still succeeds
  await assertSucceeds(lg1.collection("scouts").doc("sc_legacy").set({
    scoutCode: "MW-2001",
    fullName: "علي حسن محمد",
    birthDate: "2012-03-10",
    joinDate: "2026-01-15",
    groupId: G1,
    groupName: "فرقة لواء الحمد (المقر)",
    scoutLevel: "SCOUT",
    status: "active",
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    version: 1,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Creating scout with all 5 optional school & location fields succeeds for own group leader
  await assertSucceeds(lg1.collection("scouts").doc("sc_with_school").set({
    scoutCode: "MW-2002",
    fullName: "حسين كريم جاسم",
    birthDate: "2011-08-22",
    joinDate: "2026-02-01",
    groupId: G1,
    groupName: "فرقة لواء الحمد (المقر)",
    scoutLevel: "SCOUT",
    status: "active",
    schoolName: "متوسطة النور للبنين",
    schoolGrade: "الثالث المتوسط",
    schoolSection: "أ",
    schoolLocation: "https://maps.google.com/?q=33.3152,44.3661",
    homeLocation: "بغداد - الكرادة الشرقية قرب ساحة كهرمانة",
    createdBy: LEADER_G1_UID,
    createdByName: "قائد لواء الحمد",
    version: 1,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Updating school & location fields succeeds for own group leader
  await assertSucceeds(lg1.collection("scouts").doc("sc_legacy").update({
    schoolName: "ثانوية الموعود",
    schoolGrade: "الأول الثانوي",
    schoolSection: "ب",
    schoolLocation: "geo:33.3152,44.3661?q=school",
    homeLocation: "https://maps.app.goo.gl/example123",
    version: 2,
    updatedAt: ts,
  }));

  // Over-length field values rejected
  await assertFails(lg1.collection("scouts").doc("sc_legacy").update({
    schoolName: "س".repeat(161),
    version: 3,
    updatedAt: ts,
  }));
  await assertFails(lg1.collection("scouts").doc("sc_legacy").update({
    schoolLocation: "x".repeat(501),
    version: 3,
    updatedAt: ts,
  }));

  // Own-group GROUP_ADMIN can read but cannot edit school/location fields
  await assertSucceeds(ag1.collection("scouts").doc("sc_with_school").get());
  await assertFails(ag1.collection("scouts").doc("sc_with_school").update({
    schoolName: "تعديل غير مصرح",
    version: 2,
    updatedAt: ts,
  }));

  // Cross-group leader (G2) cannot read or edit G1 scout school/location fields
  await assertFails(lg2.collection("scouts").doc("sc_with_school").get());
  await assertFails(lg2.collection("scouts").doc("sc_with_school").update({
    homeLocation: "تعديل من فرقة أخرى",
    version: 2,
    updatedAt: ts,
  }));

  // General supervisor can read & update
  await assertSucceeds(adminDb.collection("scouts").doc("sc_with_school").get());
  await assertSucceeds(adminDb.collection("scouts").doc("sc_with_school").update({
    schoolSection: "ج",
    version: 2,
    updatedAt: ts,
  }));
});

test("Users can update only their own official displayName without altering role, status, or groupId", async () => {
  const ag1 = testEnv.authenticatedContext(ADMIN_G1_UID).firestore();
  const lg1 = testEnv.authenticatedContext(LEADER_G1_UID).firestore();
  const ts = pastDate();

  // Valid self displayName updates succeed for GROUP_ADMIN and GROUP_LEADER
  await assertSucceeds(ag1.collection("users").doc(ADMIN_G1_UID).update({
    displayName: "أ. حسن كريم — إداري فرقة لواء الحمد",
    updatedAt: ts,
  }));
  await assertSucceeds(lg1.collection("users").doc(LEADER_G1_UID).update({
    displayName: "القائد علي محمد — قائد لواء الحمد",
    updatedAt: ts,
  }));

  // Cannot escalate role, status, or groupId alongside displayName
  await assertFails(ag1.collection("users").doc(ADMIN_G1_UID).update({
    displayName: "اسم رسمي",
    role: "GENERAL_SUPERVISOR",
    updatedAt: ts,
  }));
  await assertFails(lg1.collection("users").doc(LEADER_G1_UID).update({
    displayName: "اسم رسمي",
    status: "pending",
    updatedAt: ts,
  }));
  await assertFails(lg1.collection("users").doc(LEADER_G1_UID).update({
    displayName: "اسم رسمي",
    groupId: G2,
    updatedAt: ts,
  }));

  // Cannot edit another user's displayName
  await assertFails(lg1.collection("users").doc(ADMIN_G1_UID).update({
    displayName: "تعديل غير مصرح",
    updatedAt: ts,
  }));

  // Empty or >120 char displayName rejected
  await assertFails(lg1.collection("users").doc(LEADER_G1_UID).update({
    displayName: "",
    updatedAt: ts,
  }));
  await assertFails(lg1.collection("users").doc(LEADER_G1_UID).update({
    displayName: "ق".repeat(121),
    updatedAt: ts,
  }));
});

