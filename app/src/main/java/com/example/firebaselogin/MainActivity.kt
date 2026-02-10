package com.example.firebaselogin

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.firebaselogin.ui.theme.FirebaseLoginTheme
import com.example.firebaselogin.ui.theme.LoginScreen
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val tag = "MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(tag, "onCreate called")

        setContent {
            FirebaseLoginTheme {
                MainAppContent()
            }
        }
    }
}

@Composable
private fun MainAppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }

    val reqLogin = remember {
        Log.d("MainAppContent", "Creating ReqLogin instance")
        ReqLogin(context) { user ->
            Log.d("MainAppContent", "Auth state changed: ${user?.email ?: "null"}")
            currentUser = user
        }
    }

    LaunchedEffect(Unit) {
        Log.d("MainAppContent", "LaunchedEffect: Checking current user")
        reqLogin.onStart()
    }

    LoginScreen(
        user = currentUser,
        onSignOutClick = {
            Log.d("MainAppContent", "Sign out clicked")
            scope.launch {
                reqLogin.signOut()
            }
        },
        onSignInClick = {
            Log.d("MainAppContent", "Sign in clicked")
            scope.launch {
                reqLogin.signWithGoogle()
            }
        }
    )
}