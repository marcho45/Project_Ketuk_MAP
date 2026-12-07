package com.chat.ketukprojectmap.ui.components

import androidx.annotation.DrawableRes
import com.chat.ketukprojectmap.R

/**
 * Mengembalikan drawable avatar lingkaran sesuai panggilan lansia ("Opa" vs "Oma").
 */
@DrawableRes
fun elderAvatarDrawable(callName: String): Int {
    return if (callName.trim().equals("Opa", ignoreCase = true)) {
        R.drawable.opa_avatar
    } else {
        R.drawable.oma_avatar
    }
}

/**
 * Mengembalikan drawable ilustrasi Mode Pasif sesuai panggilan lansia ("Opa" vs "Oma").
 */
@DrawableRes
fun elderPassiveDrawable(callName: String): Int {
    return if (callName.trim().equals("Opa", ignoreCase = true)) {
        R.drawable.opa_passive
    } else {
        R.drawable.oma_ungu
    }
}
