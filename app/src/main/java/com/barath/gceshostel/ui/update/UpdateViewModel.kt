package com.barath.gceshostel.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.data.cloud.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val apiService: ApiService
) : ViewModel() {

    private val _updateRequired = MutableStateFlow(false)
    val updateRequired = _updateRequired.asStateFlow()

    fun checkForUpdates() {
        viewModelScope.launch {
            try {
                // Fetch the config response directly from the new simple endpoint
                val response = apiService.getUpdateConfig()
                val targetVersion = response.min_required_minor
                val currentVersion = BuildConfig.VERSION_NAME
                
                val (currentMajor, currentMinor) = parseVersion(currentVersion)
                val (targetMajor, targetMinor) = parseVersion(targetVersion)
                
                if (currentMajor < targetMajor || (currentMajor == targetMajor && currentMinor < targetMinor)) {
                    _updateRequired.value = true
                }
            } catch (e: Exception) {
                // Ignore network errors so we don't break the app if the internet is down 
                // or if the servers are temporarily unreachable.
            }
        }
    }

    private fun parseVersion(version: String): Pair<Int, Int> {
        val parts = version.split(".")
        return Pair(
            parts.getOrNull(0)?.toIntOrNull() ?: 1,
            parts.getOrNull(1)?.toIntOrNull() ?: 0
        )
    }
}
