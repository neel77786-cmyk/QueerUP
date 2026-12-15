globalThis.__otpStore = globalThis.__otpStore || new Map();

module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ success: false, error: "Method not allowed" });

  try {
    const { email, otp } = req.body || {};
    const cleanEmail = String(email || "").trim().toLowerCase();
    const cleanOtp = String(otp || "").trim();

    if (!cleanEmail || !cleanOtp) {
      return res.status(400).json({ success: false, error: "Email and OTP are required." });
    }

    const record = globalThis.__otpStore.get(cleanEmail);
    if (!record) {
      return res.status(400).json({ success: false, error: "No OTP found for this email. Please resend." });
    }
    if (Date.now() > record.expiresAt) {
      globalThis.__otpStore.delete(cleanEmail);
      return res.status(400).json({ success: false, error: "OTP expired. Please request a new code." });
    }
    if (record.otp !== cleanOtp) {
      return res.status(400).json({ success: false, error: "Invalid OTP code." });
    }

    globalThis.__otpStore.delete(cleanEmail);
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
