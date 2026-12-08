package com.vasmarfas.UniversalAmbientLight.common.util

/**
 * Плавное разгорание ленты после запуска подсветки и после темноты, например сна ТВ.
 *
 * ТВ при пробуждении сразу отдаёт картинку на полной яркости, а плавно разгорается только
 * подсветка экрана, которую захват не видит. Без разгорания лента вспыхивает раньше экрана.
 *
 * Разгорание начинается с первого непустого кадра, перед которым [darkGapMs] не было ни
 * одного непустого: шли только чёрные кадры или не было никаких. Сигнал о пробуждении ТВ
 * для этого не годится: система доставляет его с задержкой, и первые кадры с картинкой
 * часто приходят раньше. После [arm] разгорание начнётся с ближайшего непустого кадра.
 *
 * Яркость за [durationMs] растёт от нуля до полной по кривой t²: глаз воспринимает
 * яркость нелинейно, и при равномерном росте лента выглядела бы вспыхнувшей в первые же
 * доли секунды. Побочный эффект: после чёрной вставки в фильме длиннее [darkGapMs]
 * следующая сцена тоже мягко разгорается.
 *
 * Время передаётся снаружи, поэтому класс проверяется без Android и без часов. Взвод
 * приходит с главного потока, кадры — с потока захвата. Гонка между ними стоит в худшем
 * случае одного кадра без разгорания.
 *
 * Вне разгорания [apply] возвращает тот же массив без копий и выделений.
 */
class FadeIn(
    private val durationMs: Long = 1000L,
    private val darkGapMs: Long = 2000L,
    private val darkThreshold: Int = 8,
) {
    // Время последнего непустого кадра; -1 — следующий непустой кадр начнёт разгорание
    @Volatile
    private var mLastBrightMs = -1L

    // Начало разгорания; -1 — разгорания нет
    @Volatile
    private var mStartMs = -1L

    fun arm() {
        mStartMs = -1L
        mLastBrightMs = -1L
    }

    /** Кадр с текущей яркостью разгорания. Входной массив не меняется. */
    fun apply(rgb: ByteArray, nowMs: Long): ByteArray {
        if (!isDark(rgb)) {
            val last = mLastBrightMs
            if (last < 0 || nowMs - last >= darkGapMs) mStartMs = nowMs
            mLastBrightMs = nowMs
        }
        val start = mStartMs
        if (start < 0) return rgb
        val t = (nowMs - start).toFloat() / durationMs
        if (t >= 1f) {
            mStartMs = -1L
            return rgb
        }
        return scale(rgb, t.coerceAtLeast(0f).let { it * it })
    }

    private fun isDark(rgb: ByteArray): Boolean {
        for (b in rgb) {
            if ((b.toInt() and 0xFF) > darkThreshold) return false
        }
        return true
    }

    // Новый массив, а не правка входного: задержка вывода может ещё держать ссылку на кадр
    private fun scale(rgb: ByteArray, level: Float): ByteArray {
        val out = ByteArray(rgb.size)
        if (level <= 0f) return out
        for (i in rgb.indices) {
            out[i] = ((rgb[i].toInt() and 0xFF) * level + 0.5f).toInt().toByte()
        }
        return out
    }
}
