package com.example.musikku.ui.theme

import androidx.compose.ui.graphics.Color

// ─── Electric Lime & Jet Black Modern Palette ─────────────────────────────────

// Primary Monochrome Glassmorphism Tokens
val MonoWhiteAccent = Color(0xFFF3F4F6)
val MonoSilver = Color(0xFFD1D5DB)
val MonoDimSilver = Color(0xFFA1A1AA)
val MonoOnAccent = Color(0xFF0A0B0D)
val MonoObsidian = Color(0xFF090A0D)
val MonoObsidianSurface = Color(0xFF111216)
val MonoObsidianCard = Color(0xFF16171B)
val MonoObsidianHigh = Color(0xFF1F2127)
val MonoObsidianPill = Color(0xFF191B20)
val MonoGlassSurface = Color(0x14FFFFFF)
val MonoGlassSurfaceActive = Color(0x26FFFFFF)
val MonoGlassPill = Color(0xD90D0E12)
val MonoGlassBorder = Color(0x24FFFFFF)
val MonoGlassActiveBorder = Color(0x99FFFFFF)

// Theme Accent Tokens (Monochrome Glassmorphism)
val ElectricLime = MonoWhiteAccent
val ElectricLimeBright = Color(0xFFFFFFFF)
val ElectricLimeDim = MonoSilver
val ElectricLimeContainer = MonoObsidianHigh
val OnElectricLime = MonoOnAccent

// Backwards-compatible aliases (mapped to clean monochrome glass)
val NeonEmerald = ElectricLime
val EmeraldSpotify = Color(0xFFE5E7EB)
val EmeraldMint = Color(0xFFFFFFFF)
val EmeraldDark = OnElectricLime
val EmeraldContainer = ElectricLimeContainer
val OnEmeraldContainer = ElectricLime

// Deep Obsidian Surfaces & Backgrounds
val JetBlack = MonoObsidian
val JetSurface = MonoObsidianSurface
val JetCard = MonoObsidianCard
val JetCardHigh = MonoObsidianHigh
val JetPill = MonoObsidianPill
val JetBorder = MonoGlassBorder

val AmoledBlack = JetBlack
val MidnightDark = JetSurface
val MidnightCard = JetCard
val MidnightCardHigh = JetCardHigh
val MidnightBorder = JetBorder

// Text & Accents (Dark Mode)
val TextWhite = Color(0xFFFFFFFF)
val TextMuted = Color(0xFF8E908E)
val TextSubtle = Color(0xFF5D605D)
val TextDisabled = Color(0xFF484B48)
val ErrorRed = Color(0xFFFF5252)
val FavoriteRed = Color(0xFFFF6B6B)

// Frosted Glass & Translucent Tokens (Monochrome Glassmorphism)
val MintGreen = Color(0xFFFFFFFF)
val GlassSurface = MonoGlassSurface // ~8% white for frosted cards
val GlassSurfaceDark = Color(0x12FFFFFF) // ~7% white
val GlassBorder = MonoGlassBorder // ~14% white border
val GlassBorderSubtle = Color(0x1AFFFFFF) // ~10% white border
val GlassEmeraldPill = MonoGlassPill // ~85% opacity obsidian glass pill
val GlassEmeraldActive = MonoGlassSurfaceActive // ~15% white frosted active background
val GlassActiveBorder = MonoGlassActiveBorder // ~60% white specular active border

// Light Theme Palette
val EmeraldLightPrimary = Color(0xFF4C7D08)
val EmeraldLightBg = Color(0xFFF7FAF5)
val EmeraldLightSurface = Color(0xFFFFFFFF)
val EmeraldLightSurfaceVariant = Color(0xFFE9EFE6)
val EmeraldLightCardHigh = Color(0xFFF1F6EE)
val EmeraldLightBorder = Color(0xFFD0DCD0)
val TextLightPrimary = Color(0xFF111409)
val TextLightSecondary = Color(0xFF555B51)