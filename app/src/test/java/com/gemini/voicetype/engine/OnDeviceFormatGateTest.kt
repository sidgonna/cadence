package com.gemini.voicetype.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class OnDeviceFormatGateTest {

    @Test
    fun passwordCapitalThenLower() {
        assertEquals(
            "Ab",
            OnDeviceFormatGate.format("capital a lowercase b", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordAllCapsThenNoCaps() {
        assertEquals(
            "FOObar",
            OnDeviceFormatGate.format("all caps foo no caps bar", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordDigitsDefault() {
        assertEquals(
            "123",
            OnDeviceFormatGate.format("one two three", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordTwentyThree() {
        assertEquals(
            "23",
            OnDeviceFormatGate.format("twenty three", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordNumberWordsKeptWithWordPrefix() {
        assertEquals(
            "one",
            OnDeviceFormatGate.format("word one", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordSymbolsAndDots() {
        assertEquals(
            "a@b.com",
            OnDeviceFormatGate.format("a at b dot com", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordUnderscoreDashHash() {
        assertEquals(
            "_-#",
            OnDeviceFormatGate.format("underscore dash hash", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordDoubleDigit() {
        assertEquals(
            "55",
            OnDeviceFormatGate.format("double five", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordNoTrailingPeriod() {
        assertEquals(
            "secret",
            OnDeviceFormatGate.format("secret", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordOhIsZero() {
        assertEquals(
            "10",
            OnDeviceFormatGate.format("one oh", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordSpaceCommand() {
        assertEquals(
            "ab c",
            OnDeviceFormatGate.format("a b space c", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun proseStillSentenceCaseAndPeriod() {
        assertEquals(
            "Hello world.",
            OnDeviceFormatGate.format("hello world", OnDeviceFormatMode.PROSE)
        )
    }

    @Test
    fun proseSpokenComma() {
        assertEquals(
            "Hello, world.",
            OnDeviceFormatGate.format("hello comma world", OnDeviceFormatMode.PROSE)
        )
    }

    @Test
    fun proseNumeralForcesDigits() {
        assertEquals(
            "Call 5.",
            OnDeviceFormatGate.format("call numeral five", OnDeviceFormatMode.PROSE)
        )
    }

    @Test
    fun passwordBansNewline() {
        assertEquals(
            "ab",
            OnDeviceFormatGate.format("a new line b", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordDeleteLastCharacter() {
        assertEquals(
            "ab",
            OnDeviceFormatGate.format("a b c delete", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordCapitalLetterName() {
        assertEquals(
            "C",
            OnDeviceFormatGate.format("capital see", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordCapitalOhIsLetter() {
        assertEquals(
            "O",
            OnDeviceFormatGate.format("capital oh", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordNoughtIsZero() {
        assertEquals(
            "10",
            OnDeviceFormatGate.format("one nought", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordDoubleUIsW() {
        assertEquals(
            "w",
            OnDeviceFormatGate.format("double u", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordNoPronounI() {
        assertEquals(
            "i",
            OnDeviceFormatGate.format("i", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordGroqSentenceWrapStillCommands() {
        assertEquals(
            "Ahelloworld",
            OnDeviceFormatGate.format("Capital A. Small hello World.", OnDeviceFormatMode.PASSWORD)
        )
    }

    @Test
    fun passwordSmallThenWords() {
        assertEquals(
            "secret",
            OnDeviceFormatGate.format("small Secret", OnDeviceFormatMode.PASSWORD)
        )
    }
}
