const nodemailer = require("nodemailer");

module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ success: false, error: "Method not allowed" });

  try {
    const {
      reportId,
      reportedUserId,
      reportedDisplayName,
      reportedUserTag,
      reportReason,
      optionalDescription
    } = req.body || {};

    if (!reportId || !reportedUserId || !reportReason) {
      return res.status(400).json({ success: false, error: "Missing required report details." });
    }

    const gmailUser = (process.env.GMAIL_USER || "").trim();
    const gmailAppPassword = (process.env.GMAIL_APP_PASSWORD || "").replace(/\s+/g, "");
    const adminEmail = (process.env.ADMIN_ALERT_EMAIL || gmailUser).trim();

    if (!gmailUser || !gmailAppPassword || !adminEmail) {
      return res.status(500).json({
        success: false,
        error: "Email alert environment variables are not configured."
      });
    }

    const transporter = nodemailer.createTransport({
      service: "gmail",
      auth: { user: gmailUser, pass: gmailAppPassword }
    });

    const safeName = String(reportedDisplayName || "Member").slice(0, 40);
    const safeTag = String(reportedUserTag || "").slice(0, 30);
    const safeReason = String(reportReason).slice(0, 100);
    const safeDesc = String(optionalDescription || "").trim().slice(0, 1000);

    await transporter.sendMail({
      from: `"QueerUp Moderation" <${gmailUser}>`,
      to: adminEmail,
      subject: `[QueerUp Report] ${safeReason} — ${safeName}`,
      text: [
        "A new user report has been submitted on QueerUp.",
        "",
        `Report ID: ${reportId}`,
        `Reported User: ${safeName}${safeTag ? ` (${safeTag})` : ""}`,
        `Reported UID: ${reportedUserId}`,
        `Reason: ${safeReason}`,
        `Description: ${safeDesc || "(none)"}`,
        "",
        "Open QueerUp Settings -> Admin Report Moderation (or Firebase Console -> reports) to review."
      ].join("\n"),
      html: `
        <h2>New QueerUp Moderation Report</h2>
        <p><strong>Report ID:</strong> ${reportId}</p>
        <p><strong>Reported User:</strong> ${safeName}${safeTag ? ` (${safeTag})` : ""}</p>
        <p><strong>Reported UID:</strong> ${reportedUserId}</p>
        <p><strong>Reason:</strong> ${safeReason}</p>
        <p><strong>Description:</strong> ${safeDesc || "<em>None provided</em>"}</p>
        <p>Open <strong>QueerUp Settings → Admin Report Moderation</strong> to review and take action.</p>
      `
    });

    return res.status(200).json({ success: true });
  } catch (err) {
    return res.status(500).json({
      success: false,
      error: err.message || "Failed to send report alert email"
    });
  }
};
