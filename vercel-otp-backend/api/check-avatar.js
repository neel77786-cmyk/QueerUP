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

            // Strict threshold: Exposed genitalia, penis, bare breasts, buttocks or sexual display > 0.15 is unsafe
            const isUnsafe = sexualDisplay >= 0.15 || sexualActivity >= 0.15 || erotica >= 0.25;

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
      console.error("No valid API credentials configured on Vercel environment");
      return res.status(200).json({
        safe: false,
        reason: "Photo verification unavailable. Please contact server admin."
      });
    }

    const prompt = `Inspect this profile picture for ANY nudity or explicit body parts.
Check for: male genitalia, penis, erection, dick, testicles, female genitalia, bare female breasts, exposed nipples, bare buttocks.
Reply ONLY in valid JSON:
{
  "nudity": true/false,
  "safe": true/false
}`;

    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`;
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
      const text = aiData?.candidates?.[0]?.content?.parts?.[0]?.text || "";
      const textLower = text.toLowerCase();
      try {
        const parsed = JSON.parse(text.replace(/```json/gi, "").replace(/```/g, "").trim());
        const isNude = parsed.nudity === true || parsed.safe === false;
        return res.status(200).json({
          safe: !isNude,
          reason: isNude ? "Nude or explicit photos (including genitalia) are strictly prohibited. Please upload a proper profile photo." : null
        });
      } catch (_e) {
        const containsExplicit = textLower.includes("true") || textLower.includes("penis") || textLower.includes("nude");
        return res.status(200).json({
          safe: !containsExplicit,
          reason: containsExplicit ? "Nude or explicit photos are strictly prohibited." : null
        });
      }
    }

    return res.status(200).json({
      safe: false,
      reason: "Unable to verify photo safety. Please try uploading again."
    });
  } catch (err) {
    console.error("Error in check-avatar:", err);
    return res.status(200).json({
      safe: false,
      reason: "Error checking image safety. Please try again."
    });
  }
};
