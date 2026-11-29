package com.logseq.bonsaiandroid

import android.content.Context

/** Window insets in dp, start and end in the layout direction. */
data class WindowInsetsDp(val top: Float, val start: Float, val bottom: Float, val end: Float)

object BonsaiAndroidNative {
    private val loaded: Boolean = runCatching {
        System.loadLibrary("bonsai_android_counter")
    }.isSuccess

    private external fun renderNative(demoId: String): String
    private external fun dispatchClickNative(demoId: String, eventId: Int)
    private external fun dispatchChangeNative(demoId: String, eventId: Int, text: String)
    private external fun setWindowInsetsNative(top: Float, start: Float, bottom: Float, end: Float)

    // What OCaml was last told: unchanged insets are not sent again.
    private var windowInsets: WindowInsetsDp? = null

    /** What Bonsai_native.window_insets returns, from the next render on. False when
     *  nothing was sent: no library, or the insets OCaml already has. */
    fun setWindowInsets(insets: WindowInsetsDp): Boolean {
        if (!loaded || insets == windowInsets) return false
        windowInsets = insets
        setWindowInsetsNative(insets.top, insets.start, insets.bottom, insets.end)
        return true
    }

    fun render(context: Context, demoId: String): String =
        if (loaded) {
            renderNative(demoId)
        } else {
            context.assets.open("bonsai_${demoId}.json")
                .bufferedReader()
                .use { it.readText() }
        }

    fun dispatchClick(demoId: String, eventId: Int) {
        if (loaded) dispatchClickNative(demoId, eventId)
    }

    fun dispatchChange(demoId: String, eventId: Int, text: String) {
        if (loaded) dispatchChangeNative(demoId, eventId, text)
    }

    val isNativeLoaded: Boolean = loaded
}
