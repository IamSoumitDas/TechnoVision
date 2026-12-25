package com.soumit.technovision.util

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.soumit.technovision.TechnoVisionApplication
import com.soumit.technovision.data.model.AuditAction
import java.util.Date

object SystemLogger {
    fun log(action: AuditAction, targetId: String = "", meta: Map<String, Any> = emptyMap()) {
        try {
            TechnoVisionApplication.instance?.container?.auditLogRepository?.log(action, targetId, meta)
            if (TechnoVisionApplication.instance != null) {
                return
            }
        } catch (_: Exception) {
            // Fallback to direct Firestore below
        }
        try {
            val db = FirebaseFirestore.getInstance()
            val actorUid = FirebaseAuth.getInstance().currentUser?.uid ?: "System"
            val expireAt = Timestamp(Date(System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000))

            val logData = hashMapOf<String, Any>(
                "a" to action.code,
                "by" to actorUid,
                "ts" to FieldValue.serverTimestamp(),
                "expireAt" to expireAt
            )
            if (targetId.isNotBlank()) logData["to"] = targetId
            if (meta.isNotEmpty()) logData["m"] = meta

            db.collection("system_logs").add(logData)
                .addOnFailureListener { e ->
                    Log.w("SystemLogger", "Failed to record audit log: ${e.localizedMessage}")
                }
        } catch (e: Exception) {
            Log.w("SystemLogger", "Error executing audit log: ${e.localizedMessage}")
        }
    }
}
