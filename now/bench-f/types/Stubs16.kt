@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.compose.ui.hapticfeedback
@JvmInline
value class HapticFeedbackType(internal val value: Int) {
    companion object {
        val Confirm = HapticFeedbackType(1)
        val GestureEnd = HapticFeedbackType(1)
        val GestureThresholdActivate = HapticFeedbackType(1)
        val LongPress = HapticFeedbackType(1)
        val Reject = HapticFeedbackType(1)
        val SegmentFrequentTick = HapticFeedbackType(1)
        val SegmentTick = HapticFeedbackType(1)
        val TextHandleMove = HapticFeedbackType(1)
        val ToggleOff = HapticFeedbackType(1)
        val ToggleOn = HapticFeedbackType(1)
        val VirtualKey = HapticFeedbackType(1)
    }
}
