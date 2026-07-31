package com.example.dedsec_playerhack.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.dedsec_playerhack.R

// Регистрируем шрифт pixellari.ttf из папки res/font/
val PixellariFont = FontFamily(
    Font(R.font.pixellari, FontWeight.Normal)
)

// Настраиваем стили текста с нашим шрифтом Pixellari
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = PixellariFont,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PixellariFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    titleLarge = TextStyle(
        fontFamily = PixellariFont,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PixellariFont,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PixellariFont,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp
    )
)