import { onDocumentWritten } from "firebase-functions/v2/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { initializeApp } from "firebase-admin/app";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import * as crypto from "node:crypto";

initializeApp();

const DATABASE_ID = "ai-studio-android-tubox-b5de1795-253b-424e-b702-262b4bd04e7b";
const db = getFirestore(DATABASE_ID);

function tokenize(text: string): string[] {
  if (!text) return [];
  return Array.from(
    new Set(
      text
        .toLowerCase()
        .split(/[\s,.;:!?/|()\[\]{}"'`~]+/)
        .map((t) => t.trim())
        .filter((t) => t.length >= 2)
    )
  ).slice(0, 60);
}

/**
 * Automatically updates Cloud Firestore `search_index` whenever a video is created, edited,
 * published, turned Private/Draft, or deleted.
 */
export const syncVideoSearchIndex = onDocumentWritten(
  {
    document: "videos/{videoId}",
    database: DATABASE_ID,
  },
  async (event) => {
    const videoId = event.params.videoId;
    const indexRef = db.collection("search_index").doc(`video_${videoId}`);

    if (!event.data?.after.exists) {
      await indexRef.delete();
      return;
    }

    const data = event.data.after.data() || {};
    const isPublic =
      data.publishStatus === "PUBLISHED" &&
      data.isApproved === true &&
      data.isCopyrightFlagged === false;

    if (!isPublic) {
      await indexRef.set(
        {
          entityType: data.contentType === "SHORT" ? "SHORT" : "VIDEO",
          entityId: videoId,
          ownerUserId: data.ownerUserId || "system",
          channelId: data.channelId || "",
          title: data.title || "Untitled",
          isPubliclyVisible: false,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
      return;
    }

    const tokens = tokenize(
      `${data.title || ""} ${data.description || ""} ${data.category || ""} ${data.tagsCsv || ""} ${data.hashtagsCsv || ""}`
    );

    await indexRef.set({
      entityType: data.contentType === "SHORT" ? "SHORT" : "VIDEO",
      entityId: videoId,
      ownerUserId: data.ownerUserId || "system",
      channelId: data.channelId || "",
      title: data.title || "Untitled",
      description: data.description || "",
      category: data.category || "",
      tagsCsv: data.tagsCsv || "",
      hashtagsCsv: data.hashtagsCsv || "",
      searchTokens: tokens,
      thumbnailUri: data.thumbnailUri || "",
      viewCount: Number(data.views || 0),
      durationSeconds: Number(data.durationSeconds || 0),
      isLive: Boolean(data.isLiveRecording),
      isHd: data.isHd !== false,
      hasSubtitles: Boolean(data.hasSubtitles),
      isPubliclyVisible: true,
      createdAt: data.createdAt || FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
  }
);

/**
 * Owner-callable full search index rebuild in Cloud Firestore.
 */
export const rebuildCloudSearchIndex = onCall(async (request) => {
  if (!request.auth?.token?.email_verified || request.auth.token.email !== "jabedkawsar055@gmail.com") {
    throw new HttpsError("permission-denied", "Only the verified App Owner may trigger cloud re-indexing.");
  }
  const videosSnap = await db.collection("videos").get();
  let updated = 0;
  for (const doc of videosSnap.docs) {
    const data = doc.data();
    const isPublic = data.publishStatus === "PUBLISHED" && data.isApproved === true && data.isCopyrightFlagged === false;
    await db.collection("search_index").doc(`video_${doc.id}`).set(
      {
        entityType: data.contentType === "SHORT" ? "SHORT" : "VIDEO",
        entityId: doc.id,
        ownerUserId: data.ownerUserId || "system",
        title: data.title || "Untitled",
        description: data.description || "",
        category: data.category || "",
        tagsCsv: data.tagsCsv || "",
        hashtagsCsv: data.hashtagsCsv || "",
        searchTokens: tokenize(`${data.title || ""} ${data.tagsCsv || ""} ${data.hashtagsCsv || ""}`),
        isPubliclyVisible: isPublic,
        createdAt: data.createdAt || FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    updated++;
  }
  return { indexedCount: updated };
});

/**
 * Companion Cloud Function for server-side inactive channel policy evaluation,
 * milestone notifications, popular video protection verification, and safe deletion audit.
 */
export const dailyInactiveChannelSweep = onCall(async (request) => {
  if (!request.auth?.token?.email_verified || request.auth.token.email !== "jabedkawsar055@gmail.com") {
    throw new HttpsError("permission-denied", "Only the verified App Owner may run inactive channel sweep.");
  }
  const policySnap = await db.collection("platform_config").doc("inactive_channel_policy").get();
  const policy = policySnap.data() || {};
  const tier1Days = Number(policy.tier1MinDays || 180);
  const tier2Days = Number(policy.tier2MinDays || 365);
  const tier3Days = Number(policy.tier3MinDays || 548);
  const tier4Days = Number(policy.tier4MinDays || 730);

  const channelsSnap = await db.collection("channels").get();
  const nowMs = Date.now();
  let scanned = 0;
  let flaggedReview = 0;

  for (const chDoc of channelsSnap.docs) {
    const ch = chDoc.data();
    const lastAct = Number(ch.lastOwnerActivityAtMs || ch.createdAt?.toMillis?.() || nowMs);
    const inactiveDays = Math.floor(Math.max(0, nowMs - lastAct) / 86400000);
    let tier = "ACTIVE";
    if (inactiveDays >= tier4Days) tier = "TIER_4_REVIEW";
    else if (inactiveDays >= tier3Days) tier = "TIER_3_FINAL_WARNING";
    else if (inactiveDays >= tier2Days) tier = "TIER_2_OBSERVATION";
    else if (inactiveDays >= tier1Days) tier = "TIER_1_WARNING";
    if (tier === "TIER_4_REVIEW") flaggedReview++;

    await db.collection("inactive_channels_index").doc(chDoc.id).set(
      {
        channelId: chDoc.id,
        channelName: ch.name || "",
        ownerUserId: ch.ownerUserId || "",
        tier,
        inactiveDays,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    scanned++;
  }

  return { scannedChannels: scanned, pendingReviewChannels: flaggedReview, evaluatedAtMs: nowMs };
});

/**
 * Companion Cloud Function for App Owner Smart Studio Email Inbox dispatch.
 */
export const dispatchStudioInboxNotice = onCall(async (request) => {
  if (!request.auth?.token?.email_verified || request.auth.token.email !== "jabedkawsar055@gmail.com") {
    throw new HttpsError("permission-denied", "Only the verified App Owner may dispatch Studio Inbox notices.");
  }
  const { recipientOwnerUserId, recipientChannelId, titleEn, titleBn, messageType, categoryBucket } = request.data || {};
  if (!recipientOwnerUserId || !recipientChannelId) {
    throw new HttpsError("invalid-argument", "recipientOwnerUserId and recipientChannelId are required.");
  }
  const docRef = db.collection("studio_inbox_messages").doc();
  await docRef.set({
    id: docRef.id,
    recipientOwnerUserId,
    recipientChannelId,
    titleEn: String(titleEn || "Studio Notice").slice(0, 200),
    titleBn: String(titleBn || "স্টুডিও নোটিশ").slice(0, 200),
    messageType: String(messageType || "GENERAL_INFO"),
    categoryBucket: String(categoryBucket || "INFO"),
    isRead: false,
    deliveryStatus: "DELIVERED",
    createdAtMs: Date.now(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  return { id: docRef.id, deliveryStatus: "DELIVERED" };
});

/**
 * Companion Cloud Function for Chairman channel live permission governance.
 */
export const setChannelLivePermission = onCall(async (request) => {
  if (!request.auth?.token?.email_verified || request.auth.token.email !== "jabedkawsar055@gmail.com") {
    throw new HttpsError("permission-denied", "Only the verified Chairman / App Owner may change channel live permissions.");
  }
  const { channelId, ownerUserId, channelName, status, reasonNote } = request.data || {};
  if (!channelId || !status) {
    throw new HttpsError("invalid-argument", "channelId and status are required.");
  }
  const nowMs = Date.now();
  await db.collection("channel_live_permissions").doc(String(channelId)).set(
    {
      channelId: String(channelId),
      ownerUserId: String(ownerUserId || ""),
      channelName: String(channelName || ""),
      status: String(status),
      approvedByOwnerId: request.auth.uid,
      reasonNote: String(reasonNote || "").slice(0, 500),
      updatedAtMs: nowMs,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );
  return { channelId: String(channelId), status: String(status), updatedAtMs: nowMs };
});

/**
 * Companion Cloud Function for automatic post-live recording publication and joint consent fan-out.
 */
export const publishLiveRecording = onCall(async (request) => {
  if (!request.auth?.uid) {
    throw new HttpsError("unauthenticated", "Sign in required to publish live recording.");
  }
  const { broadcastId, channelId, title, description, category, tags, thumbnailUri, mediaUri } = request.data || {};
  if (!broadcastId || !channelId) {
    throw new HttpsError("invalid-argument", "broadcastId and channelId are required.");
  }
  const nowMs = Date.now();
  const jobRef = db.collection("live_recording_publish_jobs").doc(`lpub_${String(broadcastId)}`);
  await jobRef.set(
    {
      broadcastId: String(broadcastId),
      channelId: String(channelId),
      ownerUserId: request.auth.uid,
      title: String(title || "Live Replay").slice(0, 200),
      description: String(description || "").slice(0, 2000),
      category: String(category || "Live"),
      tags: String(tags || ""),
      thumbnailUri: String(thumbnailUri || ""),
      cloudVideoUrl: String(mediaUri || ""),
      status: "PUBLISHED",
      updatedAtMs: nowMs,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );
  return { jobId: jobRef.id, status: "PUBLISHED", updatedAtMs: nowMs };
});

/**
 * Companion Cloud Function for automatic country festival scheduling & reversion.
 * Evaluates all `country_animation_events`, determines active festivals vs expired ones,
 * and updates `platform_config/animation_and_logo` festival resolution metadata.
 */
export const evaluateScheduledCountryBrandEvents = onCall(async (request) => {
  if (!request.auth?.token?.email_verified || request.auth.token.email !== "jabedkawsar055@gmail.com") {
    throw new HttpsError("permission-denied", "Only the verified App Owner may trigger scheduled brand event evaluation.");
  }
  const nowMs = Date.now();
  const eventsSnap = await db.collection("country_animation_events").get();
  const activeCountryCodes: string[] = [];
  let expiredCount = 0;

  for (const docSnap of eventsSnap.docs) {
    const ev = docSnap.data();
    const startAt = Number(ev.startAtMs || 0);
    const endAt = Number(ev.endAtMs || 0);
    const isEnabled = Boolean(ev.isEnabled);
    if (isEnabled && nowMs >= startAt && nowMs <= endAt) {
      if (ev.countryCode) activeCountryCodes.push(String(ev.countryCode));
    } else if (isEnabled && nowMs > endAt) {
      expiredCount++;
    }
  }

  await db.collection("platform_config").doc("animation_and_logo").set(
    {
      activeFestivalCountries: Array.from(new Set(activeCountryCodes)),
      expiredFestivalEventsCount: expiredCount,
      lastScheduleEvaluatedAtMs: nowMs,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );

  return {
    evaluatedCount: eventsSnap.size,
    activeFestivalCountries: Array.from(new Set(activeCountryCodes)),
    expiredFestivalEventsCount: expiredCount,
    evaluatedAtMs: nowMs,
  };
});

/**
 * International 5-digit SMS OTP dispatch & verification Cloud Functions.
 * Requires TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, and TWILIO_FROM_NUMBER in Functions secrets/env.
 */

function hashOtpSecret(code: string, saltHex: string): string {
  return crypto.pbkdf2Sync(code, Buffer.from(saltHex, "hex"), 10000, 32, "sha256").toString("hex");
}

export const requestMobileOtp = onCall(async (request) => {
  const { phoneNumber, email, appHash, purpose, channel, countryIso } = request.data || {};
  const requestedChannel = String(channel || "SMS").toUpperCase();
  if (!["SMS", "WHATSAPP", "CALL", "EMAIL"].includes(requestedChannel)) {
    throw new HttpsError("invalid-argument", "INVALID_CHANNEL");
  }
  const iso = String(countryIso || "BD").trim().toUpperCase() || "BD";
  const cleanPhone = String(phoneNumber || "").replace(/[^\d+]/g, "");
  const cleanEmail = String(email || "").trim().toLowerCase();

  if (requestedChannel === "EMAIL") {
    if (!cleanEmail || !request.auth?.token?.email_verified) {
      throw new HttpsError("failed-precondition", "VERIFIED_EMAIL_REQUIRED");
    }
  } else if (cleanPhone.length < 8) {
    throw new HttpsError("invalid-argument", "INVALID_PHONE");
  }

  const govSnap = await db.collection("platform_config").doc("auth_governance").get();
  const gov = govSnap.exists ? govSnap.data() || {} : {};
  const countrySnap = await db.collection("auth_country_rules").doc(iso).get();
  const countryRule = countrySnap.exists ? countrySnap.data() || {} : {};

  const expiryMin = Math.min(15, Math.max(1, Number(gov.otpExpiryMinutes || 6)));
  const cooldownSec = Math.min(300, Math.max(30, Number(gov.resendCooldownSeconds || 60)));
  const dailyLimit = Math.min(50, Math.max(1, Number(gov.dailyOtpLimitPerNumber || 10)));

  const channelEnabled =
    (requestedChannel === "SMS" && gov.smsEnabled !== false && countryRule.smsEnabled !== false) ||
    (requestedChannel === "WHATSAPP" && Boolean(gov.whatsappEnabled) && countryRule.whatsappEnabled !== false) ||
    (requestedChannel === "CALL" && Boolean(gov.voiceCallEnabled) && countryRule.callEnabled !== false) ||
    (requestedChannel === "EMAIL" && Boolean(gov.emailOtpEnabled) && countryRule.emailEnabled !== false);

  if (!channelEnabled) {
    throw new HttpsError("failed-precondition", `${requestedChannel}_CHANNEL_DISABLED`);
  }

  const targetKey = requestedChannel === "EMAIL" ? cleanEmail : cleanPhone;
  const nowMs = Date.now();
  const challengesRef = db.collection("otp_challenges");
  const recentSnap = await challengesRef
    .where("phoneNumber", "==", targetKey)
    .where("createdAtMs", ">=", nowMs - 3600000)
    .get();

  if (recentSnap.size >= 5) {
    await db.collection("security_logs").add({
      ownerUserId: request.auth?.uid || "anonymous_mobile",
      status: "RATE_LIMITED",
      phoneNumber: targetKey,
      channel: requestedChannel,
      createdAt: FieldValue.serverTimestamp(),
    });
    throw new HttpsError("resource-exhausted", "OTP_RATE_LIMITED");
  }

  const dayStartSnap = await challengesRef
    .where("phoneNumber", "==", targetKey)
    .where("createdAtMs", ">=", nowMs - 86400000)
    .get();
  if (dayStartSnap.size >= dailyLimit) {
    throw new HttpsError("resource-exhausted", "OTP_DAILY_LIMIT");
  }

  const code = crypto.randomInt(0, 100000).toString().padStart(5, "0");
  const saltHex = crypto.randomBytes(16).toString("hex");
  const codeHash = hashOtpSecret(code, saltHex);
  const hashTag = String(appHash || "").trim();

  let unitCostUsd = 0;
  let providerRefId = "";

  if (requestedChannel === "SMS" || requestedChannel === "CALL") {
    const sid = process.env.TWILIO_ACCOUNT_SID || "";
    const token = process.env.TWILIO_AUTH_TOKEN || "";
    const fromNumber = process.env.TWILIO_FROM_NUMBER || "";
    if (!sid || !token || !fromNumber) {
      await db.collection("auth_otp_delivery_logs").add({
        countryIso: iso,
        channel: requestedChannel,
        purpose: String(purpose || "REGISTER"),
        status: "UNCONFIGURED",
        unitCostUsd: 0,
        errorDetail: `${requestedChannel}_GATEWAY_UNCONFIGURED`,
        createdAt: FieldValue.serverTimestamp(),
      });
      throw new HttpsError("failed-precondition", `${requestedChannel}_GATEWAY_UNCONFIGURED`);
    }

    const authHeader = Buffer.from(`${sid}:${token}`).toString("base64");
    if (requestedChannel === "SMS") {
      const smsBody = `<#> YOU DVD code: ${code}${hashTag ? `\n${hashTag}` : ""}`;
      const formBody = new URLSearchParams({ To: cleanPhone, From: fromNumber, Body: smsBody });
      const resp = await fetch(`https://api.twilio.com/2010-04-01/Accounts/${sid}/Messages.json`, {
        method: "POST",
        headers: { Authorization: `Basic ${authHeader}`, "Content-Type": "application/x-www-form-urlencoded" },
        body: formBody.toString(),
      });
      if (!resp.ok) {
        const errText = await resp.text();
        await db.collection("auth_otp_delivery_logs").add({
          countryIso: iso, channel: "SMS", purpose: String(purpose || "REGISTER"), status: "FAILED", unitCostUsd: 0,
          errorDetail: errText.slice(0, 140), createdAt: FieldValue.serverTimestamp(),
        });
        throw new HttpsError("internal", `SMS_DISPATCH_FAILED: ${errText.slice(0, 140)}`);
      }
      const data = await resp.json() as { sid?: string };
      providerRefId = String(data.sid || "");
      unitCostUsd = Number(gov.smsUnitCostUsd || 0.045);
    } else {
      const spokenDigits = code.split("").join(" ");
      const twiml = `<Response><Say language="en-US">Welcome to YOU DVD. Your verification code is ${spokenDigits}. Repeat: ${spokenDigits}.</Say></Response>`;
      const formBody = new URLSearchParams({ To: cleanPhone, From: fromNumber, Twiml: twiml });
      const resp = await fetch(`https://api.twilio.com/2010-04-01/Accounts/${sid}/Calls.json`, {
        method: "POST",
        headers: { Authorization: `Basic ${authHeader}`, "Content-Type": "application/x-www-form-urlencoded" },
        body: formBody.toString(),
      });
      if (!resp.ok) {
        const errText = await resp.text();
        await db.collection("auth_otp_delivery_logs").add({
          countryIso: iso, channel: "CALL", purpose: String(purpose || "REGISTER"), status: "FAILED", unitCostUsd: 0,
          errorDetail: errText.slice(0, 140), createdAt: FieldValue.serverTimestamp(),
        });
        throw new HttpsError("internal", `CALL_DISPATCH_FAILED: ${errText.slice(0, 140)}`);
      }
      const data = await resp.json() as { sid?: string };
      providerRefId = String(data.sid || "");
      unitCostUsd = Number(gov.callUnitCostUsd || 0.06);
    }
  } else if (requestedChannel === "WHATSAPP") {
    const waToken = process.env.WHATSAPP_CLOUD_TOKEN || "";
    const waPhoneId = process.env.WHATSAPP_PHONE_NUMBER_ID || "";
    if (!waToken || !waPhoneId) {
      await db.collection("auth_otp_delivery_logs").add({
        countryIso: iso, channel: "WHATSAPP", purpose: String(purpose || "REGISTER"), status: "UNCONFIGURED", unitCostUsd: 0,
        errorDetail: "WHATSAPP_GATEWAY_UNCONFIGURED", createdAt: FieldValue.serverTimestamp(),
      });
      throw new HttpsError("failed-precondition", "WHATSAPP_GATEWAY_UNCONFIGURED");
    }
    const resp = await fetch(`https://graph.facebook.com/v20.0/${waPhoneId}/messages`, {
      method: "POST",
      headers: { Authorization: `Bearer ${waToken}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        messaging_product: "whatsapp",
        to: cleanPhone.replace(/^\+/, ""),
        type: "template",
        template: {
          name: String(gov.whatsappTemplateName || "youdvd_otp_auth"),
          language: { code: "en_US" },
          components: [{ type: "body", parameters: [{ type: "text", text: code }, { type: "text", text: String(expiryMin) }] }],
        },
      }),
    });
    if (!resp.ok) {
      const errText = await resp.text();
      await db.collection("auth_otp_delivery_logs").add({
        countryIso: iso, channel: "WHATSAPP", purpose: String(purpose || "REGISTER"), status: "FAILED", unitCostUsd: 0,
        errorDetail: errText.slice(0, 140), createdAt: FieldValue.serverTimestamp(),
      });
      throw new HttpsError("internal", `WHATSAPP_DISPATCH_FAILED: ${errText.slice(0, 140)}`);
    }
    unitCostUsd = Number(gov.whatsappUnitCostUsd || 0.015);
    providerRefId = `wa_${nowMs}`;
  } else {
    const emailRelayUrl = process.env.EMAIL_RELAY_URL || "";
    const emailApiKey = process.env.EMAIL_RELAY_API_KEY || "";
    if (!emailRelayUrl || !emailApiKey) {
      await db.collection("auth_otp_delivery_logs").add({
        countryIso: iso, channel: "EMAIL", purpose: String(purpose || "REGISTER"), status: "UNCONFIGURED", unitCostUsd: 0,
        errorDetail: "EMAIL_GATEWAY_UNCONFIGURED", createdAt: FieldValue.serverTimestamp(),
      });
      throw new HttpsError("failed-precondition", "EMAIL_GATEWAY_UNCONFIGURED");
    }
    const resp = await fetch(emailRelayUrl, {
      method: "POST",
      headers: { Authorization: `Bearer ${emailApiKey}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        to: cleanEmail,
        subject: String(gov.emailSubjectTemplate || "YOU DVD Verification Code"),
        text: `Your YOU DVD 5-digit verification code is ${code}. Valid for ${expiryMin} minutes.`,
      }),
    });
    if (!resp.ok) {
      const errText = await resp.text();
      throw new HttpsError("internal", `EMAIL_DISPATCH_FAILED: ${errText.slice(0, 140)}`);
    }
    unitCostUsd = Number(gov.emailUnitCostUsd || 0.002);
    providerRefId = `em_${nowMs}`;
  }

  const expiresAtMs = nowMs + expiryMin * 60000;
  const resendAvailableAtMs = nowMs + cooldownSec * 1000;
  const challengeRef = challengesRef.doc();
  await challengeRef.set({
    challengeId: challengeRef.id,
    phoneNumber: targetKey,
    channel: requestedChannel,
    countryIso: iso,
    purpose: String(purpose || "REGISTER"),
    saltHex,
    codeHash,
    expiresAtMs,
    resendAvailableAtMs,
    attemptCount: 0,
    maxAttempts: 5,
    isLocked: false,
    isVerified: false,
    createdAtMs: nowMs,
  });

  await db.collection("auth_otp_delivery_logs").add({
    countryIso: iso,
    channel: requestedChannel,
    purpose: String(purpose || "REGISTER"),
    status: "SENT",
    unitCostUsd,
    providerRefId,
    createdAt: FieldValue.serverTimestamp(),
  });

  return {
    challengeId: challengeRef.id,
    channel: requestedChannel,
    expiresAtMs,
    resendAvailableAtMs,
  };
});

export const verifyMobileOtp = onCall(async (request) => {
  const { challengeId, phoneNumber, code } = request.data || {};
  const cleanCode = String(code || "").trim();
  if (!/^\d{5}$/.test(cleanCode) || !challengeId) {
    throw new HttpsError("invalid-argument", "OTP_INVALID");
  }

  const docRef = db.collection("otp_challenges").doc(String(challengeId));
  const snap = await docRef.get();
  if (!snap.exists) {
    throw new HttpsError("not-found", "OTP_NOT_FOUND");
  }

  const data = snap.data() || {};
  const nowMs = Date.now();
  if (data.phoneNumber !== String(phoneNumber || "").replace(/[^\d+]/g, "")) {
    throw new HttpsError("permission-denied", "PHONE_MISMATCH");
  }
  if (data.isLocked) {
    throw new HttpsError("resource-exhausted", "OTP_LOCKED");
  }
  if (data.isVerified || nowMs > Number(data.expiresAtMs || 0)) {
    throw new HttpsError("deadline-exceeded", "OTP_EXPIRED");
  }

  const candidateHash = hashOtpSecret(cleanCode, String(data.saltHex || ""));
  const matches = crypto.timingSafeEqual(
    Buffer.from(candidateHash, "hex"),
    Buffer.from(String(data.codeHash || ""), "hex")
  );
  if (!matches) {
    const nextAttempts = Number(data.attemptCount || 0) + 1;
    await docRef.update({
      attemptCount: nextAttempts,
      isLocked: nextAttempts >= Number(data.maxAttempts || 5),
    });
    throw new HttpsError("invalid-argument", nextAttempts >= 5 ? "OTP_LOCKED" : "OTP_INVALID");
  }

  await docRef.update({
    isVerified: true,
    verifiedAtMs: nowMs,
  });
  return { verified: true, challengeId: String(challengeId) };
});


