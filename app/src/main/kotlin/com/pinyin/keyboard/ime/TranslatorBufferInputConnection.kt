package com.pinyin.keyboard.ime

import android.view.inputmethod.InputConnectionWrapper

/**
 * In-memory InputConnection backing the inline Translator input box.
 * Lets all existing keyboard features (Spanish/English autocorrect, Pinyin tones,
 * Hanzi composition, next-word suggestions) operate seamlessly inside the translator
 * without touching the host app's InputConnection until the user inserts the translation.
 */
class TranslatorBufferInputConnection(
    private val onChanged: (committedAndComposingText: String) -> Unit,
) : InputConnectionWrapper(null, true) {

    private val committed = StringBuilder()
    private val composing = StringBuilder()
    private var batchDepth = 0

    val fullText: String
        get() = committed.toString() + composing.toString()

    fun clear() {
        committed.setLength(0)
        composing.setLength(0)
        notifyIfReady()
    }

    fun setText(text: String) {
        committed.setLength(0)
        composing.setLength(0)
        committed.append(text)
        notifyIfReady()
    }

    override fun beginBatchEdit(): Boolean {
        batchDepth++
        return true
    }

    override fun endBatchEdit(): Boolean {
        if (batchDepth > 0) batchDepth--
        notifyIfReady()
        return true
    }

    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence {
        val full = fullText
        if (n <= 0 || full.isEmpty()) return ""
        return if (full.length <= n) full else full.substring(full.length - n)
    }

    override fun getSelectedText(flags: Int): CharSequence? = null

    override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
        composing.setLength(0)
        if (!text.isNullOrEmpty()) {
            committed.append(text)
        }
        notifyIfReady()
        return true
    }

    override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
        composing.setLength(0)
        if (!text.isNullOrEmpty()) {
            composing.append(text)
        }
        notifyIfReady()
        return true
    }

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
        if (beforeLength <= 0) return true
        var toDelete = beforeLength
        if (composing.isNotEmpty()) {
            val delComp = minOf(toDelete, composing.length)
            composing.delete(composing.length - delComp, composing.length)
            toDelete -= delComp
        }
        if (toDelete > 0 && committed.isNotEmpty()) {
            val delComm = minOf(toDelete, committed.length)
            committed.delete(committed.length - delComm, committed.length)
        }
        notifyIfReady()
        return true
    }

    private fun notifyIfReady() {
        if (batchDepth == 0) {
            onChanged(fullText)
        }
    }
}
