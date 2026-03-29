package com.barath.gceshostel.ui.theme

import androidx.compose.ui.graphics.Color

// ─── Base Palette ─────────────────────────────────────────────────────────────

// Blue-Teal (Male theme)
val Blue40  = Color(0xFF0277BD)
val Blue80  = Color(0xFF81D4FA)

val Teal40  = Color(0xFF00695C)
val Teal80  = Color(0xFF80CBC4)

val Orange40 = Color(0xFFEF6C00)
val Orange80 = Color(0xFFFFCC80)

// Rose-Orchid (Female theme)
val Pink40  = Color(0xFFD81B60)
val Pink80  = Color(0xFFF48FB1)

val Purple40 = Color(0xFF8E24AA)

// Soft rose-mauve — female dark secondary content (harmonises with pink primary)
val Mauve80  = Color(0xFFE8AACC)

// Deep rose-mauve — female dark secondaryContainer (replaces clashing purple #4F378B)
val DarkMauve60 = Color(0xFF6B2D58)

val Yellow40 = Color(0xFFF9A825)
val Yellow80 = Color(0xFFFFCC80)

// ─── Gender-aware Semantic Roles ──────────────────────────────────────────────

val MaleLightPrimary   = Blue40
val MaleLightSecondary = Teal40
val MaleLightTertiary  = Orange40
val MaleDarkPrimary    = Blue80
val MaleDarkSecondary  = Teal80
val MaleDarkTertiary   = Orange80

val FemaleLightPrimary   = Color(0xFFF5357B)
val FemaleLightSecondary = Color(0xFFBC3FCA)   // Orchid purple — harmonises with pink primary
val FemaleLightTertiary  = Color(0xFFEF6C00)

val FemaleDarkPrimary   = Pink80
val FemaleDarkSecondary = Mauve80              // Soft rose-mauve — readable on dark backgrounds
val FemaleDarkTertiary  = Yellow80

val FemaleLightBackground = Color(0xFFFFF8FA)
val FemaleDarkBackground  = Color(0xFF180F14)  // Deep rose-black