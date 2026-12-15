const nodemailer = require("nodemailer");

globalThis.__otpStore = globalThis.__otpStore || new Map();

module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ success: false, error: "Method not allowed" });

  try {
    const { email } = req.body || {};
    const cleanEmail = String(email || "").trim().toLowerCase();
    if (!cleanEmail || !cleanEmail.includes("@")) {
      return res.status(400).json({ success: false, error: "Valid email is required." });
    }

    const otp = String(Math.floor(100000 + Math.random() * 900000));
    globalThis.__otpStore.set(cleanEmail, {
      otp,
      expiresAt: Date.now() + 10 * 60 * 1000
    });

    const gmailUser = process.env.GMAIL_USER;
    const gmailAppPassword = process.env.GMAIL_APP_PASSWORD;
    if (!gmailUser || !gmailAppPassword) {
      return res.status(500).json({
        success: false,
        error: "GMAIL_USER and GMAIL_APP_PASSWORD environment variables are not set on Vercel."
      });
    }

    const transporter = nodemailer.createTransport({
      service: "gmail",
      auth: { user: gmailUser, pass: gmailAppPassword }
    });

    await transporter.sendMail({
      from: `"QueerUp" <${gmailUser}>`,
      to: cleanEmail,
      subject: "Your QueerUp Verification Code",
      text: `Your QueerUp verification OTP code is: ${otp}\n\nThis code expires in 10 minutes.`,
      html: `<p>Your QueerUp verification OTP code is:</p><h2>${otp}</h2><p>This code expires in 10 minutes.</p>`
    });

    return res.status(200).json({
      success: true,
      message: `OTP code sent to ${cleanEmail}`,
      cooldownSeconds: 45
    });
  } catch (err) {
    return res.status(500).json({
      success: false,
      error: err.message || "Failed to send OTP"
    });
  }
};
