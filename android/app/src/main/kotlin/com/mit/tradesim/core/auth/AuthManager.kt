package com.mit.tradesim.core.auth

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

object AuthManager {
    private val scope = CoroutineScope(Dispatchers.IO)
    private var firebaseAuth: FirebaseAuth? = null
    private var sharedPrefs: SharedPreferences? = null

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _userName = MutableStateFlow("Trader")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _userEmail = MutableStateFlow("trader@tradesim.com")
    val userEmail: StateFlow<String> = _userEmail.asStateFlow()

    private val _isDevMode = MutableStateFlow(false)
    val isDevMode: StateFlow<Boolean> = _isDevMode.asStateFlow()

    private val _idToken = MutableStateFlow<String?>(null)
    val idToken: StateFlow<String?> = _idToken.asStateFlow()

    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return
        try {
            val prefs = context.applicationContext.getSharedPreferences("tradesim_auth_prefs", Context.MODE_PRIVATE)
            sharedPrefs = prefs

            val auth = FirebaseAuth.getInstance()
            firebaseAuth = auth
            val fbUser = auth.currentUser
            _currentUser.value = fbUser

            if (fbUser != null) {
                _isLoggedIn.value = true
                _userName.value = fbUser.displayName ?: fbUser.email?.substringBefore("@") ?: "Trader"
                _userEmail.value = fbUser.email ?: "trader@tradesim.com"
                _isDevMode.value = false
                scope.launch { refreshIdToken(fbUser) }
            } else if (prefs.getBoolean("is_logged_in", false)) {
                _isLoggedIn.value = true
                _userName.value = prefs.getString("user_name", "Trader") ?: "Trader"
                _userEmail.value = prefs.getString("user_email", "dev_trader@tradesim.com") ?: "dev_trader@tradesim.com"
                _isDevMode.value = prefs.getBoolean("is_dev_mode", true)
                _idToken.value = prefs.getString("id_token", "mock_token_dev_user")
            } else {
                _isLoggedIn.value = false
            }

            auth.addAuthStateListener { updatedAuth ->
                val user = updatedAuth.currentUser
                _currentUser.value = user
                if (user != null) {
                    _isLoggedIn.value = true
                    _isDevMode.value = false
                    _userName.value = user.displayName ?: user.email?.substringBefore("@") ?: "Trader"
                    _userEmail.value = user.email ?: "trader@tradesim.com"
                    sharedPrefs?.edit()
                        ?.putBoolean("is_logged_in", true)
                        ?.putString("user_name", _userName.value)
                        ?.putString("user_email", _userEmail.value)
                        ?.putBoolean("is_dev_mode", false)
                        ?.apply()
                    scope.launch { refreshIdToken(user) }
                }
            }
            isInitialized = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun refreshIdToken(user: FirebaseUser? = firebaseAuth?.currentUser): String? {
        if (user == null) {
            if (!_isDevMode.value) {
                _idToken.value = null
            }
            return null
        }
        return try {
            val result = user.getIdToken(false).await()
            val token = result.token
            _idToken.value = token
            _isDevMode.value = false
            sharedPrefs?.edit()?.putString("id_token", token)?.apply()
            token
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun createProfileWithFirebase(name: String, email: String, pass: String): Result<FirebaseUser> {
        return try {
            val auth = firebaseAuth ?: FirebaseAuth.getInstance().also { firebaseAuth = it }
            val authResult = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            val user = authResult.user ?: throw IllegalStateException("User creation failed")

            // Update display name
            try {
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(name.trim())
                    .build()
                user.updateProfile(profileUpdates).await()
            } catch (ignored: Exception) {}

            _currentUser.value = user
            _userName.value = name.trim().ifEmpty { email.substringBefore("@") }
            _userEmail.value = email.trim()
            _isDevMode.value = false
            _isLoggedIn.value = true

            sharedPrefs?.edit()
                ?.putBoolean("is_logged_in", true)
                ?.putString("user_name", _userName.value)
                ?.putString("user_email", _userEmail.value)
                ?.putBoolean("is_dev_mode", false)
                ?.apply()

            refreshIdToken(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithFirebase(email: String, pass: String): Result<FirebaseUser> {
        return try {
            val auth = firebaseAuth ?: FirebaseAuth.getInstance().also { firebaseAuth = it }
            val authResult = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val user = authResult.user ?: throw IllegalStateException("User not found after sign in")
            _currentUser.value = user
            _userName.value = user.displayName ?: user.email?.substringBefore("@") ?: "Trader"
            _userEmail.value = user.email ?: email.trim()
            _isDevMode.value = false
            _isLoggedIn.value = true

            sharedPrefs?.edit()
                ?.putBoolean("is_logged_in", true)
                ?.putString("user_name", _userName.value)
                ?.putString("user_email", _userEmail.value)
                ?.putBoolean("is_dev_mode", false)
                ?.apply()

            refreshIdToken(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUp(email: String, pass: String): Result<FirebaseUser> =
        createProfileWithFirebase(name = email.substringBefore("@"), email = email, pass = pass)

    suspend fun signIn(email: String, pass: String): Result<FirebaseUser> =
        signInWithFirebase(email = email, pass = pass)

    fun signInDevMode(name: String = "Dev Trader", email: String = "trader@tradesim.com") =
        createGuestOrDevProfile(name = name, email = email)

    fun createGuestOrDevProfile(name: String = "Dev Trader", email: String = "trader@tradesim.com") {
        val cleanName = name.trim().ifEmpty { "Dev Trader" }
        val cleanEmail = email.trim().ifEmpty { "trader@tradesim.com" }
        val token = "mock_token_" + cleanEmail.replace("@", "_").replace(".", "_")

        _isDevMode.value = true
        _isLoggedIn.value = true
        _userName.value = cleanName
        _userEmail.value = cleanEmail
        _idToken.value = token

        sharedPrefs?.edit()
            ?.putBoolean("is_logged_in", true)
            ?.putString("user_name", cleanName)
            ?.putString("user_email", cleanEmail)
            ?.putBoolean("is_dev_mode", true)
            ?.putString("id_token", token)
            ?.apply()
    }

    fun signOut(database: com.mit.tradesim.core.database.TradeSimDatabase? = null) {
        try {
            firebaseAuth?.signOut()
            sharedPrefs?.edit()?.clear()?.apply()
            _currentUser.value = null
            _idToken.value = null
            _isDevMode.value = false
            _isLoggedIn.value = false
            _userName.value = "Trader"
            _userEmail.value = ""

            // Clear room cache so next user starts clean
            database?.let { db ->
                scope.launch {
                    try {
                        db.clearAllTables()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getAuthHeader(): String {
        val token = _idToken.value
        return if (!token.isNullOrBlank()) {
            "Bearer $token"
        } else {
            "Bearer mock_token_dev_user"
        }
    }
}
