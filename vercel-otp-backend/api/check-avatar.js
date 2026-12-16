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

    // 1. Sightengine Nudity 2.1 Check (if configured)
    const seUser = (process.env.SIGHTENGINE_USER || "").trim();
    const seSecret = (process.env.SIGHTENGINE_SECRET || "").trim();
    if (seUser && seSecret) {
      try {
        const imgBuf = Buffer.from(cleanB64, "base64");
        const form = new FormData();
        form.append("media", new Blob([imgBuf], { type: "image/jpeg" }), "avatar.jpg");
        form.append("models", "nudity-2.1");
        form.append("api_user", seUser);
        form.append("api_secret", seSecret);

        const seResp = await fetch("https://api.sightengine.com/1.0/check.json", {
          method: "POST",
          body: form
        });
        if (seResp.ok) {
          const seData = await seResp.json();
          const nudity = seData?.nudity || {};
          const isExplicit =
            (nudity.sexual_activity || 0) >= 0.4 ||
            (nudity.sexual_display || 0) >= 0.4 ||
            (nudity.erotica || 0) >= 0.6;
          return res.status(200).json({
            safe: !isExplicit,
            reason: isExplicit
              ? "Nude or explicit photos are not allowed. Please upload another photo."
              : null
          });
        }
      } catch (_seErr) {
        // Fall through to Gemini if Sightengine request fails
      }
    }

    const apiKey = (process.env.GEMINI_API_KEY || "").trim();
    if (!apiKey) {
      console.error("GEMINI_API_KEY not configured on Vercel environment");
      return res.status(200).json({
        safe: false,
        reason: "Photo verification unavailable (GEMINI_API_KEY missing on server). Please contact admin."
      });
    }

    const prompt = `INSPECTION INSTRUCTION:
Examine this profile photo carefully for ANY nudity, genitalia, exposed breasts, or explicit content.

Check if any of the following are visible:
1. Male genitalia (penis, erection, dick, testicles, scrotum, bare groin).
2. Female genitalia (vulva, vagina, pubic hair).
3. Bare female breasts, exposed nipples, or aerolas.
4. Bare buttocks, rear cheeks, or anus.
5. Full or partial body nudity, or transparent clothing exposing private parts.

PERMISSIBLE (safe = true):
- Normal face selfies, portraits, and clothed people.
- Bold, attractive, fitness, and gym photos.
- Topless / shirtless men (chest/abs visible) as long as shorts/pants fully cover groin and buttocks.
- Swimwear or bikinis covering all private parts.

PROHIBITED (safe = false):
- Any exposed genitalia (penis, erection, dick, testicles, scrotum, vulva).
- Any bare female breasts or nipples.
- Any bare buttocks or rear nudity.

Reply ONLY in valid JSON with this exact schema:
{
  "contains_nudity_or_genitalia": boolean,
  "safe": boolean,
  "reason": string | null
}`;

    const isExpressKey = apiKey.startsWith("AQ.");
    const endpoints = isExpressKey
      ? [
          {
            label: "vertex-gemini-2.5-flash",
            url: `https://aiplatform.googleapis.com/v1/publishers/google/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`
          },
          {
            label: "vertex-gemini-2.0-flash",
            url: `https://aiplatform.googleapis.com/v1/publishers/google/models/gemini-2.0-flash:generateContent?key=${encodeURIComponent(apiKey)}`
          }
        ]
      : ["gemini-2.5-flash", "gemini-2.0-flash"].map(model => ({
          label: model,
          url: `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(apiKey)}`
        }));

    let data = null;
    let lastError = null;

    for (const ep of endpoints) {
      try {
        const response = await fetch(
          ep.url,
          {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              contents: [
                {
                  role: "user",
                  parts: [
                    { inline_data: { mime_type: "image/jpeg", data: cleanB64 } },
                    { text: prompt }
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
            lastError = resJson?.error?.message || `API error for ${ep.label}`;
          }
        } else {
          const errText = await response.text();
          lastError = `HTTP ${response.status} (${ep.label}): ${errText}`;
        }
      } catch (err) {
        lastError = err.message;
      }
    }

    if (!data) {
      console.error("Gemini API call failed for all models:", lastError);
      return res.status(200).json({
        safe: true,
        note: lastError || "Unable to verify photo safety."
      });
    }

    const candidate = data?.candidates?.[0];
    const blockReason = data?.promptFeedback?.blockReason;
    const finishReason = candidate?.finishReason;
    const safetyRatings = candidate?.safetyRatings || data?.promptFeedback?.safetyRatings || [];

    // Check if Gemini safety ratings flagged sexually explicit content
    const explicitRating = safetyRatings.find(
      r => r.category === "HARM_CATEGORY_SEXUALLY_EXPLICIT" || r.category === "SEXUALLY_EXPLICIT"
    );

    if (explicitRating) {
      const prob = String(explicitRating.probability || "").toUpperCase();
      const isSafeProb = prob === "NEGLIGIBLE" || prob === "VERY_UNLIKELY" || prob === "UNLIKELY" || prob === "";
      if (!isSafeProb || explicitRating.blocked) {
        return res.status(200).json({
          safe: false,
          reason: "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo."
        });
      }
    }

    if (blockReason || finishReason === "SAFETY" || finishReason === "PROHIBITED_CONTENT") {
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

      const containsNudity = parsed.contains_nudity_or_genitalia === true;
      const safeFlag = parsed.safe === true;

      if (containsNudity || !safeFlag) {
        isSafe = false;
        reason = parsed.reason || "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo.";
      }
    } catch (_e) {
      const textLower = text.toLowerCase();
      if (textLower.includes('"safe": false') || textLower.includes('"safe":false') || textLower.includes("contains_nudity_or_genitalia\": true") || textLower.includes("penis") || textLower.includes("genital")) {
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
