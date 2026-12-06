package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Official YOU DVD Brand Palette — Vibrant Purple, Neon Magenta, Electric Blue, Cyan, Silver White, Deep Black
val BrandVibrantPurple = Color(0xFF8B2CFF)
val BrandVibrantPurpleDeep = Color(0xFF6B14DC)
val BrandNeonMagenta = Color(0xFFE024FF)
val BrandNeonMagentaDeep = Color(0xFFB312D1)
val BrandElectricBlue = Color(0xFF2563FF)
val BrandNeonCyan = Color(0xFF00E5FF)
val BrandCyanAccessible = Color(0xFF007D9E)
val BrandSilverWhite = Color(0xFFF2F5FF)
val BrandSilverMuted = Color(0xFFA6B0CE)
val BrandDeepBlack = Color(0xFF05050A)
val BrandDangerRed = Color(0xFFFF3B5C)

// Semantic tokens mapped to the official YOU DVD palette (preserving exported names across screens)
val TuboxCrimson = BrandVibrantPurple // Primary brand accent (Buttons, Subscribe, Upload, CTAs)
val TuboxCrimsonDark = BrandVibrantPurpleDeep
val TuboxCrimsonContainerDark = Color(0xFF2D1254)
val TuboxCrimsonContainerLight = Color(0xFFEDE0FF)

val TuboxViolet = BrandNeonMagenta // Secondary neon brand highlight (Shorts, Accents, Badges)
val TuboxVioletContainerDark = Color(0xFF3E0B4F)
val TuboxVioletContainerLight = Color(0xFFFBE2FF)

val TuboxAmber = BrandCyanAccessible // Accessible Electric Cyan (passes contrast on both light cards & dark surfaces)
val TuboxAmberContainerDark = Color(0xFF002E3D)
val TuboxAmberContainerLight = Color(0xFFD8F7FF)

val TuboxEmerald = Color(0xFF00D68F)
val TuboxLiveCyan = BrandCyanAccessible

// Dark Surfaces (Deep Black & Cosmic Obsidian)
val ObsidianBg = BrandDeepBlack
val ObsidianSurface = Color(0xFF0B0B14)
val ObsidianSurfaceHigh = Color(0xFF131324)
val ObsidianSurfaceHighest = Color(0xFF1C1C34)
val ObsidianOutline = Color(0xFF313158)
val ObsidianTextPrimary = BrandSilverWhite
val ObsidianTextSecondary = BrandSilverMuted

// Light Surfaces (Crisp Silver-White App Canvas)
val AlabasterBg = Color(0xFFF8F9FE)
val AlabasterSurface = Color(0xFFFFFFFF)
val AlabasterSurfaceHigh = Color(0xFFEEF0FA)
val AlabasterOutline = Color(0xFFCBCFE6)
val AlabasterTextPrimary = Color(0xFF090912)
val AlabasterTextSecondary = Color(0xFF494E6B)
