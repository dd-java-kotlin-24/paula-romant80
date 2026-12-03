/*
 *  Copyright 2026 CNM Ingenuity, Inc.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package edu.cnm.deepdive.paula.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import edu.cnm.deepdive.paula.model.entity.User
import edu.cnm.deepdive.paula.service.UserRepository
import jakarta.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel managing active user account session and multi-user profile switching.
 */
@HiltViewModel
class UserViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _throwable = MutableLiveData<Throwable>()
    val throwable: LiveData<Throwable> get() = _throwable

    private val _needsSetup = MutableStateFlow(false)
    val needsSetup: StateFlow<Boolean> = _needsSetup.asStateFlow()

    private val _signedOut = MutableStateFlow(false)
    val signedOut: StateFlow<Boolean> = _signedOut.asStateFlow()

    val users: StateFlow<List<User>> = userRepository.getAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    fun setCurrentUser(user: User?) {
        _currentUser.value = user
        if (user != null) {
            _signedOut.value = false
            _needsSetup.value = false
        }
    }

    fun loadActive(oauthKey: String, fallbackOauthKey: String) {
        viewModelScope.launch {
            try {
                val all = userRepository.getAll().first()
                when {
                    all.isEmpty() -> _needsSetup.value = true
                    all.size > 1 || all.any { !it.pinHash.isNullOrBlank() } -> signOut()
                    else -> {
                        val user = all.firstOrNull { it.oauthKey == oauthKey }
                            ?: all.firstOrNull { it.oauthKey == fallbackOauthKey }
                            ?: all.first()
                        setCurrentUser(user)
                    }
                }
            } catch (e: Throwable) {
                _throwable.postValue(e)
            }
        }
    }

    fun signOut() {
        _currentUser.value = null
        _signedOut.value = true
    }

    fun loadOrCreate(
        oauthKey: String,
        displayName: String,
        isChildMode: Boolean = false,
        pinHash: String? = null,
        onLoaded: ((User) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val user = userRepository.getOrCreate(oauthKey, displayName, isChildMode, pinHash)
                _currentUser.value = user
                _signedOut.value = false
                _needsSetup.value = false
                onLoaded?.invoke(user)
            } catch (e: Throwable) {
                _throwable.postValue(e)
            }
        }
    }

    fun saveUser(user: User, onSaved: ((User) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                val updated = userRepository.save(user)
                if (_currentUser.value?.id == updated.id) {
                    _currentUser.value = updated
                }
                onSaved?.invoke(updated)
            } catch (e: Throwable) {
                _throwable.postValue(e)
            }
        }
    }

    fun transferPrimary(
        currentPrimary: User,
        newPrimary: User,
        deleteCurrent: Boolean,
        onDone: (() -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val (promoted, demoted) = userRepository.transferPrimary(
                    currentPrimary, newPrimary, deleteCurrent
                )
                setCurrentUser(demoted ?: promoted)
                onDone?.invoke()
            } catch (e: Throwable) {
                _throwable.postValue(e)
            }
        }
    }

    fun resetAll(onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            try {
                userRepository.removeAll()
                _currentUser.value = null
                _signedOut.value = false
                _needsSetup.value = true
                onDone?.invoke()
            } catch (e: Throwable) {
                _throwable.postValue(e)
            }
        }
    }

    fun deleteUser(user: User, fallback: User?, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            try {
                userRepository.remove(user)
                if (_currentUser.value?.id == user.id && fallback != null) {
                    _currentUser.value = fallback
                }
                onDeleted?.invoke()
            } catch (e: Throwable) {
                _throwable.postValue(e)
            }
        }
    }

}
