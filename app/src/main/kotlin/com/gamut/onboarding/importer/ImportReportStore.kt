package com.gamut.onboarding.importer

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class ImportReport(
    val source: ImportSource?,
    val requested: Int,
    val added: Int,
    val missed: List<MissedTrack>,
)

@Singleton
class ImportReportStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val prefs = context.getSharedPreferences("import_reports", Context.MODE_PRIVATE)

        fun save(
            playlistId: Long,
            report: ImportReport,
        ) {
            val missed = JSONArray()
            report.missed.take(MAX_SAVED).forEach {
                missed.put(JSONObject().put("t", it.title).put("a", it.artist))
            }
            val json =
                JSONObject()
                    .put("source", report.source?.name ?: JSONObject.NULL)
                    .put("requested", report.requested)
                    .put("added", report.added)
                    .put("missed", missed)
                    .put("missedTotal", report.missed.size)
            prefs.edit().putString(key(playlistId), json.toString()).apply()
        }

        fun pending(playlistId: Long): ImportReport? {
            val raw = prefs.getString(key(playlistId), null) ?: return null
            return runCatching {
                val json = JSONObject(raw)
                val list = json.getJSONArray("missed")
                ImportReport(
                    source = json.optString("source").takeIf { it.isNotEmpty() && it != "null" }?.let { name -> ImportSource.entries.firstOrNull { it.name == name } },
                    requested = json.getInt("requested"),
                    added = json.getInt("added"),
                    missed =
                        List(list.length()) { i ->
                            val o = list.getJSONObject(i)
                            MissedTrack(o.getString("t"), o.optString("a"))
                        },
                )
            }.getOrNull()
        }

        fun clear(playlistId: Long) {
            prefs.edit().remove(key(playlistId)).apply()
        }

        private fun key(playlistId: Long) = "playlist_$playlistId"

        private companion object {
            const val MAX_SAVED = 300
        }
    }
