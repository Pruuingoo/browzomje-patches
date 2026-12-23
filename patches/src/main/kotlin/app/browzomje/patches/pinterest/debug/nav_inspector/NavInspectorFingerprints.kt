package app.browzomje.patches.pinterest.debug.nav_inspector

import app.morphe.patcher.Fingerprint

/** The authenticated main activity: same stable class and method the other hooks use. */
internal object NavInspectorMainCreateFingerprint : Fingerprint(
    definingClass = "Lcom/pinterest/activityLibrary/activity/task/activity/MainActivity;",
    name = "onCreate", returnType = "V", parameters = listOf("Landroid/os/Bundle;"),
)
