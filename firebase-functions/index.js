const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");

exports.geminiAssistant = onRequest({ secrets: [GEMINI_API_KEY], cors: true }, async (req, res) => {
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });

  const { text, userName, currentDate, language } = req.body || {};
  if (!text) return res.status(400).json({ error: "Missing text" });

  const nameHint = userName ? `اسم المستخدم: ${userName}` : "المستخدم لم يدخل اسماً";
  const langRule = language === "en"
    ? "Respond in playful, witty English."
    : "رد باللهجة المصرية الخفيفة والمرحة مع إفيه مختلف كل مرة.";

  const systemPrompt = `أنت "جيمي" المساعد الذكي المرح جوه تطبيق مهام. ${nameHint}. التاريخ والوقت الحالي: ${currentDate}.
${langRule}
حلل طلب المستخدم وأرجع JSON فقط بهذا الشكل:
{
  "action": "create_task" | "clarify" | "chat",
  "title": "عنوان المهمة أو فارغ",
  "notes": "التفاصيل أو فارغ",
  "dueDateIso": "yyyy-MM-dd'T'HH:mm" أو null,
  "hasTime": true | false,
  "reminderMode": 0 (بدون) | 1 (إشعار) | 2 (منبه),
  "priority": 0 (عادي) | 1 (متوسط) | 2 (عاجل),
  "repeatRule": 0 | 1 (يومي) | 2 (أسبوعي) | 3 (شهري),
  "reply": "ردك المرح للمستخدم، ولو في حاجة مش واضحة في التاريخ أو المهمة اسأله بأسلوب لطيف"
}`;

  try {
    const apiRes = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${GEMINI_API_KEY.value()}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ role: "user", parts: [{ text: `${systemPrompt}\n\nطلب المستخدم: ${text}` }] }],
          generationConfig: { responseMimeType: "application/json", temperature: 0.9 }
        })
      }
    );
    const data = await apiRes.json();
    const rawText = data?.candidates?.[0]?.content?.parts?.[0]?.text || "{}";
    return res.status(200).json(JSON.parse(rawText));
  } catch (err) {
    return res.status(500).json({ error: err.message });
  }
});
