package com.example.sosrescue

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import kotlin.math.*

// ─────────────────────────────────────────────────────────────────────────────
//  EmergencyDatabase — SQLite-backed hybrid offline/online store
//
//  Schema
//  ──────
//  TABLE emergency_places
//    id          INTEGER PRIMARY KEY   (OSM node/way id)
//    name        TEXT NOT NULL
//    type        TEXT NOT NULL         ("hospital" | "police" | "pharmacy")
//    lat         REAL NOT NULL
//    lng         REAL NOT NULL
//    phone       TEXT
//    zone_lat    REAL NOT NULL         (rounded to 2dp — zone key)
//    zone_lng    REAL NOT NULL
//    fetched_at  INTEGER NOT NULL      (epoch ms)
//
//  Design decisions
//  ────────────────
//  • Zone grid  : 0.02° ≈ 2 km. Places are bucketed so we can quickly
//    query "all places in a zone" with a single WHERE clause instead of
//    scanning the whole table.
//  • Staleness  : rows older than STALE_MS (7 days) are refreshed online
//    when connectivity is available; they are still served offline.
//  • Cleanup    : zones beyond ZONE_RADIUS_DEGREES from the current
//    location are pruned to keep the DB small (≈ keep ~50×50 km window).
// ─────────────────────────────────────────────────────────────────────────────

private const val DB_NAME    = "emergency_places.db"
private const val DB_VERSION = 1
private const val TABLE      = "emergency_places"

// 7 days — rows older than this trigger a background refresh
private const val STALE_MS   = 7L * 24 * 60 * 60 * 1000L

// Keep zones within ~1° (~110 km) of current location; prune the rest
private const val ZONE_PRUNE_DEGREES = 1.0

// Zone grid size — 0.02° ≈ 2 km squares
private const val ZONE_GRID = 0.02

private fun zoneOf(value: Double): Double =
    (floor(value / ZONE_GRID) * ZONE_GRID * 100).roundToInt() / 100.0

// Haversine distance in km
fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r    = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a    = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return r * 2 * atan2(sqrt(a), sqrt(1 - a))
}

private fun Double.roundToInt(): Int = kotlin.math.round(this).toInt()

// ── SQLiteOpenHelper ──────────────────────────────────────────────────────────

class EmergencyDbHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS $TABLE (
                id         INTEGER PRIMARY KEY,
                name       TEXT    NOT NULL,
                type       TEXT    NOT NULL,
                lat        REAL    NOT NULL,
                lng        REAL    NOT NULL,
                phone      TEXT    DEFAULT '',
                zone_lat   REAL    NOT NULL,
                zone_lng   REAL    NOT NULL,
                fetched_at INTEGER NOT NULL
            )
        """.trimIndent())
        // Index for fast zone lookups
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_zone ON $TABLE (zone_lat, zone_lng, type)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE")
        onCreate(db)
    }
}

// ── Repository ────────────────────────────────────────────────────────────────

object EmergencyDatabase {

    private var helper: EmergencyDbHelper? = null

    /** Must be called once (e.g. in Application.onCreate or MainActivity) */
    fun init(context: Context) {
        if (helper == null) helper = EmergencyDbHelper(context.applicationContext)
    }

    private fun db() = helper?.writableDatabase
        ?: throw IllegalStateException("EmergencyDatabase.init() not called")

    // ── Write ─────────────────────────────────────────────────────────────────

    /** Upsert a list of places fetched from Overpass / Google Places */
    suspend fun upsertPlaces(places: List<NearbyPlace>) = withContext(Dispatchers.IO) {
        val db  = db()
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            places.forEach { p ->
                val cv = ContentValues().apply {
                    put("id",         p.id)
                    put("name",       p.name)
                    put("type",       p.type)
                    put("lat",        p.lat)
                    put("lng",        p.lng)
                    put("phone",      p.phone)
                    put("zone_lat",   zoneOf(p.lat))
                    put("zone_lng",   zoneOf(p.lng))
                    put("fetched_at", now)
                }
                db.insertWithOnConflict(TABLE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    /**
     * Query all places of [type] within [radiusKm] of ([lat], [lng]).
     * Uses zone index for fast lookup, then applies Haversine filter.
     *
     * Returns rows sorted by distance (nearest first).
     * Rows are returned even if stale — caller decides whether to refresh.
     */
    suspend fun queryNearby(
        lat:      Double,
        lng:      Double,
        type:     String,
        radiusKm: Double = 5.0
    ): List<NearbyPlace> = withContext(Dispatchers.IO) {
        val db = db()

        // Build a bounding box in zone coordinates covering radiusKm
        val degreesPerKm = 1.0 / 111.0
        val pad          = radiusKm * degreesPerKm + ZONE_GRID * 2

        val minZoneLat = zoneOf(lat - pad)
        val maxZoneLat = zoneOf(lat + pad)
        val minZoneLng = zoneOf(lng - pad)
        val maxZoneLng = zoneOf(lng + pad)

        val cursor = db.rawQuery(
            """
            SELECT id, name, type, lat, lng, phone
            FROM   $TABLE
            WHERE  type      = ?
              AND  zone_lat  BETWEEN ? AND ?
              AND  zone_lng  BETWEEN ? AND ?
            """.trimIndent(),
            arrayOf(
                type,
                minZoneLat.toString(), maxZoneLat.toString(),
                minZoneLng.toString(), maxZoneLng.toString()
            )
        )

        val result = mutableListOf<NearbyPlace>()
        cursor.use { c ->
            while (c.moveToNext()) {
                val pLat = c.getDouble(3)
                val pLng = c.getDouble(4)
                val dist = haversineKm(lat, lng, pLat, pLng)
                if (dist <= radiusKm) {
                    result.add(
                        NearbyPlace(
                            id       = c.getLong(0),
                            name     = c.getString(1),
                            type     = c.getString(2),
                            lat      = pLat,
                            lng      = pLng,
                            distance = dist,
                            phone    = c.getString(5) ?: ""
                        )
                    )
                }
            }
        }
        result.sortedBy { it.distance }
    }

    /**
     * Returns true if there are rows for [type] near ([lat],[lng]) that are
     * fresh (fetched within STALE_MS). If rows exist but are stale, returns
     * false so the caller knows to refresh in the background.
     */
    suspend fun isFresh(lat: Double, lng: Double, type: String): Boolean =
        withContext(Dispatchers.IO) {
            val db  = db()
            val now = System.currentTimeMillis()

            val degreesPerKm = 1.0 / 111.0
            val pad          = 5.0 * degreesPerKm + ZONE_GRID * 2

            val cursor = db.rawQuery(
                """
                SELECT COUNT(*) FROM $TABLE
                WHERE type     = ?
                  AND zone_lat BETWEEN ? AND ?
                  AND zone_lng BETWEEN ? AND ?
                  AND fetched_at >= ?
                """.trimIndent(),
                arrayOf(
                    type,
                    zoneOf(lat - pad).toString(), zoneOf(lat + pad).toString(),
                    zoneOf(lng - pad).toString(), zoneOf(lng + pad).toString(),
                    (now - STALE_MS).toString()
                )
            )
            val count = if (cursor.moveToFirst()) cursor.getInt(0) else 0
            cursor.close()
            count > 0
        }

    // ── Maintenance ───────────────────────────────────────────────────────────

    /**
     * Remove zones that are far from the current location to keep DB lean.
     * Call this after a successful online fetch.
     */
    suspend fun pruneDistantZones(lat: Double, lng: Double) = withContext(Dispatchers.IO) {
        try {
            db().execSQL(
                """
                DELETE FROM $TABLE
                WHERE ABS(zone_lat - ?) > $ZONE_PRUNE_DEGREES
                   OR ABS(zone_lng - ?) > $ZONE_PRUNE_DEGREES
                """.trimIndent(),
                arrayOf(lat, lng)
            )
        } catch (e: Exception) { e.printStackTrace() }
    }

    /** Total row count — useful for debug/settings screen */
    suspend fun rowCount(): Int = withContext(Dispatchers.IO) {
        val cursor = db().rawQuery("SELECT COUNT(*) FROM $TABLE", null)
        val n = if (cursor.moveToFirst()) cursor.getInt(0) else 0
        cursor.close()
        n
    }

    // ── Online fetch → DB (Overpass API with mirror fallback) ─────────────────

    /**
     * Fetch live places from OpenStreetMap Overpass API and persist them.
     * Returns the fetched list so the caller can update the UI immediately.
     *
     * Mirror list ensures reliability on slow / restricted networks.
     */
    suspend fun fetchAndStore(
        lat:  Double,
        lng:  Double,
        type: String
    ): List<NearbyPlace> = withContext(Dispatchers.IO) {
        val amenity = when (type) {
            "hospital" -> "hospital|clinic"
            "police"   -> "police"
            "pharmacy" -> "pharmacy"
            else       -> "hospital"
        }
        val radius  = 5000   // 5 km
        val query   = """
            [out:json][timeout:30];
            (
              node["amenity"~"$amenity"](around:$radius,$lat,$lng);
              way["amenity"~"$amenity"](around:$radius,$lat,$lng);
            );
            out center 20;
        """.trimIndent()

        val encoded = URLEncoder.encode(query, "UTF-8")
        val mirrors = listOf(
            "https://overpass-api.de/api/interpreter?data=$encoded",
            "https://overpass.kumi.systems/api/interpreter?data=$encoded",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter?data=$encoded"
        )

        var raw = ""
        for (mirror in mirrors) {
            try {
                raw = URL(mirror).readText()
                if (raw.contains("elements")) break
            } catch (_: Exception) { continue }
        }

        if (raw.isEmpty()) return@withContext emptyList()

        val elements = org.json.JSONObject(raw).getJSONArray("elements")
        val places   = mutableListOf<NearbyPlace>()

        for (i in 0 until elements.length()) {
            val el   = elements.getJSONObject(i)
            val tags = el.optJSONObject("tags") ?: continue
            val name = tags.optString("name", "").ifBlank { continue }

            val pLat: Double
            val pLng: Double
            if (el.getString("type") == "node") {
                pLat = el.getDouble("lat"); pLng = el.getDouble("lon")
            } else {
                val center = el.optJSONObject("center") ?: continue
                pLat = center.getDouble("lat"); pLng = center.getDouble("lon")
            }

            places.add(
                NearbyPlace(
                    id       = el.getLong("id"),
                    name     = name,
                    type     = type,
                    lat      = pLat,
                    lng      = pLng,
                    distance = haversineKm(lat, lng, pLat, pLng),
                    phone    = tags.optString("phone",
                        tags.optString("contact:phone", ""))
                )
            )
        }

        val sorted = places.sortedBy { it.distance }
        if (sorted.isNotEmpty()) {
            upsertPlaces(sorted)
            pruneDistantZones(lat, lng)
        }
        sorted
    }
}