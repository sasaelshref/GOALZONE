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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "elshrefm545@gmail.com";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function buildValidUserProfile(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Mohamed Fan",
    favoriteLeagueIds: ["eng.1"],
    favoritePlayerIds: ["player_11"],
    savedMatchIds: ["match_101"],
    preferredLanguage: "ar",
    darkMode: true,
    goalAlerts: true,
    kickoffAlerts: true,
    redCardAlerts: true,
    breakingNewsAlerts: true,
    transferAlerts: true,
    proPlan: "FREE",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("news_articles").where("published", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(buildValidUserProfile(ALICE_UID)));
});

test("User profile creation, update, isolation, and anti-privilege escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(buildValidUserProfile(ALICE_UID))
  );

  // Reject self-assigned PRO on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(buildValidUserProfile(BOB_UID, { proPlan: "PRO" }))
  );

  // Reject ghost field on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(buildValidUserProfile(BOB_UID, { id: BOB_UID }))
  );

  // Reject cross-user read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceDb.collection("users").get());

  // Valid partial update on own preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      favoriteTeamId: "364",
      favoriteTeamName: "Liverpool",
      favoriteTeamLeague: "eng.1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject user upgrading own proPlan
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      proPlan: "PRO",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Notifications subcollection scoped strictly to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      title: "Goal!",
      body: "Salah scores in the 67th minute",
      category: "GOAL",
      matchId: "70421",
      read: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({
      read: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Admin bootstrap, email spoofing guard, and editorial news/transfers/ads rules", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  // Email spoofing without verified email must fail
  await assertFails(
    spoofedAdminDb.collection("news_articles").doc("art_1").set({
      title: "Fake Breaking News",
      summary: "Attempted spoof",
      category: "BREAKING",
      leagueTag: "eng.1",
      sourceName: "GOALZONE",
      breakingNews: true,
      published: true,
      authorId: "spoof_1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified bootstrap admin can publish news, transfers, ads, and manage users
  await assertSucceeds(
    realAdminDb.collection("news_articles").doc("art_1").set({
      title: "Champions League Quarter-Finals Draw",
      summary: "Official draw results announced in Nyon.",
      category: "UCL",
      leagueTag: "uefa.champions",
      sourceName: "GOALZONE Editorial",
      breakingNews: true,
      published: true,
      authorId: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot create news or run unfiltered list on news_articles
  await assertFails(aliceDb.collection("news_articles").get());
  await assertSucceeds(aliceDb.collection("news_articles").where("published", "==", true).get());
  await assertFails(
    aliceDb.collection("news_articles").doc("art_2").set({
      title: "Unauthorized Article",
      summary: "Should be blocked",
      category: "GLOBAL",
      leagueTag: "ALL",
      sourceName: "User",
      breakingNews: false,
      published: true,
      authorId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Transfers & Sponsor Ads
  await assertSucceeds(
    realAdminDb.collection("transfer_updates").doc("tr_1").set({
      playerName: "Florian Wirtz",
      fromClub: "Bayer Leverkusen",
      toClub: "Liverpool",
      fee: "€120M",
      status: "RUMOR",
      published: true,
      authorId: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("transfer_updates").where("published", "==", true).get());

  await assertSucceeds(
    realAdminDb.collection("sponsor_ads").doc("ad_1").set({
      sponsorName: "Apex Boots",
      headline: "Engineered for matchday speed",
      ctaLabel: "Explore",
      targetUrl: "https://example.com/apex",
      active: true,
      authorId: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("sponsor_ads").where("active", "==", true).get());
});

test("Reports & Subscription Requests follow owner + admin lifecycle", async () => {
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      userId: ALICE_UID,
      targetType: "MATCH",
      targetId: "match_55",
      reason: "Clock feed delayed by 2 minutes",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("reports").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("reports").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("reports").doc("rep_1").update({ status: "RESOLVED", updatedAt: new Date(Date.now() - 200) }));

  // Admin resolves report, and terminal status locks subsequent updates
  await assertSucceeds(
    realAdminDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    realAdminDb.collection("reports").doc("rep_1").update({
      status: "OPEN",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Subscription request
  await assertSucceeds(
    aliceDb.collection("subscription_requests").doc("sub_1").set({
      userId: ALICE_UID,
      plan: "PRO_MONTHLY",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    realAdminDb.collection("subscription_requests").doc("sub_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
