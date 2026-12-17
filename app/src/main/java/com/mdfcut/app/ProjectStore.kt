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
    val showPanelLabels: Boolean = true,
    val onlyOneStockSheet: Boolean = false,
    val bandingEnabled: Boolean = false,
    val bandingDirection: String = "ALL_EDGES",
    val considerGrainDirection: Boolean = false,
    val grainOrientation: String = "HORIZONTAL"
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
    val createdAtEpochMs: Long = System.currentTimeMillis()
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

    fun loadProjects(): List<MdfProject> = runCatching {
        val array = JSONArray(preferences.getString(KEY_PROJECTS, "[]") ?: "[]")
        (0 until array.length()).map { index -> decodeProject(array.getJSONObject(index)) }
            .sortedByDescending { it.updatedAtEpochMs }
    }.getOrDefault(emptyList())

    fun saveProject(project: MdfProject) {
        require(project.name.isNotBlank()) { "نام پروژه نمی‌تواند خالی باشد." }
        require(project.stockWidthMm > 0 && project.stockHeightMm > 0 && project.kerfMm >= 0)
        val projects = loadProjects().filterNot { it.id == project.id } + project.copy(updatedAtEpochMs = System.currentTimeMillis())
        preferences.edit().putString(KEY_PROJECTS, JSONArray().apply { projects.forEach { put(encodeProject(it)) } }.toString()).apply()
    }

    fun deleteProject(projectId: String) {
        val projects = loadProjects().filterNot { it.id == projectId }
        preferences.edit().putString(KEY_PROJECTS, JSONArray().apply { projects.forEach { put(encodeProject(it)) } }.toString()).apply()
    }

    fun loadOffcuts(): List<StoredOffcut> = runCatching {
        val array = JSONArray(preferences.getString(KEY_OFFCUTS, "[]") ?: "[]")
        (0 until array.length()).map { index -> decodeOffcut(array.getJSONObject(index)) }
            .sortedByDescending { it.createdAtEpochMs }
    }.getOrDefault(emptyList())

    fun saveOffcut(offcut: StoredOffcut) {
        val items = loadOffcuts().filterNot { it.id == offcut.id } + offcut
        preferences.edit().putString(KEY_OFFCUTS, JSONArray().apply { items.forEach { put(encodeOffcut(it)) } }.toString()).apply()
    }

    fun deleteOffcut(offcutId: String) {
        val items = loadOffcuts().filterNot { it.id == offcutId }
        preferences.edit().putString(KEY_OFFCUTS, JSONArray().apply { items.forEach { put(encodeOffcut(it)) } }.toString()).apply()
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
        put("showPanelLabels", project.showPanelLabels)
        put("onlyOneStockSheet", project.onlyOneStockSheet)
        put("bandingEnabled", project.bandingEnabled)
        put("bandingDirection", project.bandingDirection)
        put("considerGrainDirection", project.considerGrainDirection)
        put("grainOrientation", project.grainOrientation)
        put("parts", JSONArray().apply {
            project.parts.forEach { part ->
                put(JSONObject().put("id", part.id).put("name", part.name).put("width", part.width)
                    .put("height", part.height).put("quantity", part.quantity).put("canRotate", part.canRotate))
            }
        })
    }

    private fun decodeProject(value: JSONObject): MdfProject {
        val array = value.optJSONArray("parts") ?: JSONArray()
        val parts = (0 until array.length()).map { index ->
            array.getJSONObject(index).let { part ->
                Part(part.getLong("id"), part.getString("name"), part.getInt("width"), part.getInt("height"),
                    part.getInt("quantity"), part.optBoolean("canRotate", true))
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
            showPanelLabels = value.optBoolean("showPanelLabels", true),
            onlyOneStockSheet = value.optBoolean("onlyOneStockSheet", false),
            bandingEnabled = value.optBoolean("bandingEnabled", false),
            bandingDirection = value.optString("bandingDirection", "ALL_EDGES"),
            considerGrainDirection = value.optBoolean("considerGrainDirection", false),
            grainOrientation = value.optString("grainOrientation", "HORIZONTAL")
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
    }

    private fun decodeOffcut(value: JSONObject) = StoredOffcut(
        id = value.getString("id"),
        widthMm = value.getInt("widthMm"),
        heightMm = value.getInt("heightMm"),
        material = value.optString("material", "MDF"),
        thicknessMm = value.optInt("thicknessMm", 16),
        grainDirection = value.optString("grainDirection", "UNKNOWN"),
        sourceProjectId = value.optString("sourceProjectId").takeIf { it.isNotBlank() && it != "null" },
        createdAtEpochMs = value.optLong("createdAtEpochMs", 0L)
    )

    private companion object {
        const val KEY_PROJECTS = "projects_json"
        const val KEY_OFFCUTS = "offcuts_json"
    }
}
