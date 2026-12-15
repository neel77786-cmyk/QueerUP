const crypto = require("crypto");

function verifyOtpToken(token, secret) {
  const parts = String(token || "").split(".");
  if (parts.length !== 2) return null;
  const [payload, sig] = parts;
  const expectedSig = crypto.createHmac("sha256", secret).update(payload).digest("base64url");
  if (sig !== expectedSig) return null;
  try {
    return JSON.parse(Buffer.from(payload, "base64url").toString("utf8"));
  } catch {
    return null;
  }
}

module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ success: false, error: "Method not allowed" });

  try {
    const { email, otp, token } = req.body || {};
    const cleanEmail = String(email || "").trim().toLowerCase();
    const cleanOtp = String(otp || "").trim();

    if (!cleanEmail || !cleanOtp) {
      return res.status(400).json({ success: false, error: "Email and OTP are required." });
    }

    const gmailAppPassword = (process.env.GMAIL_APP_PASSWORD || "").replace(/\s+/g, "");
    const secret = process.env.OTP_SECRET || gmailAppPassword;
    if (!secret) {
      return res.status(500).json({ success: false, error: "Server OTP secret is not configured." });
    }

    const record = verifyOtpToken(token, secret);
    if (!record || record.email !== cleanEmail) {
      return res.status(400).json({ success: false, error: "Invalid or expired OTP session. Please resend." });
    }
    if (Date.now() > record.expiresAt) {
      return res.status(400).json({ success: false, error: "OTP expired. Please request a new code." });
    }
    if (record.otp !== cleanOtp) {
      return res.status(400).json({ success: false, error: "Invalid OTP code." });
    }

    return res.status(200).json({
      success: true,
      message: "Email verified successfully!"
    });
  } catch (err) {
    return res.status(500).json({
      success: false,
      error: err.message || "Failed to verify OTP"
    });
  }
};
