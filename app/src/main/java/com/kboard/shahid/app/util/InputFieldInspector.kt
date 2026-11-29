package com.kboard.shahid.app.util

import android.text.InputType
import android.view.inputmethod.EditorInfo

enum class EnterActionType(val label: String) {
    ENTER("↵"),
    GO("Go"),
    SEARCH("Search"),
    SEND("Send"),
    NEXT("Next"),
    DONE("Done"),
    PREVIOUS("Prev")
}

object InputFieldInspector {

    fun isPasswordField(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return when (inputClass) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    fun isNumericOrPhoneField(info: EditorInfo?): Boolean {
        if (info == null) return false
        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        return inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE
    }

    fun requestsNoPersonalizedLearning(info: EditorInfo?): Boolean {
        if (info == null) return false
        return (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
    }

    fun resolveEnterAction(info: EditorInfo?): EnterActionType {
        if (info == null) return EnterActionType.ENTER
        val noEnterAction = (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (noEnterAction) return EnterActionType.ENTER
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> EnterActionType.GO
            EditorInfo.IME_ACTION_SEARCH -> EnterActionType.SEARCH
            EditorInfo.IME_ACTION_SEND -> EnterActionType.SEND
            EditorInfo.IME_ACTION_NEXT -> EnterActionType.NEXT
            EditorInfo.IME_ACTION_DONE -> EnterActionType.DONE
            EditorInfo.IME_ACTION_PREVIOUS -> EnterActionType.PREVIOUS
            else -> EnterActionType.ENTER
        }
    }

    fun supportsGifContent(info: EditorInfo?): Boolean {
        if (info == null) return false
        val mimes = androidx.core.view.inputmethod.EditorInfoCompat.getContentMimeTypes(info)
        return mimes.any { it.equals("image/gif", ignoreCase = true) || it == "image/*" || it == "*/*" }
    }
}
