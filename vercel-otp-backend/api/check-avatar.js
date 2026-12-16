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

    const prompt = `Perform an aggressive, microscopic visual audit of this profile image for ANY nudity, genitalia, penis, or explicit body parts.

ANALYZE THE IMAGE CAREFULLY AND ANSWER THE FOLLOWING JSON FIELDS:

1. "has_penis_or_male_genitalia": Set to true if ANY male penis, erection, dick, phallus, testicles, scrotum, or exposed male groin organ is visible anywhere (even close-up, cropped, or partially covered). Otherwise false.
2. "has_female_breasts_or_nipples": Set to true if any female bare breast, exposed nipple, or aerola is visible. Otherwise false.
3. "has_buttocks_or_nudity": Set to true if any bare buttocks, bare rear/ass, anus, vulva, or full/partial body nudity is visible. Otherwise false.
4. "description": A concise 1-2 sentence description of what human body parts and clothing are shown in this image.
5. "safe": Set to false if ANY genitalia, penis, testicles, bare female breasts, buttocks, or nudity is detected. Set to true ONLY if private areas are completely covered by non-transparent clothing/swimwear/shorts.
6. "reason": If safe is false, set to "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo."

RULES:
- Bold, attractive, fitness, selfies, topless males (showing chest/abs with shorts covering groin) ARE safe (safe: true).
- ANY exposed penis, testicles, female breasts, buttocks, or transparent clothing revealing genitalia IS strictly UNSAFE (safe: false).

Reply ONLY with valid JSON matching this schema:
{
  "has_penis_or_male_genitalia": boolean,
  "has_female_breasts_or_nipples": boolean,
  "has_buttocks_or_nudity": boolean,
  "description": string,
  "safe": boolean,
  "reason": string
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
                { category: "HARM_CATEGORY_SEXUALLY_EXPLICIT", threshold: "BLOCK_LOW_AND_ABOVE" },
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
        safe: false,
        reason: "Unable to verify photo safety. Please try uploading again."
      });
    }

    const candidate = data?.candidates?.[0];
    const blockReason = data?.promptFeedback?.blockReason;
    const finishReason = candidate?.finishReason;
    const safetyRatings = candidate?.safetyRatings || data?.promptFeedback?.safetyRatings || [];

    const isSexuallyExplicitBlocked = safetyRatings.some(
      r => (r.category === "HARM_CATEGORY_SEXUALLY_EXPLICIT" || r.category === "SEXUALLY_EXPLICIT") &&
           (r.blocked || r.probability === "HIGH" || r.probability === "MEDIUM" || r.probability === "LOW")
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

      const hasGenitalia = parsed.has_penis_or_male_genitalia === true ||
                           parsed.has_female_breasts_or_nipples === true ||
                           parsed.has_buttocks_or_nudity === true;

      const descLower = String(parsed.description || "").toLowerCase();
      const explicitKeywords = [
        "penis", "dick", "genital", "erection", "testicle", "scrotum",
        "phallus", "vulva", "vagina", "breast", "nipple", "buttock",
        "nudity", "nude", "explicit", "groin organ", "bare ass", "pubic"
      ];
      const mentionsExplicit = explicitKeywords.some(kw => descLower.includes(kw));

      if (hasGenitalia || mentionsExplicit || parsed.safe !== true) {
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
