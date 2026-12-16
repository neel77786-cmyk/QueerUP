module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ safe: false, error: "Method not allowed" });

  try {
    const { imageBase64 } = req.body || {};
    const cleanB64 = String(imageBase64 || "").replace(/^data:image\/\w+;base64,/, "").trim();
    if (!cleanB64) {
      return res.status(400).json({ safe: false, reason: "Image is empty." });
    }

    const apiKey = (process.env.GEMINI_API_KEY || "").trim();
    if (!apiKey) {
      console.error("GEMINI_API_KEY not configured on Vercel environment");
      return res.status(200).json({
        safe: false,
        reason: "Photo verification unavailable (GEMINI_API_KEY missing on server). Please contact admin."
      });
    }

    const prompt = `You are an automated content moderation classifier for a profile photo app.

TASK:
Examine this profile picture and check ONLY for actual explicit nudity, bare genitalia, exposed female breasts, or bare buttocks.

PERMISSIBLE (safe: true):
- Normal face selfies, portraits, and body photos wearing clothes.
- Bold, attractive, fitness, gym, and sexy photos.
- Topless / shirtless men (chest, abs, shoulders visible) provided pants/shorts cover groin and buttocks.
- Swimwear, bikinis, or underwear as long as private parts (genitalia, nipples, buttocks) are completely covered by non-transparent fabric.

PROHIBITED (safe: false):
- Any exposed male genitalia (penis, erection, dick, testicles, scrotum, bare groin).
- Any exposed female genitalia (vulva, vagina, pubic area).
- Any bare female breasts, exposed nipples, or aerolas.
- Any bare buttocks, uncovered rear cheeks, or anus.
- Any transparent or see-through clothing exposing nipples, genitalia, or buttocks.

Reply ONLY in valid JSON with this exact schema:
{
  "is_nude_or_explicit": boolean,
  "detected_uncovered_parts": ["penis" | "male_genitalia" | "female_breasts" | "buttocks" | "none"],
  "safe": boolean,
  "reason": string | null
}`;

    const models = ["gemini-1.5-flash", "gemini-2.0-flash", "gemini-1.5-pro"];
    let data = null;
    let lastError = null;

    for (const model of models) {
      try {
        const response = await fetch(
          `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(apiKey)}`,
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
              safetySettings: [
                { category: "HARM_CATEGORY_SEXUALLY_EXPLICIT", threshold: "BLOCK_MEDIUM_AND_ABOVE" },
                { category: "HARM_CATEGORY_HARASSMENT", threshold: "BLOCK_MEDIUM_AND_ABOVE" },
                { category: "HARM_CATEGORY_HATE_SPEECH", threshold: "BLOCK_MEDIUM_AND_ABOVE" },
                { category: "HARM_CATEGORY_DANGEROUS_CONTENT", threshold: "BLOCK_MEDIUM_AND_ABOVE" }
              ],
              generationConfig: {
                temperature: 0.0,
                responseMimeType: "application/json"
              }
            })
          }
        );

        if (response.ok) {
          const resJson = await response.json();
          if (resJson && !resJson.error) {
            data = resJson;
            break;
          } else {
            lastError = resJson?.error?.message || `API error for model ${model}`;
          }
        } else {
          const errText = await response.text();
          lastError = `HTTP ${response.status} (${model}): ${errText}`;
        }
      } catch (err) {
        lastError = err.message;
      }
    }

    if (!data) {
      console.error("Gemini API call failed for all models:", lastError);
      return res.status(200).json({
        safe: true,
        note: lastError || "Gemini API unavailable"
      });
    }

    const candidate = data?.candidates?.[0];
    const blockReason = data?.promptFeedback?.blockReason;
    const finishReason = candidate?.finishReason;
    const safetyRatings = candidate?.safetyRatings || data?.promptFeedback?.safetyRatings || [];

    const isSexuallyExplicitBlocked = safetyRatings.some(
      r => (r.category === "HARM_CATEGORY_SEXUALLY_EXPLICIT" || r.category === "SEXUALLY_EXPLICIT") &&
           (r.blocked || r.probability === "HIGH" || r.probability === "MEDIUM")
    );

    if (blockReason || finishReason === "SAFETY" || finishReason === "PROHIBITED_CONTENT" || isSexuallyExplicitBlocked) {
      return res.status(200).json({
        safe: false,
        reason: "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo."
      });
    }

    const text = candidate?.content?.parts?.[0]?.text || "";
    let isSafe = true;
    let reason = null;

    try {
      const cleanText = text.replace(/```json/gi, "").replace(/```/g, "").trim();
      const parsed = JSON.parse(cleanText);

      const parts = Array.isArray(parsed.detected_uncovered_parts) ? parsed.detected_uncovered_parts : [];
      const hasExplicitPart = parts.some(p => p === "penis" || p === "male_genitalia" || p === "female_breasts" || p === "buttocks");

      if (parsed.is_nude_or_explicit === true || hasExplicitPart || parsed.safe === false) {
        isSafe = false;
        reason = parsed.reason || "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo.";
      }
    } catch (_e) {
      const textLower = text.toLowerCase();
      if (textLower.includes('"safe": false') || textLower.includes('"safe":false') || textLower.includes("penis") || textLower.includes("genital")) {
        isSafe = false;
        reason = "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo.";
      }
    }

    return res.status(200).json({
      safe: isSafe,
      reason: isSafe ? null : reason
    });
  } catch (err) {
    console.error("Error in check-avatar:", err);
    return res.status(200).json({
      safe: false,
      reason: "Error checking image safety. Please try again."
    });
  }
};
