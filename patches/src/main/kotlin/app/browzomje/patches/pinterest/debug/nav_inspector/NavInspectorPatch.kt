package app.browzomje.patches.pinterest.debug.nav_inspector

import app.browzomje.patches.shared.PatchLog
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch

private const val PATCH_NAME = "Inspect bottom bar (debug)"
private const val EXTENSION = "Lapp/browzomje/extension/pinterest/NavInspector;"

/**
 * Debug only. Six seconds after the main screen opens, copies the structure of the bottom of the
 * screen to the clipboard so the floating navigation bar can be identified. Leave it off in
 * normal builds.
 */
@Suppress("unused")
val navInspectorPatch = bytecodePatch(
    name = PATCH_NAME,
    description = "Debug aid. Copies the structure of the bottom navigation bar to the clipboard a few seconds after launch. Leave off for normal use.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "Pinterest",
            packageName = "com.pinterest",
            apkFileType = ApkFileType.APK,
            targets = listOf(
                AppTarget(version = "14.39.0"), AppTarget(version = "14.43.0"), AppTarget(version = "14.44.0"),
                AppTarget(version = "14.45.0"), AppTarget(version = "14.46.0"), AppTarget(version = "14.47.0"),
            ),
        )
    )
    extendWith("extensions/extension.mpe")

    execute {
        val create = NavInspectorMainCreateFingerprint.method
        create.addInstructions(
            0,
            "invoke-static/range {p0 .. p1}, $EXTENSION->onMainCreate(Ljava/lang/Object;Ljava/lang/Object;)V",
        )
        PatchLog.hooked(PATCH_NAME, create, "copies the bottom bar structure to the clipboard after launch")
    }
}
