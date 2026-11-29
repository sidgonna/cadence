package app.cadence.voice.engine

/**
 * Prose formatter used by Local STT outside password fields.
 * Password / OTP dictation uses [OnDeviceFormatGate] with [OnDeviceFormatMode.PASSWORD].
 */
object OnDeviceTextFormatter {
    fun format(rawInput: String): String =
        OnDeviceFormatGate.format(rawInput, OnDeviceFormatMode.PROSE)
}
