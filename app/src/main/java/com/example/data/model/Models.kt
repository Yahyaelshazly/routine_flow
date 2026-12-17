package com.example.data.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class AppLanguage(val code: String) {
    AR("ar"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AR
    }
}

data class AppSettings(
    val isDarkMode: Boolean = true,
    val soundEnabled: Boolean = true,
    val autoAdvance: Boolean = false,
    val language: AppLanguage = AppLanguage.AR
)

data class RoutineStep(
    val id: String = "s_${UUID.randomUUID().toString().take(8)}",
    val emoji: String = "✅",
    val title: String,
    val minutes: Int = 5
)

data class Routine(
    val id: String = "r_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val emoji: String = "⚡",
    val colorHex: String = "#6366F1",
    val time: String = "08:00",
    val days: List<Int> = listOf(0, 1, 2, 3, 4, 5, 6), // 0=Sun .. 6=Sat
    val steps: List<RoutineStep> = emptyList(),
    val sortOrder: Long = System.currentTimeMillis()
) {
    val totalMinutes: Int
        get() = steps.sumOf { it.minutes.coerceAtLeast(1) }
}

data class CompletionRecord(
    val id: String = "h_${UUID.randomUUID().toString().take(8)}",
    val routineId: String,
    val routineName: String,
    val emoji: String,
    val dateKey: String, // yyyy-MM-dd
    val plannedMinutes: Int,
    val actualMinutes: Int,
    val completedAt: Long = System.currentTimeMillis()
)

data class TemplateStepSpec(
    val emoji: String,
    val titleAr: String,
    val titleEn: String,
    val minutes: Int
)

data class RoutineTemplate(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val emoji: String,
    val colorHex: String,
    val time: String,
    val days: List<Int>,
    val steps: List<TemplateStepSpec>
) {
    fun localizedName(lang: AppLanguage): String = if (lang == AppLanguage.EN) nameEn else nameAr

    val totalMinutes: Int
        get() = steps.sumOf { it.minutes }

    fun toRoutine(lang: AppLanguage, sortOrder: Long = System.currentTimeMillis()): Routine = Routine(
        id = "r_${UUID.randomUUID().toString().take(10)}",
        name = localizedName(lang),
        emoji = emoji,
        colorHex = colorHex,
        time = time,
        days = days,
        sortOrder = sortOrder,
        steps = steps.map { step ->
            RoutineStep(
                id = "s_${UUID.randomUUID().toString().take(8)}",
                emoji = step.emoji,
                title = if (lang == AppLanguage.EN) step.titleEn else step.titleAr,
                minutes = step.minutes
            )
        }
    )
}

object RoutineCatalog {
    val routineEmojis = listOf("☀️", "📚", "🌙", "💪", "🧘", "💻", "🧹", "🍳", "🚿", "🎯", "⚡", "🎵")
    val stepEmojis = listOf("💧", "🛏️", "🪥", "🧘", "📖", "☕", "📝", "💻", "📵", "🚿", "🏃", "✅")
    val accentColorHexes = listOf(
        "#6366F1", // Indigo
        "#10B981", // Emerald
        "#F59E0B", // Amber
        "#EC4899", // Pink
        "#06B6D4", // Cyan
        "#8B5CF6", // Violet
        "#EF4444"  // Red
    )

    val templates: List<RoutineTemplate> = listOf(
        RoutineTemplate(
            id = "tpl-morning",
            nameAr = "روتين الصباح المنعش",
            nameEn = "Energizing Morning",
            emoji = "☀️",
            colorHex = "#F59E0B",
            time = "07:30",
            days = listOf(0, 1, 2, 3, 4, 5, 6),
            steps = listOf(
                TemplateStepSpec("💧", "شرب كوب ماء كبير", "Drink a glass of water", 2),
                TemplateStepSpec("🛏️", "ترتيب السرير", "Make the bed", 3),
                TemplateStepSpec("🪥", "غسل الوجه والأسنان", "Wash face & brush teeth", 5),
                TemplateStepSpec("🧘", "تمدد وتنفس عميق", "Quick stretch & breathing", 5),
                TemplateStepSpec("📝", "تحديد أهم 3 مهام اليوم", "Pick top 3 priorities", 5)
            )
        ),
        RoutineTemplate(
            id = "tpl-study",
            nameAr = "جلسة مذاكرة وتركيز",
            nameEn = "Deep Focus Session",
            emoji = "📚",
            colorHex = "#6366F1",
            time = "16:00",
            days = listOf(0, 1, 2, 3, 4),
            steps = listOf(
                TemplateStepSpec("📵", "تفعيل وضع الصامت وترتيب المكتب", "Silence phone & clear desk", 3),
                TemplateStepSpec("🎯", "تركيز عميق (الجولة الأولى)", "Deep focus sprint 1", 25),
                TemplateStepSpec("☕", "استراحة قصيرة وحركة", "Short movement break", 5),
                TemplateStepSpec("📖", "مراجعة وتلخيص ما تعلمته", "Review & summarize notes", 10)
            )
        ),
        RoutineTemplate(
            id = "tpl-evening",
            nameAr = "روتين تهدئة المساء",
            nameEn = "Evening Wind-Down",
            emoji = "🌙",
            colorHex = "#8B5CF6",
            time = "22:00",
            days = listOf(0, 1, 2, 3, 4, 5, 6),
            steps = listOf(
                TemplateStepSpec("🧹", "ترتيب سريع للغرفة", "5-minute room tidy", 5),
                TemplateStepSpec("📵", "إبعاد الهاتف والشاشات", "Put phone away", 2),
                TemplateStepSpec("🚿", "تحضير ملابس الغد والعناية الشخصية", "Prep tomorrow & skincare", 8),
                TemplateStepSpec("📖", "قراءة هادئة قبل النوم", "Calm reading before bed", 15)
            )
        ),
        RoutineTemplate(
            id = "tpl-adhd-reset",
            nameAr = "إنقاذ سريع من التشتت",
            nameEn = "ADHD 10-Min Reset",
            emoji = "⚡",
            colorHex = "#10B981",
            time = "13:00",
            days = listOf(0, 1, 2, 3, 4, 5, 6),
            steps = listOf(
                TemplateStepSpec("💧", "ماء وتنفس عميق", "Water & deep breaths", 2),
                TemplateStepSpec("📝", "تفريغ الأفكار على ورقة", "Brain dump on paper", 3),
                TemplateStepSpec("✅", "اختيار أصغر خطوة والبدء فوراً", "Do the smallest 1st step", 5)
            )
        )
    )

    fun starterRoutines(lang: AppLanguage): List<Routine> {
        val now = System.currentTimeMillis()
        return listOf(
            templates[0].toRoutine(lang, sortOrder = now + 300),
            templates[1].toRoutine(lang, sortOrder = now + 200),
            templates[2].toRoutine(lang, sortOrder = now + 100)
        )
    }

    fun parseColor(hex: String, fallback: Color = Color(0xFF6366F1)): Color {
        return try {
            val cleaned = hex.trim().removePrefix("#")
            val colorInt = cleaned.toLong(16)
            when (cleaned.length) {
                6 -> Color(0xFF000000 or colorInt)
                8 -> Color(colorInt)
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
