package com.example.domain.model

enum class SkinModelType(val label: String, val shortLabel: String, val bedrockGeometry: String) {
    CLASSIC("Wide (4px)", "Wide 4px", "geometry.humanoid.custom"),
    SLIM("Slim (3px)", "Slim 3px", "geometry.humanoid.customSlim")
}

enum class BodyPart(val displayName: String) {
    HEAD("Head"),
    BODY("Body"),
    RIGHT_ARM("R. Arm"),
    LEFT_ARM("L. Arm"),
    RIGHT_LEG("R. Leg"),
    LEFT_LEG("L. Leg")
}

enum class CubeFace(val displayName: String) {
    FRONT("Front"),
    BACK("Back"),
    LEFT("Left"),
    RIGHT("Right"),
    TOP("Top"),
    BOTTOM("Bottom")
}

enum class SkinLayer(val displayName: String) {
    BASE("Base"),
    OVERLAY("Outer")
}

enum class SkinCategory(val displayName: String, val fullTitle: String = displayName) {
    ALL("All", "All Skins"),
    FANTASY_MEDIEVAL("Fantasy & Myth", "Fantasy, Medieval & Mythical Hybrids"),
    AESTHETIC_COZY("Aesthetic & Cozy", "Aesthetic & Cozy Styles"),
    MINIMALIST_TECH("Minimalist & Tech", "Minimalist & Future-Tech"),
    ANIME_POP("Anime & Pop", "High-Detail Anime & Pop Culture"),
    RETRO_MOB("Retro & Mob", "Retro Nostalgia & Funny/Mob Skins"),
    CUSTOM("Custom", "Custom & Imported")
}

enum class SkinSource {
    CUSTOM,
    DOWNLOADED
}

data class SavedSkin(
    val id: String,
    val name: String,
    val fileName: String,
    val modelType: SkinModelType,
    val source: SkinSource,
    val category: SkinCategory = SkinCategory.CUSTOM,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class LibrarySkinItem(
    val id: String,
    val name: String,
    val author: String,
    val category: SkinCategory,
    val modelType: SkinModelType,
    val description: String,
    val downloadsCount: Int,
    val badge: String = "Featured",
    val assetPath: String? = null
)

data class ExportedPackFile(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isMcPack: Boolean
)

enum class EditorTool {
    PAINT,
    ERASE,
    FILL,
    EYEDROPPER
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class AppLanguage(val tag: String, val label: String) {
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    PORTUGUESE("pt", "Português")
}

enum class MinecraftVersionTrack(val label: String) {
    OFFICIAL("Official Release"),
    BETA("Beta / Preview")
}

data class MinecraftVersionInfo(
    val id: String,
    val versionName: String,
    val title: String,
    val track: MinecraftVersionTrack,
    val releaseYear: String,
    val notes: String
)

enum class PerformanceProfile(val label: String, val description: String) {
    LOW_END_LITE("Low-End Smooth", "Static 3D preview & minimal memory use for budget phones"),
    BALANCED("Balanced", "Smooth 3D animations at standard refresh rate"),
    HIGH_REFRESH("Max Display Hz", "Requests device's highest supported refresh rate (60–120+ Hz)")
}
