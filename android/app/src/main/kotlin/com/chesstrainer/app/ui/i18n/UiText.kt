package com.chesstrainer.app.ui.i18n

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Locale-aware UI string wrapper so ViewModels, catalogs, and domain helpers never hold
 * hardcoded localized text or leak an Android Context.
 */
sealed interface UiText {
    data class DynamicString(val value: String) : UiText

    class StringResource(
        @param:StringRes val resId: Int,
        vararg val args: Any,
    ) : UiText {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is StringResource) return false
            return resId == other.resId && args.contentEquals(other.args)
        }

        override fun hashCode(): Int = 31 * resId + args.contentHashCode()
    }

    @Composable
    fun asString(): String = when (this) {
        is DynamicString -> value
        is StringResource -> {
            val resolvedArgs = args.map { arg ->
                when (arg) {
                    is UiText -> arg.asString()
                    else -> arg
                }
            }.toTypedArray()
            if (resolvedArgs.isEmpty()) stringResource(resId)
            else stringResource(resId, *resolvedArgs)
        }
    }

    fun asString(context: Context): String = when (this) {
        is DynamicString -> value
        is StringResource -> {
            val resolvedArgs = args.map { arg ->
                when (arg) {
                    is UiText -> arg.asString(context)
                    else -> arg
                }
            }.toTypedArray()
            if (resolvedArgs.isEmpty()) context.getString(resId)
            else context.getString(resId, *resolvedArgs)
        }
    }
}
