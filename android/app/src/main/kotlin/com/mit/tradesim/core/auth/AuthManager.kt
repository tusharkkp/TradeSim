package com.mit.tradesim.core.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _isDevMode = MutableStateFlow(false)
    val isDevMode: StateFlow<Boolean> = _isDevMode.asStateFlow()

    private val _idToken = MutableStateFlow<String?>(null)
    val idToken: StateFlow<String?> = _idToken.asStateFlow()

    private var isInitialized = false

    fun init() {
        if (isInitialized) return
        try {
            val auth = FirebaseAuth.getInstance()
            firebaseAuth = auth
            _currentUser.value = auth.currentUser

            auth.addAuthStateListener { updatedAuth ->
                val user = updatedAuth.currentUser
                _currentUser.value = user
                if (user != null) {
                    _isDevMode.value = false
                }
                scope.launch {
                    refreshIdToken(user)
                }
            }
            isInitialized = true
        } catch (e: Exception) {
            // Gracefully handle if Google Play services / Firebase not yet ready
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
            token
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun signIn(email: String, pass: String): Result<FirebaseUser> {
        return try {
            val auth = firebaseAuth ?: FirebaseAuth.getInstance().also { firebaseAuth = it }
            val authResult = auth.signInWithEmailAndPassword(email.trim(), pass).await()
            val user = authResult.user ?: throw IllegalStateException("User not found after sign in")
            _isDevMode.value = false
            refreshIdToken(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUp(email: String, pass: String): Result<FirebaseUser> {
        return try {
            val auth = firebaseAuth ?: FirebaseAuth.getInstance().also { firebaseAuth = it }
            val authResult = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
            val user = authResult.user ?: throw IllegalStateException("User not found after sign up")
            _isDevMode.value = false
            refreshIdToken(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signInDevMode() {
        _isDevMode.value = true
        _idToken.value = "mock_token_dev_user"
    }

    fun signOut() {
        try {
            firebaseAuth?.signOut()
            _currentUser.value = null
            _idToken.value = null
            _isDevMode.value = false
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
