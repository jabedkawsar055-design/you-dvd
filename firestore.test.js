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
const OWNER_UID = "owner_uid_999";
const OWNER_EMAIL = "jabedkawsar055@gmail.com";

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

test("Users PII isolation: unauthenticated and cross-user reads fail; owner/self succeeds", async () => {
  const created = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Creator",
      email: "alice@example.com",
      phoneNumber: "01711111111",
      role: "USER",
      isBlocked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Self read succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cannot escalate role on create or update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "OWNER",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob & unauth cannot read Alice PII
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Channels & Videos: private/draft/unapproved videos cannot be read publicly; owner reads succeed", async () => {
  const created = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_alice").set({
      channelId: "ch_alice",
      ownerUserId: ALICE_UID,
      name: "Alice Bangla Tech",
      category: "Tech",
      channelType: "CREATOR",
      isApproved: true,
      isVerified: false,
      subscriberCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Draft video by Alice
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_draft").set({
      channelId: "ch_alice",
      ownerUserId: ALICE_UID,
      title: "Secret Draft",
      description: "Private work in progress",
      contentType: "LONG",
      category: "Tech",
      publishStatus: "DRAFT",
      isApproved: true,
      isCopyrightFlagged: false,
      isHd: true,
      hasSubtitles: false,
      views: 0,
      likes: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Public & Bob CANNOT read DRAFT video
  await assertFails(unauthDb.collection("videos").doc("vid_draft").get());
  await assertFails(bobDb.collection("videos").doc("vid_draft").get());

  // Alice CAN query her own videos
  await assertSucceeds(
    aliceDb.collection("videos").where("ownerUserId", "==", ALICE_UID).get()
  );

  // Unauthenticated CAN query only PUBLISHED + APPROVED + not flagged videos
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_pub").set({
      channelId: "ch_alice",
      ownerUserId: ALICE_UID,
      title: "Public Video",
      description: "Everyone can watch",
      contentType: "LONG",
      category: "Tech",
      publishStatus: "PUBLISHED",
      isApproved: true,
      isCopyrightFlagged: false,
      views: 10,
      likes: 2,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    unauthDb.collection("videos")
      .where("publishStatus", "==", "PUBLISHED")
      .where("isApproved", "==", true)
      .where("isCopyrightFlagged", "==", false)
      .get()
  );
});

test("Search Index enforces visibility & Stories validate strict TEXT/PHOTO enum", async () => {
  const created = new Date(Date.now() - 3000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_alice").set({
      channelId: "ch_alice",
      ownerUserId: ALICE_UID,
      name: "Alice Bangla",
      category: "Education",
      channelType: "CREATOR",
      isApproved: true,
      isVerified: false,
      subscriberCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Story must not accept SHORT type
  await assertFails(
    aliceDb.collection("stories").doc("st_bad").set({
      ownerUserId: ALICE_UID,
      channelId: "ch_alice",
      channelName: "Alice Bangla",
      storyType: "SHORT",
      caption: "Bad story",
      isPublic: true,
      expiresAtMs: Date.now() + 86400000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("stories").doc("st_ok").set({
      ownerUserId: ALICE_UID,
      channelId: "ch_alice",
      channelName: "Alice Bangla",
      storyType: "TEXT",
      caption: "Hello TUBOX Story",
      isPublic: true,
      expiresAtMs: Date.now() + 86400000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Search index: private doc blocked from public query
  await assertSucceeds(
    aliceDb.collection("search_index").doc("idx_priv").set({
      entityType: "VIDEO",
      entityId: "vid_draft",
      ownerUserId: ALICE_UID,
      title: "Private Hidden Title",
      searchTokens: ["private", "hidden"],
      isPubliclyVisible: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(unauthDb.collection("search_index").doc("idx_priv").get());
  await assertSucceeds(
    unauthDb.collection("search_index").where("isPubliclyVisible", "==", true).get()
  );
});

test("Owner-only enforcement on home_promotions, platform_config, ai_action_logs (spoof blocked)", async () => {
  const created = new Date(Date.now() - 3000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const spoofOwnerDb = testEnv.authenticatedContext("hacker_uid", { email: OWNER_EMAIL, email_verified: false }).firestore();
  const regularDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Unverified email spoof MUST fail
  await assertFails(
    spoofOwnerDb.collection("home_promotions").doc("promo_1").set({
      ownerUserId: "hacker_uid",
      title: "Fake Ad",
      mediaType: "IMAGE",
      targetLink: "https://evil.example",
      ctaType: "VISIT",
      placementPosition: "TOP",
      isEnabled: true,
      impressions: 0,
      clicks: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Regular user cannot write platform_config or read ai_action_logs
  await assertFails(
    regularDb.collection("platform_config").doc("global").set({
      ownerUserId: ALICE_UID,
      videoUploadsEnabled: false,
      shortsEnabled: false,
      storyEnabled: false,
      liveStreamingEnabled: false,
      postEnabled: false,
      searchEnabled: false,
      adsEnabled: false,
      updatedAt: created,
    })
  );
  await assertFails(regularDb.collection("ai_action_logs").get());

  // Verified Owner succeeds
  await assertSucceeds(
    ownerDb.collection("home_promotions").doc("promo_1").set({
      ownerUserId: OWNER_UID,
      title: "TUBOX Premium Promo",
      mediaType: "IMAGE",
      targetLink: "https://tubox.app",
      ctaType: "VISIT",
      placementPosition: "TOP",
      isEnabled: true,
      impressions: 0,
      clicks: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("News Promotion: strictly Owner-only write/edit/delete; public reads enabled items only", async () => {
  const updated = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const regularDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Regular user cannot create news_promotions
  await assertFails(
    regularDb.collection("news_promotions").doc("news_bad").set({
      ownerUserId: ALICE_UID,
      title: "Unauthorized News",
      details: "Should fail",
      category: "IMPORTANT_NOTICE",
      isEnabled: true,
      updatedAt: updated,
    })
  );

  // Owner can publish enabled news & disabled draft news
  await assertSucceeds(
    ownerDb.collection("news_promotions").doc("news_live").set({
      ownerUserId: OWNER_UID,
      title: "National Day Live Notice",
      details: "Official broadcast schedule.",
      category: "NATIONAL_DAY",
      isEnabled: true,
      updatedAt: updated,
    })
  );
  await assertSucceeds(
    ownerDb.collection("news_promotions").doc("news_off").set({
      ownerUserId: OWNER_UID,
      title: "Paused Notice",
      details: "Not shown publicly",
      category: "IMPORTANT_NOTICE",
      isEnabled: false,
      updatedAt: updated,
    })
  );

  // Public/regular user can query enabled news, but CANNOT read paused news or update/delete
  await assertSucceeds(
    unauthDb.collection("news_promotions").where("isEnabled", "==", true).get()
  );
  await assertFails(unauthDb.collection("news_promotions").doc("news_off").get());
  await assertFails(regularDb.collection("news_promotions").doc("news_live").delete());

  // Owner can edit and delete
  await assertSucceeds(
    ownerDb.collection("news_promotions").doc("news_live").update({
      title: "Updated National Day Notice",
      isEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(ownerDb.collection("news_promotions").doc("news_live").delete());
});

test("Ads Center: applicants create PENDING_REVIEW only; Owner/Admin manage packages, config, and delete", async () => {
  const updated = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Regular user cannot self-approve campaign on create
  await assertFails(
    aliceDb.collection("ad_campaigns").doc("camp_cheat").set({
      ownerUserId: ALICE_UID,
      applicantUserId: ALICE_UID,
      companyName: "Self Approve Co",
      adTypeCode: "SKIPPABLE_VIDEO",
      durationSeconds: 15,
      totalPriceBdt: 500,
      paymentVerified: true,
      videoReviewedByOwner: true,
      status: "RUNNING",
      impressionsServed: 0,
      completedViews: 0,
      skipsCount: 0,
      updatedAt: updated,
    })
  );

  // Regular user can submit PENDING_REVIEW
  await assertSucceeds(
    aliceDb.collection("ad_campaigns").doc("camp_ok").set({
      ownerUserId: ALICE_UID,
      applicantUserId: ALICE_UID,
      companyName: "Dhaka Studio Ads",
      adTypeCode: "SKIPPABLE_VIDEO",
      durationSeconds: 15,
      totalPriceBdt: 500,
      paymentVerified: false,
      videoReviewedByOwner: false,
      status: "PENDING_REVIEW",
      impressionsServed: 0,
      completedViews: 0,
      skipsCount: 0,
      updatedAt: updated,
    })
  );

  // Regular user cannot approve or delete campaign
  await assertFails(aliceDb.collection("ad_campaigns").doc("camp_ok").delete());
  await assertFails(
    aliceDb.collection("ad_campaigns").doc("camp_ok").update({
      status: "RUNNING",
      paymentVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can approve/publish campaign, configure ad_packages & ad_platform_config, and delete
  await assertSucceeds(
    ownerDb.collection("ad_campaigns").doc("camp_ok").update({
      status: "RUNNING",
      paymentVerified: true,
      videoReviewedByOwner: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("ad_packages").doc("pkg_1").set({
      ownerUserId: OWNER_UID,
      name: "Starter Pack",
      adTypeCode: "SKIPPABLE_VIDEO",
      durationSeconds: 15,
      priceBdt: 500,
      isEnabled: true,
      updatedAt: updated,
    })
  );
  await assertSucceeds(
    ownerDb.collection("ad_platform_config").doc("global").set({
      ownerUserId: OWNER_UID,
      defaultSkipAfterSeconds: 5,
      defaultBasePriceBdt: 500,
      updatedAt: updated,
    })
  );
  await assertSucceeds(unauthDb.collection("ad_packages").where("isEnabled", "==", true).get());
  await assertSucceeds(unauthDb.collection("ad_platform_config").doc("global").get());
  await assertSucceeds(ownerDb.collection("ad_packages").doc("pkg_1").delete());
  await assertSucceeds(ownerDb.collection("ad_campaigns").doc("camp_ok").delete());
});

test("Personal Time Management isolation & immutable ai_action_logs", async () => {
  const ts = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Alice writes her own time profile & item
  await assertSucceeds(
    aliceDb.collection("user_time_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dailyWatchLimitMinutes: 90,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("user_time_items").doc("tm_item_1").set({
      ownerUserId: ALICE_UID,
      title: "Morning Study",
      updatedAt: ts,
    })
  );

  // Even App Owner CANNOT read Alice's personal time data
  await assertFails(ownerDb.collection("user_time_profiles").doc(ALICE_UID).get());
  await assertFails(ownerDb.collection("user_time_items").doc("tm_item_1").get());

  // Owner can create ai_action_logs, cannot update or delete them
  await assertSucceeds(
    ownerDb.collection("ai_action_logs").doc("ai_log_1_EXECUTED").set({
      ownerUserId: OWNER_UID,
      commandPrompt: "Scan videos",
      actionDomain: "VIDEO_CONTENT",
      status: "EXECUTED",
      summaryBn: "সম্পন্ন",
      createdAt: ts,
    })
  );
  await assertFails(
    ownerDb.collection("ai_action_logs").doc("ai_log_1_EXECUTED").update({
      status: "TAMPERED",
    })
  );
  await assertFails(ownerDb.collection("ai_action_logs").doc("ai_log_1_EXECUTED").delete());
});

test("Users Google Account metadata: verified Google token allows emailVerified=true, unverified token cannot spoof emailVerified", async () => {
  const ts = new Date(Date.now() - 2000);
  const verifiedAliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice.verified@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    verifiedAliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Google",
      email: "alice.verified@gmail.com",
      googleAccountId: "google_sub_alice_123",
      emailVerified: true,
      authProvider: "GOOGLE_FIREBASE",
      role: "USER",
      isBlocked: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  const unverifiedBobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.fake@gmail.com",
    email_verified: false,
  }).firestore();

  await assertFails(
    unverifiedBobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob Spoof",
      email: "bob.fake@gmail.com",
      googleAccountId: "google_sub_bob_456",
      emailVerified: true,
      authProvider: "GOOGLE_FIREBASE",
      role: "USER",
      isBlocked: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("OTP challenges are strictly server-only and security logs are owner-read only", async () => {
  const ts = new Date(Date.now() - 2000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  // Direct client reads/writes to otp_challenges MUST fail even for authenticated users or owner
  await assertFails(aliceDb.collection("otp_challenges").doc("otp_1").get());
  await assertFails(aliceDb.collection("otp_challenges").doc("otp_1").set({ codeHash: "fake" }));
  await assertFails(ownerDb.collection("otp_challenges").doc("otp_1").get());

  // Security logs: signed-in client can log own event; only owner can read/list
  await assertSucceeds(
    aliceDb.collection("security_logs").doc("slog_1").set({
      ownerUserId: ALICE_UID,
      status: "DISPATCH_UNCONFIGURED",
      createdAt: ts,
    })
  );
  await assertFails(aliceDb.collection("security_logs").doc("slog_1").get());
  await assertSucceeds(ownerDb.collection("security_logs").doc("slog_1").get());
});

test("Auth governance rejects secret tokens and enforces owner-only writes", async () => {
  const ts = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const validGov = {
    ownerUserId: OWNER_UID,
    smsEnabled: true,
    whatsappEnabled: true,
    callEnabled: false,
    emailEnabled: true,
    otpExpiryMinutes: 6,
    resendCooldownSeconds: 60,
    dailyOtpLimitPerNumber: 5,
    requireOtpOnNewDeviceSignIn: true,
    suspiciousAttemptThreshold: 3,
    updatedAt: ts,
  };

  // Non-owner cannot write auth_governance
  await assertFails(aliceDb.collection("platform_config").doc("auth_governance").set(validGov));

  // Owner CANNOT store secrets in auth_governance
  await assertFails(
    ownerDb.collection("platform_config").doc("auth_governance").set({
      ...validGov,
      twilioAuthToken: "secret_token_should_be_rejected",
    })
  );
  await assertFails(
    ownerDb.collection("platform_config").doc("auth_governance").set({
      ...validGov,
      apiKey: "secret_api_key_rejected",
    })
  );

  // Valid non-secret auth_governance succeeds and is publicly readable
  await assertSucceeds(ownerDb.collection("platform_config").doc("auth_governance").set(validGov));
  await assertSucceeds(unauthDb.collection("platform_config").doc("auth_governance").get());

  // Country rules: public read, owner-only write
  await assertFails(
    aliceDb.collection("auth_country_rules").doc("BD").set({
      countryIso: "BD",
      smsEnabled: true,
      whatsappEnabled: true,
      callEnabled: true,
      emailEnabled: false,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    ownerDb.collection("auth_country_rules").doc("BD").set({
      countryIso: "BD",
      smsEnabled: true,
      whatsappEnabled: true,
      callEnabled: true,
      emailEnabled: false,
      updatedAt: ts,
    })
  );
  await assertSucceeds(unauthDb.collection("auth_country_rules").doc("BD").get());

  // OTP delivery logs: owner-only immutable
  await assertFails(
    aliceDb.collection("auth_otp_delivery_logs").doc("log_otp_1").set({
      channel: "SMS",
      status: "SENT",
      estimatedCostUsd: 0.015,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    ownerDb.collection("auth_otp_delivery_logs").doc("log_otp_1").set({
      channel: "SMS",
      status: "SENT",
      estimatedCostUsd: 0.015,
      createdAt: ts,
    })
  );
  await assertFails(aliceDb.collection("auth_otp_delivery_logs").doc("log_otp_1").get());
  await assertFails(ownerDb.collection("auth_otp_delivery_logs").doc("log_otp_1").update({ status: "FAILED" }));
  await assertFails(ownerDb.collection("auth_otp_delivery_logs").doc("log_otp_1").delete());

  // Trusted devices: cross-user isolation
  await assertSucceeds(
    aliceDb.collection("trusted_auth_devices").doc(`${ALICE_UID}__dev1`).set({
      userId: ALICE_UID,
      deviceId: "dev1",
      isTrusted: true,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("trusted_auth_devices").doc(`${BOB_UID}__dev1`).set({
      userId: BOB_UID,
      deviceId: "dev1",
      isTrusted: true,
      updatedAt: ts,
    })
  );
});

test("Owner Activity Collections: strict owner-only access and immutable baselines", async () => {
  const ts = new Date(Date.now() - 1000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Immutable baseline: Owner can create, nobody can update or delete, Alice cannot read/write
  await assertFails(
    aliceDb.collection("immutable_baselines").doc("acc_u1").set({
      recordType: "ACCOUNT",
      userId: "u1",
      fullName: "Alice",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    ownerDb.collection("immutable_baselines").doc("acc_u1").set({
      recordType: "ACCOUNT",
      userId: "u1",
      fullName: "Alice",
      createdAt: ts,
    })
  );
  await assertFails(ownerDb.collection("immutable_baselines").doc("acc_u1").update({ fullName: "Tampered" }));
  await assertFails(ownerDb.collection("immutable_baselines").doc("acc_u1").delete());
  await assertFails(aliceDb.collection("immutable_baselines").doc("acc_u1").get());

  // Activity events: Owner-only append-only
  await assertSucceeds(
    ownerDb.collection("owner_activity_events").doc("evt_1").set({
      eventType: "SIGN_IN",
      userId: "u1",
      titleEn: "Signed In",
      createdAt: ts,
    })
  );
  await assertFails(ownerDb.collection("owner_activity_events").doc("evt_1").update({ eventType: "OTHER" }));
  await assertFails(aliceDb.collection("owner_activity_events").doc("evt_1").get());

  // Device sessions: Owner can create/update/end session; Alice blocked
  await assertSucceeds(
    ownerDb.collection("device_sessions").doc("dev1__u1").set({
      deviceId: "dev1",
      userId: "u1",
      isSessionActive: true,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    ownerDb.collection("device_sessions").doc("dev1__u1").update({
      isSessionActive: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("device_sessions").doc("dev1__u1").get());

  // Saved reports: Owner-only
  await assertSucceeds(
    ownerDb.collection("saved_activity_reports").doc("rep_1").set({
      rangeCode: "TODAY",
      formatCode: "BOTH",
      totalAccountsSnapshot: 10,
      createdAt: ts,
    })
  );
  await assertFails(aliceDb.collection("saved_activity_reports").doc("rep_1").get());
});





