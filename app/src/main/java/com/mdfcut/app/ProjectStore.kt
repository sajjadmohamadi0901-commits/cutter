package com.mdfcut.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A named offline job. All dimensions are millimetres. */
data class MdfProject(
    val id: String,
    val name: String,
    val stockWidthMm: Int = 2800,
    val stockHeightMm: Int = 2070,
    val kerfMm: Int = 3,
    val parts: List<Part> = emptyList(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val material: String = "MDF",
    val considerMaterials: Boolean = false,
    val considerThickness: Boolean = false,
    val showPanelLabels: Boolean = true,
    val showPanelDimensions: Boolean = true,
    val colorFilledPanels: Boolean = true,
    val showCutOrder: Boolean = false,
    val showBandingMarkers: Boolean = true,
    val onlyOneStockSheet: Boolean = false,
    val bandingEnabled: Boolean = false,
    val bandingDirection: String = "ALL_EDGES",
    val considerGrainDirection: Boolean = false,
    val grainOrientation: String = "HORIZONTAL",
    val languageCode: String = "fa",
    val unitSystem: String = "MM",
    val widthFirst: Boolean = false,
    val decimalPlaces: Int = 2,
    val fractionDenominator: Int = 16,
    val optimizationPriority: Int = 0,
    val minimizeRotations: Boolean = false,
    val cutOrientationPreference: Int = 0,
    val minimumTrimDimensionMm: Int = 0,
    val stackEqualLayouts: Int = 0,
    val edgeTrimTopMm: Int = 0,
    val edgeTrimRightMm: Int = 0,
    val edgeTrimBottomMm: Int = 0,
    val edgeTrimLeftMm: Int = 0
)

/** A reusable, physically measured remnant stored for a later cutting job. */
data class StoredOffcut(
    val id: String = UUID.randomUUID().toString(),
    val widthMm: Int,
    val heightMm: Int,
    val material: String = "MDF",
    val thicknessMm: Int = 16,
    val grainDirection: String = "UNKNOWN",
    val sourceProjectId: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val enabled: Boolean = true,
    val label: String = ""
) {
    init {
        require(widthMm > 0 && heightMm > 0) { "ابعاد تکه باقی‌مانده باید مثبت باشند." }
        require(thicknessMm > 0) { "ضخامت ورق باید مثبت باشد." }
        require(material.isNotBlank()) { "جنس ورق مشخص نشده است." }
    }
}

/**
 * Offline persistence for named projects and reusable sheet remnants.
 * Data remains on the device in SharedPreferences; no network permission is needed.
 */
class LocalProjectStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("mdfcut_data_v1", Context.MODE_PRIVATE)
    private val safetyPreferences = context.applicationContext.getSharedPreferences("mdfcut_safety_backup_v1", Context.MODE_PRIVATE)

    init {
        // Take a fresh pre-upgrade snapshot once per app data version. This captures the
        // current on-device projects before any code in the new version can modify them.
        if (safetyPreferences.getString(KEY_SNAPSHOT_VERSION, null) != SAFETY_SNAPSHOT_VERSION) {
            snapshotCurrentState()
            safetyPreferences.edit().putString(KEY_SNAPSHOT_VERSION, SAFETY_SNAPSHOT_VERSION).commit()
        }
    }

    private fun snapshotCurrentState() {
        safetyPreferences.edit()
            .putString(KEY_PROJECTS, preferences.getString(KEY_PROJECTS, "[]") ?: "[]")
            .putString(KEY_OFFCUTS, preferences.getString(KEY_OFFCUTS, "[]") ?: "[]")
            .putLong(KEY_SNAPSHOT_TIME, System.currentTimeMillis())
            .commit()
    }

    /** Export the last locally preserved state, before the most recent write. */
    fun exportSafetyBackup(): String {
        val projects = safetyPreferences.getString(KEY_PROJECTS, "[]") ?: "[]"
        val offcuts = safetyPreferences.getString(KEY_OFFCUTS, "[]") ?: "[]"
        return JSONObject().apply {
            put("format", "MDFCutBackup")
            put("formatVersion", 1)
            put("createdAtEpochMs", safetyPreferences.getLong(KEY_SNAPSHOT_TIME, 0L))
            put("projects", JSONArray(projects))
            put("offcuts", JSONArray(offcuts))
            put("safetySnapshot", true)
        }.toString(2)
    }

    /** Restore the safety snapshot without deleting it. */
    fun restoreSafetyBackup(): Int {
        val projectArray = JSONArray(safetyPreferences.getString(KEY_PROJECTS, "[]") ?: "[]")
        val offcutArray = JSONArray(safetyPreferences.getString(KEY_OFFCUTS, "[]") ?: "[]")
        val restoredProjects = (0 until projectArray.length()).map { decodeProject(projectArray.getJSONObject(it)) }
        val restoredOffcuts = (0 until offcutArray.length()).map { decodeOffcut(offcutArray.getJSONObject(it)) }
        require(restoredProjects.isNotEmpty()) { "نسخه پشتیبان خودکار پروژه‌ای ندارد." }
        preferences.edit()
            .putString(KEY_PROJECTS, JSONArray().apply { restoredProjects.forEach { put(encodeProject(it)) } }.toString())
            .putString(KEY_OFFCUTS, JSONArray().apply { restoredOffcuts.forEach { put(encodeOffcut(it)) } }.toString())
            .commit()
        return restoredProjects.size
    }

    fun loadProjects(): List<MdfProject> = runCatching {
        val array = JSONArray(preferences.getString(KEY_PROJECTS, "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            runCatching { decodeProject(array.getJSONObject(index)) }.getOrNull()
        }.sortedByDescending { it.updatedAtEpochMs }
    }.getOrDefault(emptyList())

    fun saveProject(project: MdfProject) {
        require(project.name.isNotBlank()) { "نام پروژه نمی‌تواند خالی باشد." }
        require(project.stockWidthMm in 1..100_000 && project.stockHeightMm in 1..100_000 && project.kerfMm in 0 until 100)
        snapshotCurrentState()
        val projects = loadProjects().filterNot { it.id == project.id } + project.copy(updatedAtEpochMs = System.currentTimeMillis())
        check(preferences.edit().putString(KEY_PROJECTS, JSONArray().apply { projects.forEach { put(encodeProject(it)) } }.toString()).commit()) {
            "ذخیره پروژه روی حافظه انجام نشد."
        }
    }

    fun deleteProject(projectId: String) {
        val projects = loadProjects().filterNot { it.id == projectId }
        snapshotCurrentState()
        check(preferences.edit().putString(KEY_PROJECTS, JSONArray().apply { projects.forEach { put(encodeProject(it)) } }.toString()).commit()) {
            "حذف پروژه روی حافظه ثبت نشد."
        }
    }

    fun loadWorkshopProgress(projectId: String, planFingerprint: String): Set<String> = runCatching {
        require(projectId.isNotBlank() && planFingerprint.isNotBlank())
        val root = JSONObject(preferences.getString(KEY_WORKSHOP_PROGRESS, "{}") ?: "{}")
        val project = root.optJSONObject(projectId) ?: return@runCatching emptySet()
        if (project.optString("planFingerprint") != planFingerprint) return@runCatching emptySet()
        val completed = project.optJSONArray("completedCuts") ?: JSONArray()
        (0 until completed.length()).mapNotNull { index ->
            completed.optString(index).takeIf { it.isNotBlank() }
        }.toSet()
    }.getOrDefault(emptySet())

    fun saveWorkshopProgress(projectId: String, planFingerprint: String, completedCuts: Set<String>) {
        require(projectId.isNotBlank() && planFingerprint.isNotBlank())
        val root = runCatching {
            JSONObject(preferences.getString(KEY_WORKSHOP_PROGRESS, "{}") ?: "{}")
        }.getOrElse { JSONObject() }
        root.put(projectId, JSONObject().apply {
            put("planFingerprint", planFingerprint)
            put("completedCuts", JSONArray().apply { completedCuts.sorted().forEach { put(it) } })
            put("updatedAtEpochMs", System.currentTimeMillis())
        })
        check(preferences.edit().putString(KEY_WORKSHOP_PROGRESS, root.toString()).commit()) {
            "ذخیره پیشرفت برش روی حافظه انجام نشد."
        }
    }

    fun loadOffcuts(): List<StoredOffcut> = runCatching {
        val array = JSONArray(preferences.getString(KEY_OFFCUTS, "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            runCatching { decodeOffcut(array.getJSONObject(index)) }.getOrNull()
        }.sortedByDescending { it.createdAtEpochMs }
    }.getOrDefault(emptyList())

    fun saveOffcut(offcut: StoredOffcut) = saveOffcuts(listOf(offcut))

    /** Persist a group of newly entered or generated sheets in one durable write. */
    fun saveOffcuts(newOffcuts: List<StoredOffcut>) {
        replaceConsumedOffcuts(emptySet(), newOffcuts)
    }

    /**
     * Atomically removes the physical sheets used by a confirmed cutting plan and
     * adds the reusable remnants produced from those sheets.
     */
    fun replaceConsumedOffcuts(consumedIds: Set<String>, newOffcuts: List<StoredOffcut>) {
        if (consumedIds.isEmpty() && newOffcuts.isEmpty()) return
        val merged = loadOffcuts().filterNot { it.id in consumedIds }.associateBy { it.id }.toMutableMap()
        newOffcuts.forEach { merged[it.id] = it }
        snapshotCurrentState()
        check(preferences.edit().putString(KEY_OFFCUTS, JSONArray().apply {
            merged.values.forEach { put(encodeOffcut(it)) }
        }.toString()).commit()) {
            "به‌روزرسانی موجودی ورق‌ها روی حافظه انجام نشد."
        }
    }

    fun deleteOffcut(offcutId: String) {
        val items = loadOffcuts().filterNot { it.id == offcutId }
        snapshotCurrentState()
        check(preferences.edit().putString(KEY_OFFCUTS, JSONArray().apply { items.forEach { put(encodeOffcut(it)) } }.toString()).commit()) {
            "حذف تکه باقی‌مانده روی حافظه ثبت نشد."
        }
    }

    fun deleteAllOffcuts() {
        snapshotCurrentState()
        check(preferences.edit().putString(KEY_OFFCUTS, "[]").commit()) {
            "حذف همه موجودی روی حافظه ثبت نشد."
        }
    }

    fun exportBackup(): String = JSONObject().apply {
        put("format", "MDFCutBackup")
        put("formatVersion", 1)
        put("createdAtEpochMs", System.currentTimeMillis())
        put("projects", JSONArray().apply { loadProjects().forEach { put(encodeProject(it)) } })
        put("offcuts", JSONArray().apply { loadOffcuts().forEach { put(encodeOffcut(it)) } })
    }.toString(2)

    fun importBackup(json: String): Int {
        val root = JSONObject(json)
        require(root.optString("format") == "MDFCutBackup") { "فایل انتخاب‌شده پشتیبان MDFCut نیست." }
        require(root.optInt("formatVersion", 0) in 1..1) { "نسخه فایل پشتیبان پشتیبانی نمی‌شود." }
        val projectArray = root.optJSONArray("projects") ?: JSONArray()
        val offcutArray = root.optJSONArray("offcuts") ?: JSONArray()
        val restoredProjects = (0 until projectArray.length()).map { decodeProject(projectArray.getJSONObject(it)) }
        val restoredOffcuts = (0 until offcutArray.length()).map { decodeOffcut(offcutArray.getJSONObject(it)) }
        require(restoredProjects.isNotEmpty()) { "فایل پشتیبان هیچ پروژه‌ای ندارد." }
        snapshotCurrentState()
        check(preferences.edit()
            .putString(KEY_PROJECTS, JSONArray().apply { restoredProjects.forEach { put(encodeProject(it)) } }.toString())
            .putString(KEY_OFFCUTS, JSONArray().apply { restoredOffcuts.forEach { put(encodeOffcut(it)) } }.toString())
            .commit()) {
            "بازیابی پشتیبان روی حافظه ثبت نشد."
        }
        return restoredProjects.size
    }

    fun createProject(name: String): MdfProject {
        val project = MdfProject(id = UUID.randomUUID().toString(), name = name.trim())
        saveProject(project)
        return project
    }

    private fun encodeProject(project: MdfProject) = JSONObject().apply {
        put("id", project.id)
        put("name", project.name)
        put("stockWidthMm", project.stockWidthMm)
        put("stockHeightMm", project.stockHeightMm)
        put("kerfMm", project.kerfMm)
        put("updatedAtEpochMs", project.updatedAtEpochMs)
        put("material", project.material)
        put("considerMaterials", project.considerMaterials)
        put("considerThickness", project.considerThickness)
        put("showPanelLabels", project.showPanelLabels)
        put("showPanelDimensions", project.showPanelDimensions)
        put("colorFilledPanels", project.colorFilledPanels)
        put("showCutOrder", project.showCutOrder)
        put("showBandingMarkers", project.showBandingMarkers)
        put("onlyOneStockSheet", project.onlyOneStockSheet)
        put("bandingEnabled", project.bandingEnabled)
        put("bandingDirection", project.bandingDirection)
        put("considerGrainDirection", project.considerGrainDirection)
        put("grainOrientation", project.grainOrientation)
        put("languageCode", project.languageCode)
        put("unitSystem", project.unitSystem)
        put("widthFirst", project.widthFirst)
        put("decimalPlaces", project.decimalPlaces)
        put("fractionDenominator", project.fractionDenominator)
        put("optimizationPriority", project.optimizationPriority)
        put("minimizeRotations", project.minimizeRotations)
        put("cutOrientationPreference", project.cutOrientationPreference)
        put("minimumTrimDimensionMm", project.minimumTrimDimensionMm)
        put("stackEqualLayouts", project.stackEqualLayouts)
        put("edgeTrimTopMm", project.edgeTrimTopMm)
        put("edgeTrimRightMm", project.edgeTrimRightMm)
        put("edgeTrimBottomMm", project.edgeTrimBottomMm)
        put("edgeTrimLeftMm", project.edgeTrimLeftMm)
        put("parts", JSONArray().apply {
            project.parts.forEach { part ->
                put(JSONObject().put("id", part.id).put("name", part.name).put("width", part.width)
                    .put("height", part.height).put("quantity", part.quantity).put("canRotate", part.canRotate)
                    .put("label", part.label).put("material", part.material).put("grainDirection", part.grainDirection)
                    .put("edgeTop", part.edgeTop).put("edgeLeft", part.edgeLeft)
                    .put("edgeBottom", part.edgeBottom).put("edgeRight", part.edgeRight)
                    .put("edgeBandingConfigured", part.edgeBandingConfigured).put("thicknessMm", part.thicknessMm)
                    .put("enabled", part.enabled))
            }
        })
    }

    private fun decodeProject(value: JSONObject): MdfProject {
        val array = value.optJSONArray("parts") ?: JSONArray()
        val parts = (0 until array.length()).map { index ->
            array.getJSONObject(index).let { part ->
                Part(
                    part.getLong("id"), part.getString("name"), part.getInt("width"), part.getInt("height"),
                    part.getInt("quantity"), part.optBoolean("canRotate", true),
                    part.optString("label", ""), part.optString("material", "MDF"),
                    part.optString("grainDirection", "NONE"), part.optString("edgeTop", ""),
                    part.optString("edgeLeft", ""), part.optString("edgeBottom", ""), part.optString("edgeRight", ""),
                    part.optBoolean("edgeBandingConfigured", false),
                    part.optInt("thicknessMm", 16).coerceIn(1, 100),
                    part.optBoolean("enabled", true)
                )
            }
        }
        return MdfProject(
            id = value.getString("id"),
            name = value.optString("name", "پروژه بدون نام"),
            stockWidthMm = value.optInt("stockWidthMm", 2800),
            stockHeightMm = value.optInt("stockHeightMm", 2070),
            kerfMm = value.optInt("kerfMm", 3),
            parts = parts,
            updatedAtEpochMs = value.optLong("updatedAtEpochMs", 0L),
            material = value.optString("material", "MDF"),
            considerMaterials = value.optBoolean("considerMaterials", false),
            considerThickness = value.optBoolean("considerThickness", false),
            showPanelLabels = value.optBoolean("showPanelLabels", true),
            showPanelDimensions = value.optBoolean("showPanelDimensions", true),
            colorFilledPanels = value.optBoolean("colorFilledPanels", true),
            showCutOrder = value.optBoolean("showCutOrder", false),
            showBandingMarkers = value.optBoolean("showBandingMarkers", true),
            onlyOneStockSheet = value.optBoolean("onlyOneStockSheet", false),
            bandingEnabled = value.optBoolean("bandingEnabled", false),
            bandingDirection = value.optString("bandingDirection", "ALL_EDGES"),
            considerGrainDirection = value.optBoolean("considerGrainDirection", false),
            grainOrientation = value.optString("grainOrientation", "HORIZONTAL"),
            languageCode = value.optString("languageCode", "fa"),
            unitSystem = value.optString("unitSystem", "MM"),
            widthFirst = value.optBoolean("widthFirst", false),
            decimalPlaces = value.optInt("decimalPlaces", 2).coerceIn(0, 10),
            fractionDenominator = value.optInt("fractionDenominator", 16).let { if (it in listOf(2, 4, 8, 16, 32, 64)) it else 16 },
            optimizationPriority = value.optInt("optimizationPriority", 0).coerceIn(0, 3),
            minimizeRotations = value.optBoolean("minimizeRotations", false),
            cutOrientationPreference = value.optInt("cutOrientationPreference", 0).coerceIn(0, 2),
            minimumTrimDimensionMm = value.optInt("minimumTrimDimensionMm", 0).coerceAtLeast(0),
            stackEqualLayouts = value.optInt("stackEqualLayouts", 0).coerceIn(0, 2),
            edgeTrimTopMm = value.optInt("edgeTrimTopMm", 0).coerceAtLeast(0),
            edgeTrimRightMm = value.optInt("edgeTrimRightMm", 0).coerceAtLeast(0),
            edgeTrimBottomMm = value.optInt("edgeTrimBottomMm", 0).coerceAtLeast(0),
            edgeTrimLeftMm = value.optInt("edgeTrimLeftMm", 0).coerceAtLeast(0)
        )
    }

    private fun encodeOffcut(offcut: StoredOffcut) = JSONObject().apply {
        put("id", offcut.id)
        put("widthMm", offcut.widthMm)
        put("heightMm", offcut.heightMm)
        put("material", offcut.material)
        put("thicknessMm", offcut.thicknessMm)
        put("grainDirection", offcut.grainDirection)
        put("sourceProjectId", offcut.sourceProjectId)
        put("createdAtEpochMs", offcut.createdAtEpochMs)
        put("enabled", offcut.enabled)
        put("label", offcut.label)
    }

    private fun decodeOffcut(value: JSONObject) = StoredOffcut(
        id = value.getString("id"),
        widthMm = value.getInt("widthMm"),
        heightMm = value.getInt("heightMm"),
        material = value.optString("material", "MDF"),
        thicknessMm = value.optInt("thicknessMm", 16),
        grainDirection = value.optString("grainDirection", "UNKNOWN"),
        sourceProjectId = value.optString("sourceProjectId").takeIf { it.isNotBlank() && it != "null" },
        createdAtEpochMs = value.optLong("createdAtEpochMs", 0L),
        enabled = value.optBoolean("enabled", true),
        label = value.optString("label", "")
    )

    private companion object {
        const val KEY_PROJECTS = "projects_json"
        const val KEY_OFFCUTS = "offcuts_json"
        const val KEY_WORKSHOP_PROGRESS = "workshop_progress_json"
        const val KEY_SNAPSHOT_TIME = "snapshot_created_at"
        const val KEY_SNAPSHOT_VERSION = "snapshot_version"
        const val SAFETY_SNAPSHOT_VERSION = "2026-12-18-parity-1"
    }
}
