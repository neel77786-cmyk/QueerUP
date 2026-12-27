const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");

const DEFAULT_DB_ID = "ai-studio-android-queerup-0f64591b-ba99-4387-97f0-ed7639390361";

function initFirebaseAdmin() {
  if (admin.apps.length > 0) return admin.app();
  const raw = (process.env.FIREBASE_SERVICE_ACCOUNT_JSON || "").trim();
  if (!raw) {
    throw new Error("FIREBASE_SERVICE_ACCOUNT_JSON is not configured.");
  }
  let serviceAccount;
  if (raw.startsWith("{")) {
    serviceAccount = JSON.parse(raw);
  } else {
    serviceAccount = JSON.parse(Buffer.from(raw, "base64").toString("utf8"));
  }
  if (serviceAccount && typeof serviceAccount.private_key === "string") {
    let pk = serviceAccount.private_key.replace(/\\n/g, "\n").trim();
    const match = pk.match(/-----BEGIN ([A-Z ]+)-----([\s\S]+?)-----END \1-----/);
    if (match) {
      const label = match[1];
      const body = match[2].replace(/\s+/g, "");
      const lines = body.match(/.{1,64}/g) || [];
      pk = `-----BEGIN ${label}-----\n${lines.join("\n")}\n-----END ${label}-----\n`;
    }
    serviceAccount.private_key = pk;
  }
  return admin.initializeApp({
    credential: admin.credential.cert(serviceAccount)
  });
}

module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept, Authorization");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") {
    return res.status(405).json({ success: false, error: "Method not allowed" });
  }

  try {
    const app = initFirebaseAdmin();
    const authHeader = req.headers.authorization || "";
    const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!idToken) {
      return res.status(401).json({ success: false, error: "Missing Authorization Bearer token." });
    }

    const decoded = await admin.auth(app).verifyIdToken(idToken);
    const senderUid = decoded.uid;

    const {
      recipientUid,
      type = "message",
      title = "QueerUp",
      body = "You have a new update.",
      peerUid = senderUid,
      route = ""
    } = req.body || {};

    if (!recipientUid || typeof recipientUid !== "string" || recipientUid === senderUid) {
      return res.status(400).json({ success: false, error: "Invalid recipientUid." });
    }

    const dbId = (process.env.FIRESTORE_DATABASE_ID || DEFAULT_DB_ID).trim();
    const db = getFirestore(app, dbId);

    // Respect mutual blocks before sending any push
    const [block1, block2] = await Promise.all([
      db.collection("blocks").doc(`${recipientUid}_${senderUid}`).get(),
      db.collection("blocks").doc(`${senderUid}_${recipientUid}`).get()
    ]);
    if (block1.exists || block2.exists) {
      return res.status(200).json({ success: true, skipped: "blocked" });
    }

    const userSnap = await db.collection("users").doc(recipientUid).get();
    const fcmToken = userSnap.exists ? (userSnap.get("fcmToken") || "").trim() : "";
    if (!fcmToken) {
      return res.status(200).json({ success: true, skipped: "no_fcm_token" });
    }

    const cleanType = String(type || "message").toLowerCase();
    const channelId =
      cleanType === "call" || cleanType === "video_call"
        ? "queerup_calls"
        : cleanType === "tap" || cleanType === "like"
          ? "queerup_taps"
          : cleanType === "view" || cleanType === "profile_view"
            ? "queerup_views"
            : "queerup_messages";

    const safeTitle = String(title || "QueerUp").slice(0, 80);
    const safeBody = String(body || "New update").slice(0, 200);
    const safeRoute = String(route || (cleanType === "tap" ? "taps" : `chat/${senderUid}`)).slice(0, 120);

    try {
      const messageId = await admin.messaging(app).send({
        token: fcmToken,
        notification: {
          title: safeTitle,
          body: safeBody
        },
        data: {
          type: cleanType,
          title: safeTitle,
          body: safeBody,
          peerUid: String(peerUid || senderUid),
          senderUid: String(senderUid),
          route: safeRoute
        },
        android: {
          priority: "high",
          notification: {
            channelId,
            visibility: "PUBLIC",
            sound: "default",
            defaultSound: true,
            defaultVibrateTimings: true
          }
        }
      });
      return res.status(200).json({ success: true, messageId });
    } catch (sendErr) {
      const code = sendErr && sendErr.code ? String(sendErr.code) : "";
      if (
        code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token"
      ) {
        await db.collection("users").doc(recipientUid).update({
          fcmToken: admin.firestore.FieldValue.delete()
        }).catch(() => {});
        return res.status(200).json({ success: true, skipped: "stale_token_removed" });
      }
      throw sendErr;
    }
  } catch (err) {
    return res.status(500).json({
      success: false,
      error: err.message || "Failed to send push notification"
    });
  }
};
