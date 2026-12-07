package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

sealed interface OtpFlowState {
    data object Idle : OtpFlowState
    data class Sending(val maskedPhone: String) : OtpFlowState
    data class CodeSent(
        val verificationId: String,
        val phoneE164: String,
        val maskedPhone: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken?
    ) : OtpFlowState
    data class AutoVerified(val credential: PhoneAuthCredential, val maskedPhone: String) : OtpFlowState
    data object Verifying : OtpFlowState
    data class Error(val message: String) : OtpFlowState
}

/**
 * Real Firebase Phone Authentication SMS OTP helper for Forgot-Password verification.
 * Uses `firebaseUser.updatePhoneNumber(credential)` so the user's Google Sign-In UID
 * and Cloud Firestore ownership remain intact while Firebase verifies the SMS OTP.
 */
object PhoneOtpAuthHelper {

    fun normalizeIndianPhoneE164(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 && digits.first() in '6'..'9' -> "+91$digits"
            digits.length == 12 && digits.startsWith("91") -> "+$digits"
            raw.trim().startsWith("+") && digits.length in 10..15 -> "+$digits"
            else -> null
        }
    }

    fun maskPhone(e164: String): String {
        if (e164.length <= 4) return e164
        val prefix = e164.take(3)
        val suffix = e164.takeLast(4)
        return "$prefix ******$suffix"
    }

    fun findActivity(context: Context): Activity? {
        var cur = context
        while (cur is ContextWrapper) {
            if (cur is Activity) return cur
            cur = cur.baseContext
        }
        return null
    }

    fun sendVerificationOtp(
        activity: Activity,
        phoneE164: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        onStateChange: (OtpFlowState) -> Unit
    ) {
        val masked = maskPhone(phoneE164)
        onStateChange(OtpFlowState.Sending(masked))

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                onStateChange(OtpFlowState.AutoVerified(credential, masked))
            }

            override fun onVerificationFailed(e: FirebaseException) {
                val msg = formatFirebaseOtpError(e)
                onStateChange(OtpFlowState.Error(msg))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onStateChange(
                    OtpFlowState.CodeSent(
                        verificationId = verificationId,
                        phoneE164 = phoneE164,
                        maskedPhone = masked,
                        resendToken = token
                    )
                )
            }
        }

        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(phoneE164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }

        try {
            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        } catch (e: Exception) {
            onStateChange(OtpFlowState.Error(formatFirebaseOtpError(e)))
        }
    }

    suspend fun verifyOtpCredential(credential: PhoneAuthCredential): Result<Unit> {
        val currentUser = Firebase.auth.currentUser
        return try {
            if (currentUser != null) {
                currentUser.updatePhoneNumber(credential).await()
            } else {
                // Verify real SMS OTP directly with Firebase Auth, then immediately clear the temporary phone session
                Firebase.auth.signInWithCredential(credential).await()
                Firebase.auth.signOut()
            }
            Result.success(Unit)
        } catch (e: FirebaseAuthException) {
            if (currentUser == null) {
                runCatching { Firebase.auth.signOut() }
            }
            // If this mobile number is already linked to another Firebase account while updating, OTP itself was valid
            if (e.errorCode == "ERROR_CREDENTIAL_ALREADY_IN_USE") {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException(formatFirebaseOtpError(e)))
            }
        } catch (e: Exception) {
            if (currentUser == null) {
                runCatching { Firebase.auth.signOut() }
            }
            Result.failure(IllegalStateException(formatFirebaseOtpError(e)))
        }
    }

    private fun formatFirebaseOtpError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        return when {
            code == "ERROR_OPERATION_NOT_ALLOWED" || raw.contains("operation is not allowed", ignoreCase = true) || raw.contains("not enabled", ignoreCase = true) ->
                "SMS OTP requires Phone Sign-In to be enabled in Firebase Console (Project: gen-lang-client-0514959902 → Authentication → Sign-in method → Enable Phone)."
            code == "ERROR_INVALID_VERIFICATION_CODE" ->
                "Invalid 6-digit OTP code. Please check the SMS and try again."
            code == "ERROR_SESSION_EXPIRED" ->
                "OTP has expired. Please tap Resend OTP."
            raw.contains("TOO_MANY_REQUESTS", ignoreCase = true) || raw.contains("blocked all requests", ignoreCase = true) ->
                "Too many OTP attempts for this device. Please wait a few minutes and try again."
            else -> raw.ifBlank { "Unable to verify mobile OTP. Please check your network and Firebase Phone Auth setup." }
        }
    }
}
