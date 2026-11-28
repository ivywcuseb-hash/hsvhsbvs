const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const ADMIN_UID = "admin_uid_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, email = "alice@example.com", role = "user") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    email,
    displayName: "مستخدم سراج",
    assistantName: "المطور قصي كاظم منديل",
    preferredLanguage: "iq",
    role,
    status: "active",
    dailyLimit: 100,
    usageCountToday: 0,
    usageDayKey: "2026-11-28",
    totalRequests: 0,
    voiceAutoSpeak: false,
    notificationsEnabled: true,
    privacySaveCloud: true,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("appConfig").doc("limits").get());
  await assertFails(unauthDb.collection("systemLogs").get());
});

test("User self-create, safe self-update, and anti-escalation guards", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();

  // Normal user create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );

  // Normal self-update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      assistantName: "سراج الشخصي",
      usageCountToday: 5,
      totalRequests: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Escalating role, status, or dailyLimit fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyLimit: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Listing all users fails for non-admin
  await assertFails(aliceDb.collection("users").get());
});

test("Cross-user isolation protects user profiles, conversations, and messages", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "bob@example.com"));
    const convTime = new Date(Date.now() - 5000);
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("conv_1")
      .set({
        userId: BOB_UID,
        title: "محادثة سرية",
        lastMessagePreview: "مرحبا",
        messageCount: 1,
        modelMode: "SMART",
        persona: "GENERAL",
        webSearchEnabled: false,
        createdAt: convTime,
        updatedAt: convTime,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("conversations").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );
});

test("Owner conversation & message lifecycle succeeds with valid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_a")
      .set({
        userId: ALICE_UID,
        title: "مشروع كوتلن",
        lastMessagePreview: "كيف أبني واجهة Compose؟",
        messageCount: 1,
        modelMode: "CODING",
        persona: "CODER",
        webSearchEnabled: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_a")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        isUser: false,
        text: "إليك شرح Compose مع المصادر.",
        modelLabel: "برمجة • Gemini 3.8",
        sources: [{ title: "Android Developers", uri: "https://developer.android.com" }],
        hasAttachment: false,
        createdAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .orderBy("updatedAt", "desc")
      .get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_a")
      .update({
        title: "مشروع أندرويد حديث",
        updatedAt: new Date(Date.now() - 500),
      })
  );
});

test("Bootstrap verified admin can manage limits, users, and logs; unverified spoofed email fails", async () => {
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "ivywcuseb@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedDb.collection("users").get());
  await assertFails(
    spoofedDb.collection("appConfig").doc("limits").set({
      defaultDailyLimit: 200,
      maintenanceMode: false,
      webSearchAllowed: true,
      voiceConversationAllowed: true,
      announcement: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "ivywcuseb@gmail.com",
      email_verified: true,
    })
    .firestore();

  const ts = new Date(Date.now() - 1000);
  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "ivywcuseb@gmail.com",
      grantedBy: ADMIN_UID,
      createdAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("appConfig").doc("limits").set({
      defaultDailyLimit: 250,
      maintenanceMode: false,
      webSearchAllowed: true,
      voiceConversationAllowed: true,
      announcement: "المنصة تعمل بكامل طاقتها",
      updatedAt: ts,
    })
  );

  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("adminLogs").add({
      adminUid: ADMIN_UID,
      action: "تحديث الحدود اليومية",
      targetUid: ADMIN_UID,
      details: "تم ضبط الحد الافتراضي على 250",
      createdAt: ts,
    })
  );
});

test("System logs can be created by signed-in user but read/deleted only by admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "ivywcuseb@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    aliceDb.collection("systemLogs").doc("log_1").set({
      userId: ALICE_UID,
      category: "ai_error",
      message: "انتهت مهلة الاتصال بالنموذج",
      screen: "chat",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(aliceDb.collection("systemLogs").get());
  await assertFails(aliceDb.collection("systemLogs").doc("log_1").delete());

  await assertSucceeds(adminDb.collection("systemLogs").get());
  await assertSucceeds(adminDb.collection("systemLogs").doc("log_1").delete());
});
