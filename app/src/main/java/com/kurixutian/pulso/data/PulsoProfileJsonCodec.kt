package com.kurixutian.pulso.data

import com.kurixutian.pulso.engine.math.AudioPipelineMode
import com.kurixutian.pulso.engine.math.DEFAULT_LIMITER_RATIO
import com.kurixutian.pulso.engine.math.DEFAULT_LIMITER_THRESHOLD_DB
import com.kurixutian.pulso.engine.math.MAX_FREQ_HZ
import com.kurixutian.pulso.engine.math.MAX_GEQ_GAIN_DB
import com.kurixutian.pulso.engine.math.MAX_PEQ_BANDS
import com.kurixutian.pulso.engine.math.MAX_PEQ_GAIN_DB
import com.kurixutian.pulso.engine.math.MAX_PREAMP_DB
import com.kurixutian.pulso.engine.math.MAX_Q
import com.kurixutian.pulso.engine.math.MBC_BAND_COUNT
import com.kurixutian.pulso.engine.math.MIN_FREQ_HZ
import com.kurixutian.pulso.engine.math.MIN_GEQ_GAIN_DB
import com.kurixutian.pulso.engine.math.MIN_PEQ_GAIN_DB
import com.kurixutian.pulso.engine.math.MIN_PREAMP_DB
import com.kurixutian.pulso.engine.math.MIN_Q
import com.kurixutian.pulso.engine.math.MbcBandConfig
import com.kurixutian.pulso.engine.math.MbcConfig
import com.kurixutian.pulso.engine.math.PeqBand
import com.kurixutian.pulso.engine.math.PeqFilterType
import com.kurixutian.pulso.engine.math.defaultMbcBands
import com.kurixutian.pulso.engine.math.defaultPeqBands
import com.kurixutian.pulso.engine.math.normalizeGeqBandCount
import com.kurixutian.pulso.engine.pcm.ReverbConfig

data class PulsoPresetBundle(
    val schemaVersion: Int = PRESET_SCHEMA_VERSION,
    val profiles: Map<String, EqDeviceProfile> = emptyMap(),
    val customPresets: Map<String, EqDeviceProfile> = emptyMap()
)

/**
 * Pure-Kotlin JSON codec supporting standalone Pulso bundles (`schemaVersion = 1`),
 * raw Himig `eq_device_profiles_v1` maps, and Himig full backup envelopes.
 * Preserves 1:1 Himig spatial/reverb parameters cleanly.
 */
object PulsoProfileJsonCodec {
    private const val HIMIG_KEY_DEVICE_PROFILES = "eq_device_profiles_v1"

    fun encodeBundle(bundle: PulsoPresetBundle): String {
        val root = linkedMapOf<String, Any?>(
            "schemaVersion" to bundle.schemaVersion,
            "profiles" to bundle.profiles.mapValues { (_, p) -> profileToMap(p) },
            "customPresets" to bundle.customPresets.mapValues { (_, p) -> profileToMap(p) }
        )
        return SimpleJson.stringify(root)
    }

    fun encodeProfilesMap(profiles: Map<String, EqDeviceProfile>): String =
        SimpleJson.stringify(profiles.mapValues { (_, p) -> profileToMap(p) })

    fun encodeProfile(profile: EqDeviceProfile): String =
        SimpleJson.stringify(profileToMap(profile))

    fun decodeProfile(rawJson: String): EqDeviceProfile? =
        SimpleJson.parseObject(rawJson)?.let(::mapToProfile)

    fun decodeProfilesMap(rawJson: String): Map<String, EqDeviceProfile> =
        SimpleJson.parseObject(rawJson)?.let(::parseProfilesObject).orEmpty()

    fun decodeBundleOrHimig(rawJson: String): Result<PulsoPresetBundle> {
        val root = SimpleJson.parseObject(rawJson)
            ?: return Result.failure(IllegalArgumentException("Invalid JSON profile data."))

        if (root.containsKey("schemaVersion") && (root.containsKey("profiles") || root.containsKey("customPresets"))) {
            val schema = (root["schemaVersion"] as? Number)?.toInt() ?: PRESET_SCHEMA_VERSION
            return Result.success(
                PulsoPresetBundle(
                    schemaVersion = schema,
                    profiles = asMap(root["profiles"])?.let(::parseProfilesObject).orEmpty(),
                    customPresets = asMap(root["customPresets"])?.let(::parseProfilesObject).orEmpty()
                )
            )
        }

        val envelopeEntry = asMap(root[HIMIG_KEY_DEVICE_PROFILES])
        if (envelopeEntry != null && envelopeEntry["t"] == "s") {
            val innerRaw = envelopeEntry["v"] as? String
                ?: return Result.failure(IllegalArgumentException("Empty Himig device profiles entry."))
            val innerObj = SimpleJson.parseObject(innerRaw)
                ?: return Result.failure(IllegalArgumentException("Malformed Himig device profiles JSON."))
            val parsed = parseProfilesObject(innerObj)
            return if (parsed.isNotEmpty()) {
                Result.success(PulsoPresetBundle(schemaVersion = PRESET_SCHEMA_VERSION, profiles = parsed))
            } else {
                Result.failure(IllegalArgumentException("No valid profiles found inside Himig backup."))
            }
        }

        val rawProfiles = parseProfilesObject(root)
        return if (rawProfiles.isNotEmpty()) {
            Result.success(PulsoPresetBundle(schemaVersion = PRESET_SCHEMA_VERSION, profiles = rawProfiles))
        } else {
            Result.failure(IllegalArgumentException("No recognizable Pulso or Himig EQ profiles found."))
        }
    }

    private fun parseProfilesObject(obj: Map<String, Any?>): Map<String, EqDeviceProfile> {
        val result = linkedMapOf<String, EqDeviceProfile>()
        obj.forEach { (key, value) ->
            if (key.isBlank()) return@forEach
            asMap(value)?.let { result[key] = mapToProfile(it) }
        }
        return result
    }

    internal fun profileToMap(p: EqDeviceProfile): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        if (p.label.isNotBlank()) map["label"] = p.label
        map["eqEnabled"] = p.eqEnabled
        map["peqMode"] = p.peqMode
        val safeBands = normalizeGeqBandCount(p.bandCount)
        val slotCount = if (safeBands == 15 || safeBands == 31) safeBands else 10
        map["bandCount"] = safeBands
        map["preampDb"] = p.preampDb.coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB).toDouble()
        map["bandLevels"] = encodeBandLevels(p.bandLevels, slotCount)
        map["peqBands"] = encodePeqBands(p.peqBands)
        map["preset"] = p.preset.ifBlank { "Flat" }
        map["toneEnabled"] = p.toneEnabled
        map["bassBoostPercent"] = p.bassBoostPercent.coerceIn(0, 100)
        map["bassBoostFreqHz"] = p.bassBoostFreqHz.coerceIn(40, 250)
        map["trebleBoostPercent"] = p.trebleBoostPercent.coerceIn(0, 100)
        map["limiterEnabled"] = p.limiterEnabled
        map["limiterThresholdDb"] = p.limiterThresholdDb.coerceIn(-24f, 0f).toDouble()
        map["limiterRatio"] = p.limiterRatio.coerceIn(1.0f, 20.0f).toDouble()
        map["balance"] = p.balance.coerceIn(-1f, 1f).toDouble()
        map["pipelineMode"] = p.pipelineMode.name
        map["peqResolutionBands"] = if (p.peqResolutionBands == 64) 64 else 31
        map["mbc"] = encodeMbc(p.mbc)
        map["channelSplitEnabled"] = p.channelSplitEnabled
        p.rightBandLevels?.let { map["rightBandLevels"] = encodeBandLevels(it, slotCount) }
        p.rightPeqBands?.let { map["rightPeqBands"] = encodePeqBands(it) }
        map["stereoExpandPercent"] = p.stereoExpandPercent.coerceIn(0, 100)
        map["crossfeedEnabled"] = p.crossfeedEnabled
        map["crossfeedStrengthPercent"] = p.crossfeedStrengthPercent.coerceIn(10, 100)
        map["monoDownmix"] = p.monoDownmix
        map["reverbConfig"] = encodeReverb(p.reverbConfig)
        map["autoHeadroomEnabled"] = p.autoHeadroomEnabled
        map["isoLoudnessEnabled"] = p.isoLoudnessEnabled
        map["isoLoudnessRefPercent"] = p.isoLoudnessRefPercent.coerceIn(50, 100)
        map["isoLoudnessStrengthPercent"] = p.isoLoudnessStrengthPercent.coerceIn(0, 100)
        return map
    }

    private fun encodeReverb(rev: ReverbConfig): Map<String, Any?> {
        val c = rev.clamped()
        return linkedMapOf(
            "enabled" to c.enabled,
            "preset" to c.preset,
            "mix" to c.mix.toDouble(),
            "size" to c.size.toDouble(),
            "damp" to c.damp.toDouble(),
            "preDelay" to c.preDelay.toDouble(),
            "preDelayMix" to c.preDelayMix.toDouble(),
            "filter" to c.filter.toDouble(),
            "fade" to c.fade.toDouble()
        )
    }

    private fun encodeBandLevels(levels: List<Float>, slotCount: Int = 10): List<Double> =
        List(slotCount) { idx -> (levels.getOrNull(idx) ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB).toDouble() }

    private fun encodePeqBands(bands: List<PeqBand>): List<Map<String, Any?>> =
        bands.take(MAX_PEQ_BANDS).map { b ->
            linkedMapOf(
                "enabled" to b.enabled,
                "type" to b.type.name,
                "freq" to b.frequencyHz.coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ).toDouble(),
                "gain" to b.gainDb.coerceIn(MIN_PEQ_GAIN_DB, MAX_PEQ_GAIN_DB).toDouble(),
                "q" to b.q.coerceIn(MIN_Q, MAX_Q).toDouble()
            )
        }

    private fun encodeMbc(mbc: MbcConfig): Map<String, Any?> {
        val norm = mbc.normalized()
        return linkedMapOf(
            "enabled" to norm.enabled,
            "bands" to norm.bands.map { b ->
                linkedMapOf(
                    "enabled" to b.enabled,
                    "cutoffHz" to b.cutoffFrequencyHz.toDouble(),
                    "attackMs" to b.attackTimeMs.toDouble(),
                    "releaseMs" to b.releaseTimeMs.toDouble(),
                    "ratio" to b.ratio.toDouble(),
                    "thresholdDb" to b.thresholdDb.toDouble(),
                    "kneeDb" to b.kneeWidthDb.toDouble(),
                    "noiseGateDb" to b.noiseGateThresholdDb.toDouble(),
                    "expanderRatio" to b.expanderRatio.toDouble(),
                    "preGainDb" to b.preGainDb.toDouble(),
                    "postGainDb" to b.postGainDb.toDouble()
                )
            }
        )
    }

    internal fun mapToProfile(m: Map<String, Any?>): EqDeviceProfile {
        val safeBands = normalizeGeqBandCount((m["bandCount"] as? Number)?.toInt() ?: 10)
        val slotCount = if (safeBands == 15 || safeBands == 31) safeBands else 10
        val bandLevels = decodeBandLevels(m["bandLevels"], slotCount) ?: List(slotCount) { 0f }
        val peqBands = decodePeqBands(m["peqBands"]) ?: defaultPeqBands()
        val pipelineMode = (m["pipelineMode"] as? String)
            ?.let { runCatching { AudioPipelineMode.valueOf(it) }.getOrNull() }
            ?: AudioPipelineMode.CONTROLLED

        return EqDeviceProfile(
            label = (m["label"] as? String).orEmpty(),
            eqEnabled = m["eqEnabled"] as? Boolean ?: false,
            peqMode = m["peqMode"] as? Boolean ?: false,
            bandCount = safeBands,
            preampDb = ((m["preampDb"] as? Number)?.toFloat() ?: 0f).coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB),
            bandLevels = bandLevels,
            peqBands = peqBands,
            preset = (m["preset"] as? String)?.takeIf { it.isNotBlank() } ?: "Flat",
            toneEnabled = m["toneEnabled"] as? Boolean ?: false,
            bassBoostPercent = ((m["bassBoostPercent"] as? Number)?.toInt() ?: 0).coerceIn(0, 100),
            bassBoostFreqHz = ((m["bassBoostFreqHz"] as? Number)?.toInt() ?: 100).coerceIn(40, 250),
            trebleBoostPercent = ((m["trebleBoostPercent"] as? Number)?.toInt() ?: 0).coerceIn(0, 100),
            limiterEnabled = m["limiterEnabled"] as? Boolean ?: true,
            limiterThresholdDb = ((m["limiterThresholdDb"] as? Number)?.toFloat() ?: DEFAULT_LIMITER_THRESHOLD_DB)
                .coerceIn(-24f, 0f),
            limiterRatio = ((m["limiterRatio"] as? Number)?.toFloat() ?: DEFAULT_LIMITER_RATIO)
                .coerceIn(1.0f, 20.0f),
            balance = ((m["balance"] as? Number)?.toFloat() ?: 0f).coerceIn(-1f, 1f),
            pipelineMode = pipelineMode,
            peqResolutionBands = ((m["peqResolutionBands"] as? Number)?.toInt() ?: 31).let { if (it == 64) 64 else 31 },
            mbc = decodeMbc(asMap(m["mbc"])),
            channelSplitEnabled = m["channelSplitEnabled"] as? Boolean ?: false,
            rightBandLevels = decodeBandLevels(m["rightBandLevels"], slotCount),
            rightPeqBands = decodePeqBands(m["rightPeqBands"]),
            stereoExpandPercent = ((m["stereoExpandPercent"] as? Number)?.toInt() ?: 0).coerceIn(0, 100),
            crossfeedEnabled = m["crossfeedEnabled"] as? Boolean ?: false,
            crossfeedStrengthPercent = ((m["crossfeedStrengthPercent"] as? Number)?.toInt() ?: 50).coerceIn(10, 100),
            monoDownmix = m["monoDownmix"] as? Boolean ?: false,
            reverbConfig = decodeReverb(asMap(m["reverbConfig"])),
            autoHeadroomEnabled = m["autoHeadroomEnabled"] as? Boolean ?: true,
            isoLoudnessEnabled = m["isoLoudnessEnabled"] as? Boolean ?: false,
            isoLoudnessRefPercent = ((m["isoLoudnessRefPercent"] as? Number)?.toInt() ?: 80).coerceIn(50, 100),
            isoLoudnessStrengthPercent = ((m["isoLoudnessStrengthPercent"] as? Number)?.toInt() ?: 60).coerceIn(0, 100)
        )
    }

    private fun decodeReverb(map: Map<String, Any?>?): ReverbConfig {
        if (map == null) return ReverbConfig()
        val def = ReverbConfig()
        return ReverbConfig(
            enabled = map["enabled"] as? Boolean ?: def.enabled,
            preset = (map["preset"] as? String)?.takeIf { it.isNotBlank() } ?: def.preset,
            mix = (map["mix"] as? Number)?.toFloat() ?: def.mix,
            size = (map["size"] as? Number)?.toFloat() ?: def.size,
            damp = (map["damp"] as? Number)?.toFloat() ?: def.damp,
            preDelay = (map["preDelay"] as? Number)?.toFloat() ?: def.preDelay,
            preDelayMix = (map["preDelayMix"] as? Number)?.toFloat() ?: def.preDelayMix,
            filter = (map["filter"] as? Number)?.toFloat() ?: def.filter,
            fade = (map["fade"] as? Number)?.toFloat() ?: def.fade
        ).clamped()
    }

    private fun decodeBandLevels(raw: Any?, slotCount: Int = 10): List<Float>? {
        val list = raw as? List<*> ?: return null
        return List(slotCount) { idx ->
            ((list.getOrNull(idx) as? Number)?.toFloat() ?: 0f).coerceIn(MIN_GEQ_GAIN_DB, MAX_GEQ_GAIN_DB)
        }
    }

    private fun decodePeqBands(raw: Any?): List<PeqBand>? {
        val list = raw as? List<*> ?: return null
        return list.take(MAX_PEQ_BANDS).mapNotNull { entry ->
            val bm = asMap(entry) ?: return@mapNotNull null
            val typeName = (bm["type"] as? String) ?: PeqFilterType.PK.name
            val type = runCatching { PeqFilterType.valueOf(typeName) }.getOrDefault(PeqFilterType.PK)
            PeqBand(
                enabled = bm["enabled"] as? Boolean ?: true,
                type = type,
                frequencyHz = ((bm["freq"] as? Number)?.toFloat() ?: 1000f).coerceIn(MIN_FREQ_HZ, MAX_FREQ_HZ),
                gainDb = ((bm["gain"] as? Number)?.toFloat() ?: 0f).coerceIn(MIN_PEQ_GAIN_DB, MAX_PEQ_GAIN_DB),
                q = ((bm["q"] as? Number)?.toFloat() ?: 1.41f).coerceIn(MIN_Q, MAX_Q)
            )
        }.takeIf { it.isNotEmpty() }
    }

    private fun decodeMbc(map: Map<String, Any?>?): MbcConfig {
        if (map == null) return MbcConfig()
        val defaults = defaultMbcBands()
        val rawBands = map["bands"] as? List<*>
        val bands = List(MBC_BAND_COUNT) { idx ->
            val bm = asMap(rawBands?.getOrNull(idx)) ?: return@List defaults[idx]
            val def = defaults[idx]
            MbcBandConfig(
                enabled = bm["enabled"] as? Boolean ?: def.enabled,
                cutoffFrequencyHz = (bm["cutoffHz"] as? Number)?.toFloat() ?: def.cutoffFrequencyHz,
                attackTimeMs = (bm["attackMs"] as? Number)?.toFloat() ?: def.attackTimeMs,
                releaseTimeMs = (bm["releaseMs"] as? Number)?.toFloat() ?: def.releaseTimeMs,
                ratio = (bm["ratio"] as? Number)?.toFloat() ?: def.ratio,
                thresholdDb = (bm["thresholdDb"] as? Number)?.toFloat() ?: def.thresholdDb,
                kneeWidthDb = (bm["kneeDb"] as? Number)?.toFloat() ?: def.kneeWidthDb,
                noiseGateThresholdDb = (bm["noiseGateDb"] as? Number)?.toFloat() ?: def.noiseGateThresholdDb,
                expanderRatio = (bm["expanderRatio"] as? Number)?.toFloat() ?: def.expanderRatio,
                preGainDb = (bm["preGainDb"] as? Number)?.toFloat() ?: def.preGainDb,
                postGainDb = (bm["postGainDb"] as? Number)?.toFloat() ?: def.postGainDb
            ).clamped()
        }
        return MbcConfig(enabled = map["enabled"] as? Boolean ?: false, bands = bands)
    }

    @Suppress("UNCHECKED_CAST")
    private fun asMap(value: Any?): Map<String, Any?>? = value as? Map<String, Any?>
}
