module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ safe: true, error: "Method not allowed" });

  try {
    const { imageBase64 } = req.body || {};
    const cleanB64 = String(imageBase64 || "").trim();
    if (!cleanB64) {
      return res.status(400).json({ safe: false, reason: "Image is empty." });
    }

    const apiKey = (process.env.GEMINI_API_KEY || "").trim();
    if (!apiKey) {
      return res.status(200).json({ safe: true, note: "GEMINI_API_KEY not configured" });
    }

    const prompt =
      "Check this profile picture. Allow shirtless, swimwear, gym, fitness, bold, or sexy photos (return safe: true). " +
      "ONLY block if there is actual nudity, exposed genitals, exposed breasts/buttocks, or explicit sexual acts. " +
      "Reply ONLY with JSON: {\"safe\": true} or {\"safe\": false, \"reason\": \"Nude or explicit photos are not allowed. Please upload another photo.\"}";

    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [
            {
              parts: [
                { text: prompt },
                { inline_data: { mime_type: "image/jpeg", data: cleanB64 } }
              ]
            }
          ],
          generationConfig: { responseMimeType: "application/json" }
        })
      }
    );

    const data = await response.json();
    const blockReason = data?.promptFeedback?.blockReason;
    const finishReason = data?.candidates?.[0]?.finishReason;
    if (blockReason || finishReason === "SAFETY" || finishReason === "PROHIBITED_CONTENT") {
      return res.status(200).json({
        safe: false,
        reason: "Nude or explicit photos are not allowed. Please upload another photo."
      });
    }

    const text = data?.candidates?.[0]?.content?.parts?.[0]?.text || "";
    const parsed = JSON.parse(text);
    const isSafe = parsed.safe !== false;
    return res.status(200).json({
      safe: isSafe,
      reason: isSafe ? null : (parsed.reason || "Nude or explicit photos are not allowed. Please upload another photo.")
    });
  } catch (_err) {
    return res.status(200).json({ safe: true });
  }
};
