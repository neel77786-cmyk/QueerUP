module.exports = async (req, res) => {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Accept");
  if (req.method === "OPTIONS") return res.status(200).end();
  if (req.method !== "POST") return res.status(405).json({ safe: false, error: "Method not allowed" });

  try {
    const parsedBody = typeof req.body === "string" ? JSON.parse(req.body || "{}") : (req.body || {});
    const { imageBase64 } = parsedBody;
    const cleanB64 = String(imageBase64 || "").replace(/^data:image\/\w+;base64,/, "").trim();
    if (!cleanB64) {
      return res.status(400).json({ safe: false, reason: "Image is empty." });
    }

    // 1. Sightengine Nudity Moderation (Primary)
    const seUser = (process.env.SIGHTENGINE_USER || process.env.SIGHTENGINE_API_USER || "").trim();
    const seSecret = (process.env.SIGHTENGINE_SECRET || process.env.SIGHTENGINE_API_SECRET || "").trim();

    if (seUser && seSecret) {
      try {
        const imageBuffer = Buffer.from(cleanB64, "base64");
        const formData = new FormData();
        formData.append("media", new Blob([imageBuffer], { type: "image/jpeg" }), "image.jpg");
        formData.append("models", "nudity-2.1");
        formData.append("api_user", seUser);
        formData.append("api_secret", seSecret);

        const seResponse = await fetch("https://api.sightengine.com/1.0/check.json", {
          method: "POST",
          body: formData
        });

        if (seResponse.ok) {
          const seData = await seResponse.json();
          if (seData && seData.status === "success" && seData.nudity) {
            const nudity = seData.nudity;
            const sexualDisplay = Number(nudity.sexual_display || 0);
            const sexualActivity = Number(nudity.sexual_activity || 0);
            const erotica = Number(nudity.erotica || 0);

            // Block explicit nudity, genitalia, and sexual activity without false-banning normal portraits
            const isUnsafe = sexualDisplay >= 0.45 || sexualActivity >= 0.45 || erotica >= 0.70;

            return res.status(200).json({
              safe: !isUnsafe,
              reason: isUnsafe
                ? "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo."
                : null
            });
          }
        } else {
          console.error("Sightengine API HTTP Error:", seResponse.status, await seResponse.text());
        }
      } catch (seErr) {
        console.error("Sightengine API Exception:", seErr);
      }
    }

    // 2. Gemini Vision AI Moderation (Fallback)
    const apiKey = (process.env.GEMINI_API_KEY || "").trim();
    if (!apiKey) {
      console.warn("GEMINI_API_KEY not configured; allowing upload without blocking users.");
      return res.status(200).json({ safe: true, reason: null });
    }

    const prompt = `Inspect this profile picture for ANY explicit nudity or explicit body parts.
Check for: exposed male genitalia, penis, testicles, exposed female genitalia, bare female breasts/nipples, bare buttocks, sexual acts.
Normal portraits, selfies, clothed photos, or mild shirtless/fitness photos without genitalia or explicit nudity are SAFE.
Reply ONLY in valid JSON:
{
  "nudity": true/false,
  "safe": true/false
}`;

    const modelsToTry = ["gemini-2.5-flash", "gemini-2.0-flash"];
    for (const model of modelsToTry) {
      const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(apiKey)}`;
      const aiResponse = await fetch(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [
            {
              parts: [
                { inline_data: { mime_type: "image/jpeg", data: cleanB64 } },
                { text: prompt }
              ]
            }
          ],
          safetySettings: [
            { category: "HARM_CATEGORY_SEXUALLY_EXPLICIT", threshold: "BLOCK_MEDIUM_AND_ABOVE" }
          ],
          generationConfig: { temperature: 0.0, responseMimeType: "application/json" }
        })
      });

      if (aiResponse.ok) {
        const aiData = await aiResponse.json();
        const candidate = aiData?.candidates?.[0];
        if (candidate?.finishReason === "SAFETY") {
          return res.status(200).json({
            safe: false,
            reason: "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo."
          });
        }
        const text = candidate?.content?.parts?.[0]?.text || "";
        const textLower = text.toLowerCase();
        try {
          const parsed = JSON.parse(text.replace(/```json/gi, "").replace(/```/g, "").trim());
          const isNude = parsed.nudity === true || parsed.safe === false;
          return res.status(200).json({
            safe: !isNude,
            reason: isNude ? "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo." : null
          });
        } catch (_e) {
          const containsExplicit = textLower.includes("\"nudity\": true") || textLower.includes("\"safe\": false");
          return res.status(200).json({
            safe: !containsExplicit,
            reason: containsExplicit ? "Nude or explicit photos are strictly prohibited." : null
          });
        }
      }
    }

    // If moderation services are temporarily unreachable/quota-limited, do not block all uploads
    return res.status(200).json({ safe: true, reason: null });
  } catch (err) {
    console.error("Error in check-avatar:", err);
    return res.status(200).json({ safe: true, reason: null });
  }
};
