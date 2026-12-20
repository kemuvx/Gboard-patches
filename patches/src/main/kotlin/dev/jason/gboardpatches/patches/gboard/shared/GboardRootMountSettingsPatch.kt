package dev.jason.gboardpatches.patches.gboard.shared

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import dev.jason.gboardpatches.patches.shared.Constants.COMPATIBILITY_GBOARD

private const val RUNTIME = "Ldev/jason/gboardpatches/extension/settings/GboardRootMountSettings;"

internal val gboardRootMountSettingsPatch = bytecodePatch(
    description = "Allow the Patches settings screen to open when the stock manifest is registered."
) {
    compatibleWith(COMPATIBILITY_GBOARD)
    dependsOn(gboardPatchesExtensionCarrierPatch)

    execute {
        // Rewrite only the Patches preference's intent before the stock visitor resolves it.
        val visitor = findMutableMethodOrThrow(
            "Lrgf;", "d", "V",
            listOf("Landroidx/preference/PreferenceGroup;", "Landroidx/preference/Preference;")
        )
        val instructions = checkNotNull(visitor.implementation).instructions
        val intentRead = instructions.indices.single { index ->
            instructions[index].isFieldReference(
                "Landroidx/preference/Preference;->s:Landroid/content/Intent;"
            )
        }
        check(instructions[intentRead].isOpcode("IGET_OBJECT"))
        val intentRegister = (instructions[intentRead] as TwoRegisterInstruction).registerA
        check(intentRegister == 0 && visitor.implementation!!.registerCount == 7) {
            "Unexpected settings preference visitor register layout"
        }
        check(instructions.any {
            it.isMethodReference("Landroid/content/pm/PackageManager;->resolveActivity(Landroid/content/Intent;I)Landroid/content/pm/ResolveInfo;")
        })
        visitor.addInstructions(intentRead + 1, """
            invoke-static {p1, v0}, $RUNTIME->routeSettingsIntent(Landroid/content/Context;Landroid/content/Intent;)V
        """.trimIndent())

        // The private stock activity is registered even when the patched manifest is not.
        // Preserve the component factory's normal instantiation path for all other intents.
        val factory = findMutableMethodOrThrow(
            "Landroidx/core/app/CoreComponentFactory;", "instantiateActivity", "Landroid/app/Activity;",
            listOf("Ljava/lang/ClassLoader;", "Ljava/lang/String;", "Landroid/content/Intent;")
        )
        check(factory.implementation?.instructions?.firstOrNull()?.isMethodReference(
            "Landroid/app/AppComponentFactory;->instantiateActivity(Ljava/lang/ClassLoader;Ljava/lang/String;Landroid/content/Intent;)Landroid/app/Activity;"
        ) == true) { "Unexpected Gboard component factory" }
        factory.addInstructions(0, """
            invoke-static {p2, p3}, $RUNTIME->activityClass(Ljava/lang/String;Landroid/content/Intent;)Ljava/lang/String;
            move-result-object p2
        """.trimIndent())
    }
}
