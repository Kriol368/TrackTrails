package com.tracktrails.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tracktrails.data.repository.MusicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MusicRepository(application)

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            try {
                val assignments = repository.getAllAssignments()
                val songs = repository.getAllSongs()
                _uiState.value = UiState.Success(assignments, songs)
            } catch (e: Exception) {
                _uiState.value = UiState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun refreshData() {
        loadData()
    }
}

sealed class UiState {
    object Loading : UiState()
    data class Success(val assignments: List<Any>, val songs: List<Any>) : UiState()
    data class Error(val message: String) : UiState()
}