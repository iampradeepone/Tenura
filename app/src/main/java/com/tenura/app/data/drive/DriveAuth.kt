package com.tenura.app.data.drive

import android.accounts.Account
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import java.security.MessageDigest
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Permission to use the app's private Google Drive folder (scope drive.appdata — the app can't see any other
 * Drive files). The first time, Google shows an account picker and consent screen ([AuthorizationResult.hasResolution]);
 * after that, tokens come silently, which is what lets the nightly backup run in the background.
 */
object DriveAuth {
    const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"

    fun request(account: String?): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SCOPE)))
            .apply { if (!account.isNullOrBlank()) setAccount(Account(account, "com.google")) }
            .build()

    suspend fun authorize(context: Context, account: String?): AuthorizationResult = suspendCancellableCoroutine { cont ->
        Identity.getAuthorizationClient(context).authorize(request(account))
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    /** Reads the result after the consent screen closes. */
    fun fromIntent(context: Context, data: Intent?): AuthorizationResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)

    /** Google's status code behind a failed sign-in, if it gave one. */
    fun statusCode(error: Throwable?): Int? = (error as? ApiException)?.statusCode

    /**
     * Plain words for why connecting failed. [resultCode] is what Google's screen returned; [error] is what reading
     * its result threw. A setup problem (this build's package or signing key isn't registered in Google Cloud) is
     * by far the most common reason the account picker closes and nothing happens.
     */
    fun failureMessage(resultCode: Int, error: Throwable?): String = when (val code = statusCode(error)) {
        CommonStatusCodes.DEVELOPER_ERROR ->
            "Google didn't accept this app's sign-in setup (code 10). The package name or signing key of this build " +
                "isn't registered as an Android client in Google Cloud. Check the details below."
        CommonStatusCodes.NETWORK_ERROR -> "Couldn't reach Google. Check the internet connection and try again."
        CommonStatusCodes.CANCELED, 12501 -> "Google Drive wasn't connected: Google's screen was closed before access was allowed."
        CommonStatusCodes.INTERNAL_ERROR ->
            "Google couldn't finish the sign-in (code 8)" + googleSays(error) + ". This usually means the Google Cloud " +
                "setup isn't complete (consent screen, Drive API, test user or Android client), or Google Play services " +
                "needs an update. Check the details below."
        null -> if (resultCode == Activity.RESULT_CANCELED)
            "Google Drive wasn't connected. If you chose an account and nothing else appeared, this build's sign-in " +
                "setup probably isn't registered in Google Cloud. Check the details below."
        else "Google Drive wasn't connected."
        else -> "Google Drive wasn't connected (Google code $code)" + googleSays(error) + "."
    }

    /** Google's own words for the failure, e.g. ": Developer console is not set up correctly". */
    private fun googleSays(error: Throwable?): String {
        val api = error as? ApiException ?: return ""
        val text = (api.status.statusMessage ?: api.message.orEmpty().substringAfter(": ", "")).trim()
        return if (text.isEmpty() || text.all { it.isDigit() }) "" else ": $text"
    }

    /** True when showing this build's package and signing fingerprint would help fix the problem. */
    fun isSetupProblem(resultCode: Int, error: Throwable?): Boolean = when (statusCode(error)) {
        CommonStatusCodes.DEVELOPER_ERROR, CommonStatusCodes.INTERNAL_ERROR -> true
        null -> resultCode == Activity.RESULT_CANCELED
        else -> false
    }

    /** What to register in Google Cloud › Clients › Android: this build's package name and signing SHA-1. */
    fun setupDetails(context: Context): String =
        "Package name: ${context.packageName}\nSHA-1: ${signingSha1(context) ?: "unknown"}"

    @Suppress("DEPRECATION")
    fun signingSha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val cert = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            (if (info?.hasMultipleSigners() == true) info.apkContentsSigners else info?.signingCertificateHistory)?.firstOrNull()
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()
        } ?: return@runCatching null
        MessageDigest.getInstance("SHA-1").digest(cert.toByteArray()).joinToString(":") { "%02X".format(it) }
    }.getOrNull()
}
