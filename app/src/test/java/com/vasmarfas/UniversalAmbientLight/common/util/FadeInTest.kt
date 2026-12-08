package com.vasmarfas.UniversalAmbientLight.common.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FadeInTest {

    private fun frame(value: Int) = ByteArray(6) { value.toByte() }

    private fun ByteArray.first() = this[0].toInt() and 0xFF

    /** Доводит разгорание до конца, чтобы дальше проверять обычную работу. */
    private fun FadeIn.settled(nowMs: Long): FadeIn {
        apply(frame(200), nowMs)
        apply(frame(200), nowMs + 1000)
        return this
    }

    @Test
    fun `first bright frame starts the fade`() {
        val fadeIn = FadeIn()

        assertEquals(0, fadeIn.apply(frame(200), nowMs = 0).first())
        assertEquals(50, fadeIn.apply(frame(200), nowMs = 500).first())
    }

    @Test
    fun `brightness follows a square curve and is full after one second`() {
        val fadeIn = FadeIn()

        assertEquals(0, fadeIn.apply(frame(200), nowMs = 1000).first())
        assertEquals(50, fadeIn.apply(frame(200), nowMs = 1500).first())
        assertEquals(162, fadeIn.apply(frame(200), nowMs = 1900).first())

        val rgb = frame(200)
        assertSame(rgb, fadeIn.apply(rgb, nowMs = 2000))
        assertSame(rgb, fadeIn.apply(rgb, nowMs = 3000))
    }

    @Test
    fun `dark frames pass unchanged and do not start the fade`() {
        val fadeIn = FadeIn()
        val dark = frame(8)

        assertSame(dark, fadeIn.apply(dark, nowMs = 0))
        assertSame(dark, fadeIn.apply(dark, nowMs = 5000))

        // Отсчёт пошёл только с первого непустого кадра
        assertEquals(0, fadeIn.apply(frame(200), nowMs = 6000).first())
        assertEquals(50, fadeIn.apply(frame(200), nowMs = 6500).first())
    }

    @Test
    fun `two seconds of darkness start the fade again`() {
        val fadeIn = FadeIn().settled(nowMs = 0)
        // Сон ТВ: захват отдаёт только чёрные кадры
        fadeIn.apply(frame(0), nowMs = 1500)
        fadeIn.apply(frame(0), nowMs = 3000)

        assertEquals(0, fadeIn.apply(frame(200), nowMs = 3000).first())
        assertEquals(50, fadeIn.apply(frame(200), nowMs = 3500).first())
    }

    @Test
    fun `two seconds without frames start the fade again`() {
        val fadeIn = FadeIn().settled(nowMs = 0)

        assertEquals(0, fadeIn.apply(frame(200), nowMs = 3000).first())
    }

    @Test
    fun `short darkness does not interrupt the light`() {
        val fadeIn = FadeIn().settled(nowMs = 0)
        fadeIn.apply(frame(0), nowMs = 1500)
        val rgb = frame(200)

        assertSame(rgb, fadeIn.apply(rgb, nowMs = 2900))
    }

    @Test
    fun `fade does not modify the input frame`() {
        val fadeIn = FadeIn()
        fadeIn.apply(frame(200), nowMs = 0)
        val rgb = frame(200)

        fadeIn.apply(rgb, nowMs = 500)

        assertEquals(200, rgb.first())
    }

    @Test
    fun `arming during the light starts over from the next bright frame`() {
        val fadeIn = FadeIn().settled(nowMs = 0)

        fadeIn.arm()

        assertEquals(0, fadeIn.apply(frame(200), nowMs = 1100).first())
        assertEquals(50, fadeIn.apply(frame(200), nowMs = 1600).first())
    }
}
