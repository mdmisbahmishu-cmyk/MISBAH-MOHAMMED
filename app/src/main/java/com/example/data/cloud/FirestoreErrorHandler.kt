package com.example.data.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String?
    ): String {
        val user = Firebase.auth.currentUser
        val providers = JSONArray()
        user?.providerData?.forEach { info ->
            providers.put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("displayName", info.displayName ?: JSONObject.NULL)
                    put("email", info.email ?: JSONObject.NULL)
                    put("photoUrl", info.photoUrl?.toString() ?: JSONObject.NULL)
                }
            )
        }

        val authInfo = JSONObject().apply {
            put("userId", user?.uid ?: JSONObject.NULL)
            put("email", user?.email ?: JSONObject.NULL)
            put("emailVerified", user?.isEmailVerified ?: false)
            put("isAnonymous", user?.isAnonymous ?: false)
            put("tenantId", user?.tenantId ?: JSONObject.NULL)
            put("providerInfo", providers)
        }

        val payload = JSONObject().apply {
            put("error", exception.message ?: exception.javaClass.simpleName)
            put("operationType", operationType.value)
            put("path", path ?: JSONObject.NULL)
            put("authInfo", authInfo)
        }

        Log.e(TAG, payload.toString(), exception)

        return when {
            exception is FirebaseFirestoreException &&
                exception.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Cloud access denied. Verify your Google account sign-in and permissions."
            exception is FirebaseFirestoreException &&
                exception.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud Firestore is temporarily unreachable. Changes remain safe offline."
            else -> exception.message ?: "Cloud sync encountered an unexpected error."
        }
    }

    fun unwrapFirestoreException(throwable: Throwable): Throwable {
        var current: Throwable? = throwable
        while (current != null) {
            if (current is FirebaseFirestoreException) return current
            current = current.cause
        }
        return throwable
    }
}
