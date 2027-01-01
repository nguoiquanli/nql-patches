// SPDX-License-Identifier: GPL-3.0-only
package cv.nguoiquanli.nqlpatches.patches.botslab

import app.morphe.patcher.patch.*
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import org.w3c.dom.Element

private val botslab = Compatibility(
    targets = listOf(AppTarget(version = "3.0.0")),
    name = "Botslab", packageName = "com.visualworld.cloudsmart",
    apkFileType = ApkFileType.XAPK, appIconColor = 0x247AFF,
    signatures = setOf("5b00565aef2c2eda7698488bb8f81db8fc7a8f9e85b604bbe9464f9574a64019"),
)

private const val EXT = "Lcv/nguoiquanli/nqlpatches/extension/botslab/Settings;"
private const val ASSETS = "assets/nql_botslab/"
private val runtime = bytecodePatch { extendWith("extensions/extension.mpe") }

private fun MutableMethod.canGuard(): Boolean {
    val args = parameterTypes.sumOf { if (it.toString() in setOf("J", "D")) 2L else 1L }.toInt()
    return (implementation?.registerCount ?: 0) > args + (if (accessFlags and 8 == 0) 1 else 0)
}

private fun guard(methods: List<MutableMethod>, key: String, stop: String) {
    if (methods.isEmpty()) return
    if (!methods.all { it.canGuard() }) {
        println("Botslab $key skipped: no safe local register")
        return
    }
    methods.forEach { method ->
        method.addInstructionsWithLabels(0, """
            const-string v0, "$key"
            invoke-static {v0}, $EXT->enabled(Ljava/lang/String;)Z
            move-result v0
            if-eqz v0, :original
            $stop
        """, ExternalLabel("original", method.getInstruction(0)))
    }
    resourceFile(ASSETS + key).writeText("gate")
}

private fun adGate(title: String, details: String, path: String) = bytecodePatch(
    name = title, description = details, default = true,
) {
    compatibleWith(botslab)
    category("Ads")
    dependsOn(runtime)
    execute {
        val type = "Lcom/qihoo/sdk/qhadsdk/$path;"
        var present = false
        classDefForEach { if (it.type == type) present = true }
        if (!present) return@execute
        val gates = mutableClassDefBy(type).methods.filter {
            it.name in setOf("isNeedShow", "decideShowBusiness") && it.returnType == "Z" &&
                it.parameterTypes.size in 2..3 && (it.implementation?.registerCount ?: 0) > 0
        }
        guard(gates, if (path.startsWith("feed/")) "INLINE" else "INTERSTITIAL", "const/4 v0, 0x0\nreturn v0")
    }
}

val splash = resourcePatch(
    name = "Disable Botslab splash ads",
    description = "Turn off the Botslab splash ad flag without skipping startup or onboarding.",
    default = true,
) {
    compatibleWith(botslab)
    category("Ads")
    execute {
        val file = get("assets/botslab_support_config.json")
        if (!file.isFile) return@execute
        val source = file.readText()
        val flag = Regex("""("supportSplashAd"\s*:\s*)(true|false)""")
        if (flag.findAll(source).count() != 1) return@execute
        file.writeText(flag.replace(source) { it.groupValues[1] + "false" })
    }
}

val inlineAds = adGate("Hide Botslab inline ads", "Suppress Qihoo native ad placements inside content.", "feed/QHNativeAd")
val interstitialAds = adGate("Hide Botslab interstitial ads", "Suppress Qihoo interstitial ads without changing rewarded video.", "interstitial/QHInterstitialAd")

val events = bytecodePatch(
    name = "Disable Botslab usage reporting",
    description = "Skip Qihoo page, usage, ad impression and app activity reports.",
    default = true,
) {
    compatibleWith(botslab)
    category("Privacy")
    dependsOn(runtime)
    execute {
        val owners = setOf("Lcom/qihoo/qdas/QDasManager;", "Lcom/qihoo/sdk/report/QHStatAgent;",
            "Lcom/qihoo/adsdk/report/QHStatAgent;")
        val names = setOf("onEvent", "onRealtimeEvent", "onThirdPartyAliveEvent", "onPageStart",
            "onPageEnd", "startAliveEvent", "innerStartAliveEvent", "onAdvertEvent", "onStatusEvent")
        val found = mutableSetOf<String>()
        classDefForEach { if (it.type in owners) found += it.type }
        val targets = found.flatMap { mutableClassDefBy(it).methods }.filter {
            it.name in names && it.returnType == "V" && it.implementation != null
        }
        guard(targets, "REPORTS", "return-void")
    }
}

private fun collection(title: String, details: String, key: String, value: String) = resourcePatch(
    name = title, description = details, default = true,
) {
    compatibleWith(botslab)
    category("Privacy")
    execute {
        document("AndroidManifest.xml").use { doc ->
            val app = doc.getElementsByTagName("application").item(0) as Element
            val items = app.getElementsByTagName("meta-data")
            val existing = (0 until items.length).map { items.item(it) as Element }.firstOrNull {
                it.parentNode == app && it.getAttribute("android:name") == key
            }
            val node = existing ?: doc.createElement("meta-data").also { app.appendChild(it) }
            node.setAttribute("android:name", key)
            node.removeAttribute("android:resource")
            node.setAttribute("android:value", value)
        }
    }
}
val analytics = collection("Disable Botslab Firebase Analytics", "Deactivate Firebase Analytics without disabling push notifications.", "firebase_analytics_collection_deactivated", "true")
val facebookEvents = collection("Disable Botslab Facebook app events", "Disable automatic Facebook SDK event logging.", "com.facebook.sdk.AutoLogAppEventsEnabled", "false")

// These builders live in the Dart AOT snapshot in the ABI split, not in Android views.
// Never fall back to an Android mask, forced accessibility or an older Home layout.
private const val SNAPSHOT = "lib/arm64-v8a/libapp.so"

// Dependencies execute once per patch run. Resolve before changing any shared
// windows. Keep separate APK workspaces independent when patching in parallel.
private val resolutions = java.util.concurrent.ConcurrentHashMap<java.io.File, Map<String, String>>()

private val discoverUi = resourcePatch {
    execute {
        val file = get(SNAPSHOT)
        val plan = BotslabUi.discover(file)
        if (plan.isEmpty()) throw PatchException("Unrecognized Botslab ARM64 Flutter snapshot. No UI builders found.")
        resolutions[file] = plan
    }
    finalize { resolutions.remove(get(SNAPSHOT)) }
}

private fun applyFeature(feature: String) {
    val file = resourceFile(SNAPSHOT)
    val plan = resolutions.getValue(file)
    val recipe = plan[feature]
    if (recipe == null || (feature in setOf("ORDERS", "OFFERS") && "ROW_LOOP" !in plan)) {
        println("Botslab $feature skipped: no unique compatible builder")
        return
    }
    if (recipe.isEmpty()) return // No such placement in this layout.
    BotslabUi.apply(file, recipe, feature)
    if (feature != "SETTINGS") resourceFile(ASSETS + feature).writeText(recipe)
}

// Keep Flutter assets intact. Each installed switch owns one reversible recipe,
// including grouped fields read from separate parts of the brand configuration.
private fun hide(title: String, details: String, group: String, key: String) =
    resourcePatch(name = title, description = details, default = true) {
        compatibleWith(botslab)
        category(group)
        dependsOn(discoverUi)
        execute { applyFeature(key) }
    }

val profileOrders = hide("Hide Botslab orders", "Remove My Orders from the classic profile.",
    "Sidebar", "my_order")
val profileAds = hide("Hide Botslab profile ads", "Hide the folded banner and advertising link on the profile page.",
    "Ads", "ad_fold_banner")
val reviews = hide("Disable Botslab review prompts", "Disable remote rating campaigns for Amazon and the online store.",
    "Ads", "app_amazon_config")
val aiLab = hide("Hide Botslab AI Lab tab", "Disable the AI Lab entry and its default tab in the brand configuration.",
    "Navigation", "hasAilab")
val feedback = hide("Hide Botslab feedback shortcut", "Hide the feedback shortcut at the top of Home.",
    "Toolbar", "home_feedback_button")
val multi = hide("Hide Botslab multi-view shortcut", "Disable multi-camera preview on Home.",
    "Toolbar", "home_multi_screen_preview")
val compact = hide("Hide Botslab compact view", "Disable the small device view on Home.",
    "Toolbar", "home_small_view")
val scene = hide("Hide Botslab add scene shortcut", "Remove the scene shortcut from the Home add menu.",
    "Toolbar", "home_add_scene")
val warranty = hide("Hide Botslab extended warranty", "Remove the extended warranty offer in camera settings.",
    "Promotions", "camera_device_abroad_insurance")
val aiServices = hide("Hide Botslab AI services", "Remove the AI skills service entry from the profile page.",
    "Promotions", "common_aiskills_service")

val deviceStore = hide("Hide Botslab device AI store",
    "Disable AI shop entries in local device capability profiles.", "Promotions", "AI_STORE")

private val singleTab = resourcePatch {
    dependsOn(discoverUi)
    execute { applyFeature("SINGLE_TAB") }
}

private val drawerRows = resourcePatch {
    dependsOn(discoverUi)
    execute { applyFeature("ROW_LOOP") }
}

private val restartComponent = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { doc ->
            val app = doc.getElementsByTagName("application").item(0) as Element
            val activity = doc.createElement("activity")
            activity.setAttribute("android:name", "cv.nguoiquanli.nqlpatches.extension.botslab.RestartActivity")
            activity.setAttribute("android:process", ":nql_restart")
            activity.setAttribute("android:exported", "false")
            activity.setAttribute("android:excludeFromRecents", "true")
            activity.setAttribute("android:taskAffinity", "cv.nguoiquanli.nqlpatches.botslab.restart")
            activity.setAttribute("android:theme", "@android:style/Theme.Translucent.NoTitleBar")
            app.appendChild(activity)
        }
    }
}

val botslabSettings = bytecodePatch(
    name = "Botslab patch settings",
    description = "Manage installed features at the top of Settings. Save to restart Botslab.",
    default = true,
) {
    compatibleWith(botslab)
    category("Interface")
    dependsOn(runtime, discoverUi, restartComponent)
    execute {
        if ("SETTINGS" !in resolutions.getValue(resourceFile(SNAPSHOT))) {
            println("Botslab settings skipped: unsupported Flutter settings layout")
            return@execute
        }
        val methods = mutableClassDefBy("Lio/flutter/embedding/engine/FlutterJNI;").methods
        val init = methods.singleOrNull {
            it.name == "init" && it.accessFlags and 8 == 0 && it.implementation != null &&
                it.parameterTypes.take(2).map { type -> type.toString() } == listOf("Landroid/content/Context;", "[Ljava/lang/String;")
        } ?: return@execute
        val message = methods.singleOrNull {
            it.name == "handlePlatformMessage" && it.accessFlags and 8 == 0 && it.implementation != null &&
                it.parameterTypes.take(2).map { type -> type.toString() } == listOf("Ljava/lang/String;", "Ljava/nio/ByteBuffer;")
        } ?: return@execute
        init.addInstructions(0, """
            invoke-static/range {p1 .. p2}, $EXT->prepare(Landroid/content/Context;[Ljava/lang/String;)[Ljava/lang/String;
            move-result-object p2
        """)
        message.addInstructions(0, """
            invoke-static/range {p1 .. p2}, $EXT->route(Ljava/lang/String;Ljava/nio/ByteBuffer;)Ljava/nio/ByteBuffer;
            move-result-object p2
        """)
        applyFeature("SETTINGS")
        resourceFile(ASSETS + "VI").writeText(resolutions.getValue(resourceFile(SNAPSHOT)).getValue("VI"))
    }
}

private fun nativeUi(title: String, details: String, group: String, feature: String) =
    resourcePatch(name = title, description = details, default = true) {
        compatibleWith(botslab)
        dependsOn(discoverUi)
        category(group)
        if (group == "Navigation") dependsOn(singleTab)
        if (feature == "ORDERS" || feature == "OFFERS") dependsOn(drawerRows)
        execute { applyFeature(feature) }
    }

val store = nativeUi("Hide Botslab store tab",
    "Remove the Store tab, including the overseas and web store variants.",
    "Navigation", "STORE")
val support = nativeUi("Hide Botslab Support button",
    "Remove Support from bottom navigation. Keep Help and Feedback in the drawer.",
    "Navigation", "SUPPORT")
val activityTab = nativeUi("Hide Botslab activity tab",
    "Remove the activity tab from bottom navigation. This hides access to the event feed.",
    "Navigation", "ACTIVITY")
val secureTab = nativeUi("Hide Botslab Secure+ tab",
    "Remove the Secure+ tab from bottom navigation.",
    "Navigation", "SECURE_TAB")
val intelligence = nativeUi("Hide Botslab cloud intelligence tab",
    "Remove the alternate Cloud Intelligence tab from bottom navigation.",
    "Navigation", "INTELLIGENCE")
val shield = nativeUi("Hide Botslab Secure+ shortcut",
    "Remove the promotional shield and its spacing from the Home toolbar.",
    "Toolbar", "SHIELD")
val inbox = nativeUi("Hide Botslab Message Center shortcut",
    "Remove the envelope from the Home toolbar without changing push notifications.",
    "Toolbar", "INBOX")
val offers = nativeUi("Hide Botslab drawer offers",
    "Omit Offers before building drawer rows. Collapse cards with no remaining rows.",
    "Sidebar", "OFFERS")
val drawerOrders = nativeUi("Hide Botslab drawer orders",
    "Omit My Orders before building drawer rows. Keep unrelated entries in the same card.",
    "Sidebar", "ORDERS")
val upgrade = nativeUi("Hide Botslab drawer upgrade",
    "Remove the Secure+ upgrade and cloud recording banners and their separators.",
    "Sidebar", "BANNERS")
val membership = nativeUi("Hide Botslab membership reminders",
    "Suppress purchase prompts and 1, 3 and 7 day renewal reminders without changing subscription status.",
    "Promotions", "REMINDERS")
val homeAds = nativeUi("Hide Botslab Home banners",
    "Skip both Home ad carousels and promotional cards under device groups.",
    "Ads", "HOME_ADS")
val homebase = nativeUi("Hide Botslab HomeBase cloud offers",
    "Remove the Secure+ backup promotion from HomeBase storage.",
    "Promotions", "HOMEBASE")
val camera = nativeUi("Hide Botslab camera cloud offers",
    "Hide recording list banners and the Get Secure+ shortcut where available. Keep My Secure+ and recordings.",
    "Promotions", "CAMERA")
val doorbell = nativeUi("Hide Botslab doorbell cloud offers",
    "Remove the advertising header from doorbell recordings while keeping the recording list.",
    "Promotions", "DOORBELL")
val liveAds = nativeUi("Hide Botslab live view banners",
    "Remove native and web advertising banners from camera live view and alarm lists.",
    "Ads", "LIVE_BANNERS")
val floating = nativeUi("Hide Botslab floating ads",
    "Remove floating promotions on camera and door lock screens.",
    "Ads", "FLOATING")
val recorder = nativeUi("Hide Botslab recorder ads",
    "Omit the floating ad layer on recorder screens while keeping playback controls.",
    "Ads", "RECORDER")
val profileBanners = nativeUi("Hide Botslab profile banners",
    "Remove image ads, guide banners and promotional links from the classic profile layout.",
    "Promotions", "PROFILE_BANNERS")

val liveOffer = nativeUi("Hide Botslab live Secure+ offers",
    "Remove the upgrade badge next to the camera tabs without hiding the tabs.", "Promotions", "LIVE_OFFER")
val deviceOffers = nativeUi("Hide Botslab camera subscription rows",
    "Remove Secure+ and cloud video activation rows from device settings.", "Promotions", "DEVICE_OFFERS")
val cameraTabs = nativeUi("Hide Botslab camera tab bar",
    "Hide the live and recording tab strip while retaining camera pages.", "Camera", "CAMERA_TABS")
val marketing = nativeUi("Disable Botslab marketing notifications",
    "Opt out of promotions and advertising during preference sync and hide both settings rows.", "Privacy", "MARKETING")

val themes = resourcePatch(
    name = "Botslab dark theme",
    description = "Choose the original appearance, pure black or dark gray in patch settings.",
    default = true,
) {
    compatibleWith(botslab)
    category("Interface")
    dependsOn(botslabSettings)
    execute {
        val plan = resolutions.getValue(get(SNAPSHOT))
        for (key in listOf("BLACK", "GRAY")) resourceFile(ASSETS + key).writeText(plan.getValue(key))
    }
}
