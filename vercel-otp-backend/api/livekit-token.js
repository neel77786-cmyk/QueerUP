const crypto = require("crypto");

function createLiveKitJwt(apiKey, apiSecret, identity, roomName) {
  const now = Math.floor(Date.now() / 1000);
  const header = Buffer.from(JSON.stringify({ alg: "HS256", typ: "JWT" })).toString("base64url");
  const payload = Buffer.from(
    JSON.stringify({
      iss: apiKey,
      sub: identity,
      nbf: now - 10,
      exp: now + 3600,
      video: {
        roomJoin: true,
        room: roomName,
        canPublish: true,
        canSubscribe: true
      }
    })
  ).toString("base64url");
  const sig = crypto.createHmac("sha256", apiSecret).update(`${header}.${payload}`).digest("base64url");
  return `${header}.${payload}.${sig}`;
}

module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ success: false, error: "Method not allowed" });

  try {
    const { roomName, identity } = req.body || {};
    const cleanRoom = String(roomName || "").trim();
    const cleanIdentity = String(identity || "").trim();
    if (!cleanRoom || !cleanIdentity) {
      return res.status(400).json({ success: false, error: "roomName and identity are required." });
    }

    const url = (process.env.LIVEKIT_URL || "").trim();
    const apiKey = (process.env.LIVEKIT_API_KEY || "").trim();
    const apiSecret = (process.env.LIVEKIT_API_SECRET || "").trim();

    if (!url || !apiKey || !apiSecret) {
      return res.status(500).json({
        success: false,
        error: "LIVEKIT_URL, LIVEKIT_API_KEY, and LIVEKIT_API_SECRET must be set on Vercel."
      });
    }

    const token = createLiveKitJwt(apiKey, apiSecret, cleanIdentity, cleanRoom);
    return res.status(200).json({ success: true, url, token });
  } catch (err) {
    return res.status(500).json({ success: false, error: err.message || "Failed to generate token" });
  }
};
