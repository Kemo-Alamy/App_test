package com.tasks3d.app.ui.theme

import com.tasks3d.app.data.AppLanguage

object HumorEngine {
    private var lastIndex = -1

    private fun pickRandom(list: List<String>): String {
        if (list.isEmpty()) return ""
        var idx = list.indices.random()
        if (list.size > 1 && idx == lastIndex) idx = (idx + 1) % list.size
        lastIndex = idx
        return list[idx]
    }

    fun greeting(name: String, lang: AppLanguage): String {
        val n = name.trim()
        val hasName = n.isNotEmpty()
        return if (lang == AppLanguage.ARABIC) {
            pickRandom(listOf(
                if (hasName) "أهلاً يا $n! قولي عايز نعمل مهمة إيه النهارده؟ 😎" else "أهلاً يا بطل! قولي عايز نعمل مهمة إيه النهارده؟ 😎",
                if (hasName) "منور يا $n ✨ احكيلي وأنا هسجلها فوراً!" else "منور ✨ احكيلي المهمة وأنا هسجلها فوراً!",
                if (hasName) "يا $n، دماغي شغالة نار 🔥 أؤمرني!" else "دماغي شغالة نار 🔥 أؤمرني بمهمة!",
                if (hasName) "جاهز يا $n؟ هات المهمة وسيب التظبيط عليا ☕" else "جاهز؟ هات المهمة وسيب التظبيط عليا ☕"
            ))
        } else {
            pickRandom(listOf(
                if (hasName) "Hey $n! Tell me what task we're crushing today 😎" else "Hey legend! What task are we crushing today? 😎",
                if (hasName) "Yo $n ✨ Speak or type, I've got the alarm ready!" else "Speak or type your task, I've got the alarm ready! ✨",
                if (hasName) "Brain warmed up, $n 🔥 Hit me with a task!" else "Brain warmed up 🔥 Hit me with a task!"
            ))
        }
    }

    fun taskCreatedJoke(title: String, name: String, lang: AppLanguage): String {
        val n = name.trim()
        val call = if (n.isNotEmpty()) "يا $n" else "يا بطل"
        val callEn = if (n.isNotEmpty()) n else "boss"
        return if (lang == AppLanguage.ARABIC) {
            pickRandom(listOf(
                "تم يا $call! سجلت «$title» ومش هسيبك تنساها 😉",
                "خلصانة! «$title» دخلت الجدول، ولو اتأخرت هصحيك بنفسي ⏰",
                "تمام التمام $call، «$title» اتكتبت ومظبوطة على الشعر ✨",
                "عاش $call! ضفت «$title».. بس افتكر تعملها مش تسيبها تتفرج علينا 😂"
            ))
        } else {
            pickRandom(listOf(
                "Locked in, $callEn! «$title» is on the shelf 😉",
                "Done! «$title» is saved — no escaping the alarm now ⏰",
                "Boom! Added «$title». Future you says thanks, $callEn ✨"
            ))
        }
    }

    fun clarifyJoke(name: String, lang: AppLanguage): String {
        val n = name.trim()
        val call = if (n.isNotEmpty()) "يا $n" else "يا صاحبي"
        val callEn = if (n.isNotEmpty()) n else "friend"
        return if (lang == AppLanguage.ARABIC) {
            pickRandom(listOf(
                "دماغي هنّجت في الحتة دي $call 😅 تقصد مهمة اسمها إيه؟ وإمتى؟",
                "ثواني $call! ما سمعتش كويس، ممكن تقول اسم المهمة والميعاد تاني؟ 🎤",
                "أنا فاهمك $call بس محتاج تفاصيل أكتر.. المهمة إيه والساعة كام؟ 🤔"
            ))
        } else {
            pickRandom(listOf(
                "My brain buffered there, $callEn 😅 What's the task title and time?",
                "Hold on $callEn, say that again with the task name and time! 🎤"
            ))
        }
    }

    fun allCompletedJoke(name: String, lang: AppLanguage): String {
        val n = name.trim()
        val call = if (n.isNotEmpty()) "يا $n" else "يا وحش"
        val callEn = if (n.isNotEmpty()) n else "champ"
        return if (lang == AppLanguage.ARABIC) {
            pickRandom(listOf(
                "عاش $call! خلصت كل المهام، روح اشرب كوباية شاي بقي ☕🎉",
                "إيه الجمدان ده $call! مفيش ولا مهمة فاضلة، أسطورة! 🏆",
                "تم القضاء على كل المهام بنجاح $call، استراحة محارب دلوقتي 😎"
            ))
        } else {
            pickRandom(listOf(
                "Clean sweep, $callEn! Go grab a coffee, you earned it ☕🎉",
                "Zero tasks left, $callEn! Absolute legend 🏆"
            ))
        }
    }

    fun sassyOverdue(taskNames: String, name: String, lang: AppLanguage): String {
        val n = name.trim()
        val call = if (n.isNotEmpty()) "يا $n" else "يا غالي"
        val callEn = if (n.isNotEmpty()) n else "friend"
        return if (lang == AppLanguage.ARABIC) {
            pickRandom(listOf(
                "$call! «$taskNames» بتسلم عليك وبتقولك إنت ناسيني ولا إيه؟ 👀",
                "الضمير الصاحي بيقولك: «$taskNames» لسه مستنياك $call 😅",
                "يا $call الحق «$taskNames» قبل ما تزعل مننا ⏰"
            ))
        } else {
            pickRandom(listOf(
                "Hey $callEn, «$taskNames» is waving at you like 'did you forget me?' 👀",
                "Friendly nudge $callEn: «$taskNames» is still waiting! ⏰"
            ))
        }
    }

    fun lazyPostponeJoke(count: Int, name: String, lang: AppLanguage): String {
        val n = name.trim()
        val call = if (n.isNotEmpty()) "يا $n" else "يا سيدي"
        val callEn = if (n.isNotEmpty()) n else "buddy"
        return if (lang == AppLanguage.ARABIC) {
            pickRandom(listOf(
                "ماشي $call، رحّلت لك $count مهام لبكرة.. بس بكرة مفيش هروب 😂",
                "هعديهالك النهارده $call! $count مهام اتأجلوا لبكرة الساعة 9 الصبح ☕",
                "استراحة النهارده $call، بس جهّز نفسك لبكرة مع $count مهام 😉"
            ))
        } else {
            pickRandom(listOf(
                "Alright $callEn, pushed $count tasks to tomorrow 9 AM. No escaping tomorrow! 😂",
                "Lazy pass granted, $callEn! $count tasks moved to tomorrow ☕"
            ))
        }
    }

    fun notificationJoke(title: String, name: String, lang: AppLanguage): String {
        val n = name.trim()
        val call = if (n.isNotEmpty()) "يا $n" else "يا بطل"
        val callEn = if (n.isNotEmpty()) n else "boss"
        return if (lang == AppLanguage.ARABIC) {
            pickRandom(listOf(
                "قوم $call! «$title» بتناديك قبل ما الضمير يرن 😂⏰",
                "يلا $call، ميعاد «$title» جه ومفيش تأجيل المرة دي 😉",
                "تنبيه خفيف $call: «$title» مستنياك تخلصها وتاخد الكأس 🏆",
                "إوعى تطنش $call! وقت «$title» بدأ حالاً 🔥"
            ))
        } else {
            pickRandom(listOf(
                "Rise and shine, $callEn! «$title» is calling your name 😂⏰",
                "Time's up $callEn! Knock out «$title» right now 😉",
                "Heads up $callEn: «$title» is waiting for you to crush it 🏆"
            ))
        }
    }
}
