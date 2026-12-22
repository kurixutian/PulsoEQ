package com.kurixutian.pulso.data

/**
 * Pure Kotlin resolver for the Per-App + Per-Device profile matrix.
 * Priority: (packageName, deviceKey) > (packageName) > (deviceKey) > null (default).
 * Never resolves profiles for [HIMIG_EXCLUDED_PACKAGES].
 */
object ProfileResolutionPolicy {
    const val APP_PREFIX = "app:"
    const val DEVICE_SEP = "@"

    fun appDeviceKey(packageName: String, deviceKey: String): String =
        "$APP_PREFIX${packageName.trim()}$DEVICE_SEP${deviceKey.trim()}"

    fun appGlobalKey(packageName: String): String =
        "$APP_PREFIX${packageName.trim()}"

    fun resolve(
        packageName: String?,
        deviceKey: String,
        appProfiles: Map<String, EqDeviceProfile>,
        deviceProfiles: Map<String, EqDeviceProfile>,
        excludedPackages: Set<String> = HIMIG_EXCLUDED_PACKAGES
    ): EqDeviceProfile? {
        val pkg = packageName?.trim().orEmpty()
        if (pkg.isNotEmpty() && pkg in (excludedPackages + HIMIG_EXCLUDED_PACKAGES)) {
            return null
        }

        if (pkg.isNotEmpty()) {
            appProfiles[appDeviceKey(pkg, deviceKey)]?.let { return it }
            appProfiles[appGlobalKey(pkg)]?.let { return it }
        }
        return deviceProfiles[deviceKey]
    }
}
