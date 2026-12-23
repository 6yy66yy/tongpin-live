package app.tongpin.live.data

/**
 * System components that briefly come to the foreground during normal phone
 * use (security center, search, file picker, permission dialogs, ...).
 * They are not meaningful "what is my partner doing" activity, so they are
 * neither reported nor shown in history.
 */
object SystemApps {
    private val ignoredPackages = setOf(
        // Launchers / system UI / input methods
        "com.android.systemui",
        "com.android.launcher",
        "com.android.launcher3",
        "com.miui.home",
        "com.google.android.inputmethod.latin",
        "com.sohu.inputmethod.sogou",
        "com.baidu.input",
        "com.iflytek.inputmethod",
        // Security / permission / installer components
        "com.miui.securitycenter",
        "com.lbe.security.miui",
        "com.miui.powerkeeper",
        "com.miui.cleanmaster",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.packageinstaller",
        // Search
        "com.android.quicksearchbox",
        "com.google.android.googlequicksearchbox",
        "com.miui.quicksearchbox",
        // Files / document picker
        "com.android.fileexplorer",
        "com.miui.fileexplorer",
        "com.android.documentsui",
        "com.google.android.documentsui",
        "com.android.externalstorage",
        // Settings and other system panels
        "com.android.settings",
        "com.miui.voiceassist",
        "com.xiaomi.xmsf",
        "com.miui.cloudservice",
        "com.miui.micloudsync",
        "com.android.providers.downloads.ui",
        "com.android.printspooler",
        "com.android.captiveportallogin",
        "com.google.android.captiveportallogin",
        // Honor MagicOS (and Huawei-era package names it inherited):
        // launcher, phone manager/security, search, files, installer,
        // permission manager, account/cloud, push, voice assistant, IME
        "com.hihonor.android.launcher",
        "com.huawei.android.launcher",
        "com.hihonor.systemmanager",
        "com.huawei.systemmanager",
        "com.hihonor.security",
        "com.hihonor.permissionmanager",
        "com.huawei.permissionmanager",
        "com.hihonor.packageinstaller",
        "com.huawei.packageinstaller",
        "com.hihonor.search",
        "com.huawei.search",
        "com.hihonor.aisearch",
        "com.hihonor.filemanager",
        "com.huawei.filemanager",
        "com.huawei.hidisk",
        "com.hihonor.voiceassist",
        "com.huawei.vassistant",
        "com.hihonor.inputmethod",
        "com.huawei.ime",
        "com.hihonor.id",
        "com.huawei.hwid",
        "com.hihonor.cloud",
        "com.huawei.hicloud",
        "com.hihonor.push",
        "com.huawei.android.pushagent",
        "com.hihonor.powergenie",
        "com.huawei.powergenie",
        "com.hihonor.mcs",
        "com.hihonor.intelligent"
    )

    fun isIgnoredSystemApp(packageName: String?): Boolean =
        packageName != null && packageName in ignoredPackages
}
