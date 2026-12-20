@file:Suppress("unused")
package cv.nguoiquanli.nqlpatches.patches.soundcloud

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.*
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val APP_ROOT = "Lcom/soundcloud/android/"
private const val OPTIONS = "Lcv/nguoiquanli/nqlpatches/extension/soundcloud/PatchMenu;"
private const val VIEW_TYPE = "Landroid/view/View;"
private const val LIBRARY = "${APP_ROOT}features/library/"

private fun BytecodePatchContext.methodsOf(path: String) =
    mutableClassDefBy("$APP_ROOT$path;").methods

internal fun BytecodePatchContext.installSoundCloudOption(feature: String, keys: Set<String> = emptySet()) {
    val methods = mutableClassDefBy(OPTIONS).methods
    methods.single { it.name == "has$feature" }.addInstructions(0, "const/4 v0, 1\nreturn v0")
    if (keys.isNotEmpty()) {
        val csv = keys.filter { it.matches(Regex("[a-zA-Z0-9_]+")) }.joinToString(",")
        methods.single { it.name == "keys$feature" }.addInstructions(0, "const-string v0, \"$csv\"\nreturn-object v0")
    }
}

private fun MutableMethod.beforeReturn(op: Opcode, code: (Int) -> String) {
    val exits = instructions.toList().mapIndexedNotNull { index, ins ->
        if (ins.opcode == op) index to ((ins as? OneRegisterInstruction)?.registerA ?: 0) else null
    }
    require(exits.isNotEmpty()) { "No $op in $definingClass->$name" }
    exits.asReversed().forEach { (index, reg) -> addInstructions(index, code(reg)) }
}

private fun MutableMethod.guard(test: String) {
    val words = parameterTypes.sumOf { if (it.toString() in listOf("J", "D")) 2L else 1L }
    require(accessFlags and 8 != 0 && implementation!!.registerCount > words && returnType == "V")
    addInstructionsWithLabels(0, """
        $test
        move-result v0
        if-eqz v0, :show
        return-void
    """.trimIndent(), ExternalLabel("show", getInstruction(0)))
}

private fun BytecodePatchContext.screen(owner: String, hook: String) {
    methodsOf(owner).single {
        it.name == "onViewCreated" && it.parameterTypes.firstOrNull()?.toString() == VIEW_TYPE
    }.addInstructions(0, "invoke-static/range {p1 .. p1}, $OPTIONS->$hook($VIEW_TYPE)V")
}

private val soundCloudOptionsPage = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { manifest ->
            val activity = manifest.createElement("activity")
            activity.setAttribute("android:name", "cv.nguoiquanli.nqlpatches.extension.soundcloud.PatchMenu\$OptionsActivity")
            activity.setAttribute("android:exported", "false")
            activity.setAttribute("android:theme", "@android:style/Theme.Material.NoActionBar")
            manifest.getElementsByTagName("application").item(0).appendChild(activity)
        }
    }
}

val soundCloudMenuPatch = bytecodePatch(
    name = "Patch Menu",
    description = "Adds a separate group at the top of Settings for configuring installed SoundCloud patches.",
    default = true,
) {
    compatibleWith(soundcloud)
    category(INTERFACE)
    dependsOn(soundCloudExtension, soundCloudOptionsPage)
    execute {
        methodsOf("settings/main/SettingsFragment").single {
            it.name == "onCreateView" && it.returnType == VIEW_TYPE
        }.beforeReturn(Opcode.RETURN_OBJECT) { r ->
            "invoke-static/range {v$r .. v$r}, $OPTIONS->wrap($VIEW_TYPE)$VIEW_TYPE\nmove-result-object v$r"
        }
        for (bar in listOf("BottomTabBar", "BottomTabBarRestyle")) {
            val methods = runCatching { methodsOf("ui/components/navigations/$bar") }.getOrNull() ?: continue
            methods.filter { it.name == "<init>" }.forEach { method ->
                method.beforeReturn(Opcode.RETURN_VOID) {
                    "invoke-static/range {p0 .. p0}, $OPTIONS->bar($VIEW_TYPE)V"
                }
            }
        }
        methodsOf("ui/components/compose/actionlists/ActionListItemKt").filter {
            it.parameterTypes.firstOrNull()?.toString() == "Ljava/lang/String;" &&
                it.parameterTypes.any { p -> p.toString().endsWith("/Composer;") } && it.returnType == "V"
        }.forEach { it.guard("invoke-static/range {p0 .. p0}, $OPTIONS->hideRow(Ljava/lang/String;)Z") }
    }
}

val soundCloudThemePatch = bytecodePatch(
    name = "Theme",
    description = "Choose a dark surface color in Patch Menu, including AMOLED black or a custom hex color.",
    default = true,
) {
    compatibleWith(soundcloud)
    category(INTERFACE)
    dependsOn(soundCloudMenuPatch)
    execute {
        for (name in listOf("LargeTitleText", "HeaderTitleText", "MediumTitleText",
                "LargeTitleBar", "HeaderTitleBar")) {
            val titles = runCatching { methodsOf("ui/components/titlebars/$name") }.getOrNull() ?: continue
            titles.filter { it.name == "<init>" }.forEach { method ->
                method.beforeReturn(Opcode.RETURN_VOID) {
                    "invoke-static/range {p0 .. p0}, $OPTIONS->titleView($VIEW_TYPE)V"
                }
            }
        }
        runCatching { methodsOf("comments/compose/CommentsFragment") }.getOrNull()
            ?.filter { it.name == "onViewCreated" && it.parameterTypes.firstOrNull()?.toString() == VIEW_TYPE }
            ?.forEach { it.addInstructions(0, "invoke-static/range {p1 .. p1}, $OPTIONS->comments($VIEW_TYPE)V") }
        val surfaces = methodsOf("ui/components/compose/Colors").filter { m ->
            m.returnType == "J" && m.instructions.any {
                val field = ((it as? ReferenceInstruction)?.reference as? FieldReference)?.name.orEmpty()
                field.matches(Regex("dark_(mode_)?(surface|background|toolbar|header|sheet)(_[a-z0-9]+)*")) &&
                    !field.contains(Regex("text|icon|stroke|disabled|accent|inverse|overlay"))
            }
        }
        require(surfaces.isNotEmpty()) { "Cannot identify SoundCloud surface palette" }
        surfaces.forEach { m ->
            m.beforeReturn(Opcode.RETURN_WIDE) { r ->
                "invoke-static/range {v$r .. v${r + 1}}, $OPTIONS->surface(J)J\nmove-result-wide v$r"
            }
        }
        installSoundCloudOption("Theme")
    }
}

val soundCloudHomePatch = bytecodePatch(
    name = "Home title",
    description = "Set a custom Home toolbar title in Patch Menu or use the localized default.",
    default = true,
) {
    compatibleWith(soundcloud)
    category(INTERFACE)
    dependsOn(soundCloudMenuPatch)
    execute {
        screen("home/discovery/MainHomeFragment", "home")
        installSoundCloudOption("Home")
    }
}

val soundCloudKeyboardPatch = bytecodePatch(
    name = "Disable automatic search keyboard",
    description = "Prevents the keyboard from opening automatically on the Search tab. Tap the search field to type.",
    default = true,
) {
    compatibleWith(soundcloud)
    category(INTERFACE)
    dependsOn(soundCloudMenuPatch)
    execute {
        // Only intercept the toolbar state collector. A user tap still follows the native path.
        val collector = runCatching {
            methodsOf("search/SearchFragment\$subscribeToToolbarState\$1").single { it.name == "invokeSuspend" }
        }.getOrNull()
        val calls = collector?.instructions?.toList().orEmpty()
        val focus = calls.indexOfFirst {
            val ref = (it as? ReferenceInstruction)?.reference as? MethodReference
            ref?.name == "requestFocus" && ref.parameterTypes.isEmpty() && ref.definingClass == VIEW_TYPE
        }
        val show = calls.indexOfFirst {
            val ref = (it as? ReferenceInstruction)?.reference as? MethodReference
            ref != null && ref.definingClass.endsWith("/KeyboardHelper;") &&
                ref.parameterTypes.singleOrNull()?.toString() == VIEW_TYPE && ref.returnType == "V" &&
                runCatching {
                    mutableClassDefBy(ref.definingClass).methods.any { candidate ->
                        candidate.name == ref.name && candidate.implementation != null && candidate.instructions.any { ins ->
                            ((ins as? ReferenceInstruction)?.reference as? MethodReference)?.name == "showSoftInput"
                        }
                    }
                }.getOrDefault(false)
        }
        if (collector != null && focus >= 0 && show > focus &&
            calls[focus] is FiveRegisterInstruction && calls[show] is FiveRegisterInstruction &&
            calls[focus + 1].opcode != Opcode.MOVE_RESULT && calls[show].opcode == Opcode.INVOKE_VIRTUAL) {
            val input = (calls[show] as FiveRegisterInstruction).registerD
            val field = (calls[focus] as FiveRegisterInstruction).registerC
            collector.replaceInstruction(show, "invoke-static {v$input}, $OPTIONS->showKeyboard($VIEW_TYPE)V")
            collector.replaceInstruction(focus, "invoke-static {v$field}, $OPTIONS->focusSearch($VIEW_TYPE)V")
        } else {
            screen("search/SearchFragment", "search")
        }
        installSoundCloudOption("Keyboard")
    }
}

val soundCloudLibraryPatch = bytecodePatch(
    name = "Hide library items",
    description = "Choose which Library links and sections to hide in Patch Menu.",
    default = true,
) {
    compatibleWith(soundcloud)
    category(INTERFACE)
    dependsOn(soundCloudMenuPatch)
    execute {
        val keys = linkedSetOf<String>()
        classDefForEach { cls ->
            if (cls.type.startsWith("${LIBRARY}LibraryLinkItem") || cls.type == "${LIBRARY}LibraryHeaderItem;") {
                for (method in cls.methods) for (ins in method.implementation?.instructions ?: continue) {
                    val field = (ins as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                    if (field.name.startsWith("library_preview_") && !field.name.endsWith("_label")) keys.add(field.name)
                }
            }
        }
        val sections = mapOf(
            "playlistimport/PlaylistImportBannerMiniKt" to "Transfer",
            "playlistimport/PlaylistImportBannerKt" to "Transfer",
            "main/ui/LibraryPlayHistorySectionKt" to "History",
            "main/ui/LibraryRecentlyPlayedSectionKt" to "Recent",
        )
        for ((owner, key) in sections) {
            val methods = runCatching { methodsOf("features/library/$owner") }.getOrNull() ?: continue
            methods.filter { m -> m.returnType == "V" && m.parameterTypes.any { it.toString().endsWith("/Composer;") } }
                .forEach { it.guard("invoke-static {}, $OPTIONS->hide$key()Z") }
        }
        val legacy = runCatching { methodsOf("features/library/LibraryHeaderItem") }.getOrNull()
        legacy?.filter { it.name == "<init>" }?.forEach { m ->
            m.beforeReturn(Opcode.RETURN_VOID) {
                "invoke-static/range {p0 .. p0}, $OPTIONS->legacy($VIEW_TYPE)V"
            }
        }
        for ((owner, key) in mapOf("PlaylistImportMiniBannerRenderer" to "Transfer",
            "PlaylistImportRenderer" to "Transfer", "playhistory/PlayHistoryBucketRenderer" to "History")) {
            val methods = runCatching { methodsOf("features/library/$owner") }.getOrNull() ?: continue
            methods.filter { it.returnType.endsWith("/ScViewHolder;") }.forEach { m ->
                m.beforeReturn(Opcode.RETURN_OBJECT) { r ->
                    "invoke-static/range {v$r .. v$r}, $OPTIONS->legacy$key(Ljava/lang/Object;)V"
                }
            }
        }
        require(keys.isNotEmpty()) { "No SoundCloud library links found" }
        installSoundCloudOption("Library", keys)
    }
}

val soundCloudSettingsPatch = bytecodePatch(
    name = "Hide settings items",
    description = "Choose which rows to hide in SoundCloud Settings from Patch Menu.",
    default = true,
) {
    compatibleWith(soundcloud)
    category(INTERFACE)
    dependsOn(soundCloudMenuPatch)
    execute {
        val keys = linkedSetOf("more_subscription")
        methodsOf("settings/main/SettingsScreenKt").filter { it.implementation != null }.forEach { m ->
            for (ins in m.instructions) {
                val ref = (ins as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                if (ref.definingClass.endsWith("/R\$string;")) keys.add(ref.name)
            }
        }
        methodsOf("settings/main/components/SubscriptionRowKt").filter { m ->
            m.returnType == "V" && m.parameterTypes.any { it.toString().endsWith("/Composer;") }
        }.forEach { it.guard("invoke-static {}, $OPTIONS->hideSubscription()Z") }
        keys.removeAll(setOf("display_force_ad_testing", "force_ad_testing", "settings_dev_drawer"))
        installSoundCloudOption("Settings", keys)
    }
}

val soundCloudTabsPatch = bytecodePatch(
    name = "Hide navigation tabs",
    description = "Choose which bottom navigation items to hide in Patch Menu. Home remains accessible.",
    default = true,
) {
    compatibleWith(soundcloud)
    category(INTERFACE)
    dependsOn(soundCloudMenuPatch)
    execute {
        installSoundCloudOption("Tabs")
    }
}
