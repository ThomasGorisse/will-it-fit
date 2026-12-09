package com.gorisse.thomas.willitfit.ui

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the entire Android main source set, including XML, rather than a list of screens. */
class BrandActionGuardTest {
    @Test fun brandIsOwnedBySharedTokensAndPrimaryButtonOnly() {
        val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
        val remaining = exceptions.associateWith { it.count }.toMutableMap()
        val violations = mutableListOf<String>()
        main.walkTopDown().filter { it.extension in setOf("kt", "xml", "java") }.forEach { file ->
            val path = file.relativeTo(main).invariantSeparatorsPath
            if (path in sharedFiles) return@forEach
            val source = file.readText()
            val offsets = BrandActionGuard.violations(source, xml = file.extension == "xml")
            offsets.map { source.take(it).count { c -> c == '\n' } }.distinct().forEach { lineIndex ->
                val line = source.lines()[lineIndex].trim()
                val exception = exceptions.singleOrNull { it.path == path && it.statement == line }
                if (exception != null && remaining.getValue(exception) > 0) {
                    remaining[exception] = remaining.getValue(exception) - 1
                } else violations += "$path:${lineIndex + 1}: $line"
            }
        }
        // Exceptions cannot grow silently or survive the removal of the material/identity usage.
        remaining.filterValues { it != 0 }.forEach { (entry, count) ->
            violations += "Stale exception ($count): ${entry.path}: ${entry.statement}"
        }
        assertTrue("Direct brand role/colour or unshared button:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    @Test fun catchesBrandRolesColoursAliasesAndMaterialButtons() {
        listOf(
            "Text(color = MaterialTheme.colorScheme.primary)",
            "val ink = scheme.onPrimaryContainer",
            "val ink = StudioTheme.colors.accentOnBg",
            "val alias = WifPalette.Dark.accent\nText(color = alias)",
            "val ink = ArOverlay.OnAccent",
            "val ink = Palette2026.Vermilion",
            "val ink = colors.brand_wif",
            "val ink = colors.brandWif",
            "Icon(tint = scheme.tertiary)", // Historical alias of the brand.
            "val fill = Color(0xFFC2410C)",
            "val fill = Color(0xfffb923c)",
            "val fill = Color(0xFFC64220)",
            "val fill = Color(0xFFE5714F)",
            "val fill = Color.parseColor(\"#EA580C\")",
            "Button(onClick = {}) { Text(label) }",
            "OutlinedButton(onClick = {}) { Text(label) }",
            "FilledTonalButton(onClick = {}) { Text(label) }",
        ).forEach { assertTrue(it, BrandActionGuard.violations(it).isNotEmpty()) }
        assertTrue(BrandActionGuard.violations("<item android:color=\"#C64220\" />", xml = true).isNotEmpty())
    }

    @Test fun permitsNeutralRolesSemanticResultsSharedButtonsAndDocumentation() {
        listOf(
            "Text(color = colors.text)",
            "Text(color = scheme.onSurface)",
            "Icon(tint = colors.verdictColor(pass.fits, pass.isTight))",
            "StudioPrimaryButton(text = label, onClick = {}, overMedia = true)",
            "StudioSecondaryButton(text = label, onClick = {})",
            "// scheme.primary\nText(\"accent\") /* Color(0xFFC2410C) */",
        ).forEach { assertTrue(it, BrandActionGuard.violations(it).isEmpty()) }
    }

    private data class Exception(val path: String, val statement: String, val count: Int, val reason: String)
    private val sharedFiles = setOf(
        "java/com/gorisse/thomas/willitfit/ui/StudioTokens.kt",
        "java/com/gorisse/thomas/willitfit/ui/StudioComponents.kt",
    )

    // No action exception: primary actions always use StudioPrimaryButton.
    // These exact statements/counts preserve only product identity and scene materials (#G).
    private val exceptions = listOf(
        Exception("java/com/gorisse/thomas/willitfit/ui/HomeScreen.kt", "accent = FurnitureFabric,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/ui/PremiumScreen.kt", "accent = FurnitureFabric, palette = palette, modifier = sceneModifier, contentPadding = scenePadding,", 3,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/ui/PremiumScreen.kt", "else -> RoomScene(dims = dims, unit = unit, accent = FurnitureFabric, palette = palette,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/ui/DoorScreen.kt", "accent = FurnitureFabric, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,", 3,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/ui/DoorScreen.kt", "accent = planObject, palette = if (dark) RoomPalette.FitNight else RoomPalette.FitDay,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/ui/DoorScreen.kt", "accent = FurnitureFabric,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/HallScene.kt", "accent: Color,", 3,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/HallScene.kt", "drawHall(plan, verdict, labels, accent, palette, measurer, area, with(density) { 1.dp.toPx() })", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/HallScene.kt", "hallPlan(dims, hall, verdict), verdict, labels, accent, palette, measurer,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/HallScene.kt", "val fill = if (verdict.fits) accent else miss", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "var accent: Color by mutableStateOf(FurnitureFabric)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "var accentSoft: Color by mutableStateOf(FurnitureFabric)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "val FurnitureFabric = Color(0xFFA93C14)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "accent: Color,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "val soft = lerp(accent, Color.White, 0.04f)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "body = mat(accent, roughness = 0.85f),", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "look.accent = fabricColor", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "look.accentSoft = soft", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "look.body.setColor(look.accent.copy(alpha = a))", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "val accent = look.accent", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "val accentSoft = look.accentSoft", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "\"fabric\" -> mi.setColor(\"baseColorFactor\", accent)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/Furniture.kt", "\"fabric_soft\" -> mi.setColor(\"baseColorFactor\", accentSoft)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/StairsScene.kt", "accent: Color,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/StairsScene.kt", "val look = rememberFurnitureLook(if (verdict.fits) accent else FurnitureMiss, roomLit = true)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/LiftScene.kt", "accent: Color,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/LiftScene.kt", "val look = rememberFurnitureLook(if (verdict.fits) accent else FurnitureMiss, roomLit = true)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/DoorScene.kt", "accent: Color,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/DoorScene.kt", "val look = rememberFurnitureLook(accent, roomLit = true)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/BootScene.kt", "accent: Color,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/BootScene.kt", "val look = rememberFurnitureLook(if (verdict.fits) accent else FurnitureMiss, roomLit = true)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/RoomScene.kt", "accent: Color,", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("java/com/gorisse/thomas/willitfit/scene/RoomScene.kt", "val look = rememberFurnitureLook(accent, roomLit = true)", 1,
            "Existing 3D material or plan parameter; scene, baked cloth and thumbnails are outside this migration."),
        Exception("res/values/colors.xml", "<color name=\"ic_launcher_background\">#C64220</color>", 1,
            "Launcher/product identity, including the existing signature on exported photos."),
    )
}

private object BrandActionGuard {
    private val roles = Regex("""(?i)\b(?:primary\w*|onPrimary\w*|accent\w*|onAccent\w*|brand\w*(?:-\w+)*|vermilion|tertiary)\b""")
    private val colours = Regex("""(?i)(?:0x(?:FF)?|#)(?:C2410C|FB923C|EA580C|9A3412|FDA766|C64220|E5714F|A93C14)\b""")
    private val unsharedButtons = Regex("""\b(?:Button|OutlinedButton|FilledTonalButton)\s*\(""")
    private val commentsAndStrings = Regex("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\])*\"|//[^\\n]*|/\\*[\\s\\S]*?\\*/")

    fun violations(source: String, xml: Boolean = false): List<Int> {
        fun blank(value: String) = value.map { if (it == '\n') it else ' ' }.joinToString("")
        val code = if (xml) Regex("<!--[\\s\\S]*?-->").replace(source) { blank(it.value) } else {
            commentsAndStrings.replace(source) { match ->
                // A quoted CSS hex passed to parseColor is executable colour, not documentation.
                if (match.value.startsWith('"') && colours.containsMatchIn(match.value)) match.value else blank(match.value)
            }
        }
        return (roles.findAll(code) + colours.findAll(code) + unsharedButtons.findAll(code))
            .map { it.range.first }.distinct().sorted().toList()
    }
}
