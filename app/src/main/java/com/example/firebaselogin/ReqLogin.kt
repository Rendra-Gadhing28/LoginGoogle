package com.example.firebaselogin

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CustomCredential
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID

class ReqLogin(
    private val baseContext: Context,
    private val onAuthStateChanged: (FirebaseUser?) -> Unit
) {
    private val tag = "ReqLogin"
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val credentialManager = CredentialManager.create(baseContext)

    suspend fun signWithGoogle() {
        try {
            Log.d(tag, "Starting Google Sign-In...")

            // Generate nonce untuk keamanan
            val ranNonce = UUID.randomUUID().toString()
            val bytes = ranNonce.toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest(bytes)
            val hashedNonce = digest.fold("") { str, it -> str + "%02x".format(it) }

            Log.d(tag, "Nonce generated: $hashedNonce")

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(baseContext.getString(R.string.default_web_client_id))
                .setNonce(hashedNonce)
                .setAutoSelectEnabled(true)
                .build()

            Log.d(tag, "GoogleIdOption built successfully")

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            Log.d(tag, "GetCredentialRequest built, calling credentialManager...")

            val result = credentialManager.getCredential(
                request = request,
                context = baseContext
            )

            Log.d(tag, "Credential received, handling sign-in...")
            handleSignIn(result)

        } catch (e: GetCredentialCancellationException) {
            Log.e(tag, "User cancelled the sign-in flow")
        } catch (e: NoCredentialException) {
            Log.e(tag, "No credential available: ${e.message}", e)
        } catch (e: GetCredentialException) {
            Log.e(tag, "Get credential exception: ${e.message}", e)
        } catch (e: Exception) {
            Log.e(tag, "Unexpected error during sign-in: ${e.message}", e)
            e.printStackTrace()
        }
    }

    fun onStart() {
        Log.d(tag, "Checking current user...")
        val currentUser = auth.currentUser
        if (currentUser != null) {
            Log.d(tag, "User already logged in: ${currentUser.email}")
        } else {
            Log.d(tag, "No user logged in")
        }
        updateUI(currentUser)
    }

    private suspend fun handleSignIn(result: GetCredentialResponse) {
        Log.d(tag, "Handling sign-in result...")
        val credential = result.credential

        when {
            credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL -> {
                try {
                    Log.d(tag, "Custom credential received, creating GoogleIdTokenCredential...")
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    Log.d(tag, "ID Token retrieved, signing in with Firebase...")
                    firebaseAuthWithGoogle(googleIdTokenCredential.idToken)
                } catch (e: Exception) {
                    Log.e(tag, "Error creating GoogleIdTokenCredential: ${e.message}", e)
                }
            }
            else -> {
                Log.w(tag, "Unexpected credential type: ${credential.type}")
            }
        }
    }

    private suspend fun firebaseAuthWithGoogle(idToken: String) {
        try {
            Log.d(tag, "Creating Firebase credential...")
            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)

            Log.d(tag, "Signing in with Firebase...")
            val authResult = auth.signInWithCredential(firebaseCredential).await()

            val user = authResult.user
            if (user != null) {
                Log.d(tag, "✅ Sign-in successful!")
                Log.d(tag, "User email: ${user.email}")
                Log.d(tag, "User name: ${user.displayName}")
                Log.d(tag, "User UID: ${user.uid}")
                updateUI(user)
            } else {
                Log.e(tag, "❌ Sign-in failed: user is null")
                updateUI(null)
            }

        } catch (e: Exception) {
            Log.e(tag, "❌ Firebase authentication failed: ${e.message}", e)
            e.printStackTrace()
            updateUI(null)
        }
    }

    suspend fun signOut() {
        try {
            Log.d(tag, "Signing out...")
            auth.signOut()

            val clearRequest = ClearCredentialStateRequest()
            credentialManager.clearCredentialState(clearRequest)

            updateUI(null)
            Log.d(tag, "✅ Sign-out successful")

        } catch (e: ClearCredentialException) {
            Log.e(tag, "Error clearing credentials: ${e.message}", e)
        } catch (e: Exception) {
            Log.e(tag, "Unexpected error during sign-out: ${e.message}", e)
        }
    }

    private fun updateUI(user: FirebaseUser?) {
        onAuthStateChanged(user)
        if (user != null) {
            Log.d(tag, "UI updated: User logged in - ${user.email}")
        } else {
            Log.d(tag, "UI updated: User logged out")
        }
    }
}