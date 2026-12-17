package com.example.sosrescue

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import java.security.SecureRandom

/** Firebase transport for the one-link live sharing session. */
object LiveLocationRepository {
    data class Session(val id: String, val url: String)

    fun isConfigured(): Boolean = BuildConfig.FIREBASE_API_KEY.isNotBlank() &&
        BuildConfig.FIREBASE_APP_ID.isNotBlank() &&
        BuildConfig.FIREBASE_PROJECT_ID.isNotBlank() &&
        BuildConfig.FIREBASE_DATABASE_URL.startsWith("https://") &&
        BuildConfig.TRACKING_BASE_URL.startsWith("https://")

    private fun database(context: Context): FirebaseDatabase {
        check(isConfigured()) { "Firebase is not configured" }
        val app = try {
            FirebaseApp.getInstance("SOSLiveTracking")
        } catch (_: IllegalStateException) {
            val options = FirebaseOptions.Builder()
                .setApiKey(BuildConfig.FIREBASE_API_KEY)
                .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                .setDatabaseUrl(BuildConfig.FIREBASE_DATABASE_URL)
                .build()
            FirebaseApp.initializeApp(context.applicationContext, options, "SOSLiveTracking")
        }
        return FirebaseDatabase.getInstance(app, BuildConfig.FIREBASE_DATABASE_URL)
    }

    fun startSession(
        context: Context,
        latitude: Double,
        longitude: Double,
        accuracy: Float,
        callback: (Result<Session>) -> Unit
    ) {
        if (!isConfigured()) { callback(Result.failure(IllegalStateException("Firebase is not configured"))); return }
        val db = try { database(context) } catch (e: Exception) {
            callback(Result.failure(e)); return
        }
        val auth = FirebaseAuth.getInstance(db.app)
        fun create(uid: String) {
            val id = newSessionId()
            val ref = db.reference.child("sessions").child(id)
            val value = mapOf(
                "ownerUid" to uid,
                "latitude" to latitude,
                "longitude" to longitude,
                "accuracy" to accuracy.toDouble(),
                "updatedAt" to ServerValue.TIMESTAMP,
                "active" to true
            )
            ref.setValue(value).addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    callback(Result.failure(task.exception ?: IllegalStateException("Could not start sharing")))
                } else {
                    val base = BuildConfig.TRACKING_BASE_URL.trimEnd('/')
                    val dbQuery = android.net.Uri.encode(BuildConfig.FIREBASE_DATABASE_URL)
                    callback(Result.success(Session(id, "$base?id=$id&db=$dbQuery")))
                }
            }
        }
        val user = auth.currentUser
        if (user != null) create(user.uid)
        else auth.signInAnonymously().addOnCompleteListener { task ->
            val uid = if (task.isSuccessful) task.result?.user?.uid else null
            if (uid == null) callback(Result.failure(task.exception ?: IllegalStateException("Firebase sign-in failed")))
            else create(uid)
        }
    }

    fun updateLocation(
        context: Context,
        sessionId: String,
        latitude: Double,
        longitude: Double,
        accuracy: Float
    ) {
        val db = try { database(context) } catch (_: Exception) { return }
        val auth = FirebaseAuth.getInstance(db.app)
        fun update() {
            val user = auth.currentUser ?: return
            db.reference.child("sessions").child(sessionId).updateChildren(mapOf(
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "accuracy" to accuracy.toDouble(),
                    "updatedAt" to ServerValue.TIMESTAMP
            ))
        }
        if (auth.currentUser != null) update()
        else auth.signInAnonymously().addOnSuccessListener { update() }
    }

    fun endSession(context: Context, sessionId: String?) {
        if (sessionId.isNullOrBlank()) return
        val db = try { database(context) } catch (_: Exception) { return }
        db.reference.child("sessions").child(sessionId).removeValue()
    }

    private fun newSessionId(): String {
        val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
