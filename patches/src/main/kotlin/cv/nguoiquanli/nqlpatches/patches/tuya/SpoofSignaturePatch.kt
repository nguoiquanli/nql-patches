/* Tuya Smart signature spoofing for personal research. */
package cv.nguoiquanli.nqlpatches.patches.tuya

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.classDefForEach
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import com.android.tools.smali.dexlib2.Opcode
import cv.nguoiquanli.nqlpatches.patches.tuya.shared.Constants.COMPATIBILITY_TUYA_SMART

private const val EXTENSION =
    "Lcv/nguoiquanli/nqlpatches/extension/universal/SignatureSpoof;"

/** Uses the same PackageInfo creator, cache and IPackageManager proxy as the source implementation. */
@Suppress("unused")
val spoofTuyaSignaturePatch = patch(
    name = "Spoof Tuya Smart signature",
    description = "Makes Tuya Smart see its original signing certificate after the patched APK is resigned.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_TUYA_SMART)
    category("Feature")
    extendWith("extensions/extension.mpe")

    execute {
        var hooked = 0
        classDefForEach { classDef ->
            if (classDef.type.startsWith("Lcv/nguoiquanli/nqlpatches/extension/")) return@classDefForEach
            val candidates = classDef.methods.filter {
                it.name == "attachBaseContext" && it.returnType == "V" &&
                    it.parameterTypes.map { type -> type.toString() } == listOf("Landroid/content/Context;")
            }
            if (candidates.isEmpty()) return@classDefForEach
            val mutable = mutableClassDefBy(classDef)
            candidates.forEach { original ->
                val method = mutable.methods.firstOrNull {
                    it.name == original.name && it.parameterTypes == original.parameterTypes
                } ?: return@forEach
                val returns = method.implementation?.instructions?.withIndex()
                    ?.filter { it.value.opcode == Opcode.RETURN_VOID }
                    ?.map { it.index } ?: return@forEach
                returns.reversed().forEach { index ->
                    method.addInstructions(
                        index,
                        "invoke-static { p1 }, $EXTENSION->install(Landroid/content/Context;)V",
                    )
                    hooked++
                }
            }
        }
        if (hooked == 0) {
            throw PatchException("Spoof Tuya Smart signature: no Application.attachBaseContext(Context) method was found")
        }
    }
}
