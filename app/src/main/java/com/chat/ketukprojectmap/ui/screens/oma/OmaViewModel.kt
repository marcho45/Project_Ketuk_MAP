package com.chat.ketukprojectmap.ui.screens.oma

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chat.ketukprojectmap.KetukApplication
import com.chat.ketukprojectmap.data.sync.SyncDisplayStatus
import com.chat.ketukprojectmap.data.sync.SyncUiState
import com.chat.ketukprojectmap.ui.components.QrBitmapGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OmaPairingUiState(
    val isClaiming: Boolean = false,
    val isPaired: Boolean = false,
    val pairedElderId: String? = null,
    val errorMessage: String? = null
)

class OmaViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val isDemo = com.chat.ketukprojectmap.BuildConfig.DEMO_MODE
    private val appContainer = (application as? KetukApplication)?.appContainer
    private val repository = appContainer?.repository
    private val networkMonitor = appContainer?.networkMonitor

    private val _pairingState = MutableStateFlow(OmaPairingUiState())
    val pairingState: StateFlow<OmaPairingUiState> = _pairingState.asStateFlow()

    val syncUiState: StateFlow<SyncUiState> =
        if (!isDemo && repository != null) {
            repository.syncUiState
        } else {
            MutableStateFlow(SyncUiState(isOnline = true, status = SyncDisplayStatus.SYNCED)).asStateFlow()
        }

    fun clearPairingError() {
        _pairingState.update { it.copy(errorMessage = null) }
    }

    /**
     * Mengklaim kode pairing dari hasil scan QR (`ketuk://pair?code=KETUK-XXXXXX`) atau input manual.
     * Setelah berhasil, `activeElderId` disimpan di DataStore dan sinkronisasi langsung dijalankan.
     */
    fun claimPairingCode(
        rawQrOrCode: String,
        onSuccess: () -> Unit
    ) {
        if (isDemo || repository == null) {
            onSuccess()
            return
        }
        val current = _pairingState.value
        if (current.isClaiming || current.isPaired) return

        val normalizedCode = extractOrNormalizeCode(rawQrOrCode)
        if (normalizedCode == null) {
            _pairingState.update {
                it.copy(
                    errorMessage = "Format QR tidak dikenali. Pindai QR Ketuk dari HP Wali atau masukkan kode KETUK-XXXXXX."
                )
            }
            return
        }

        if (networkMonitor?.isOnline?.value == false) {
            _pairingState.update {
                it.copy(
                    errorMessage = "Tidak ada koneksi internet. Hubungkan internet untuk menghubungkan perangkat."
                )
            }
            return
        }

        viewModelScope.launch {
            _pairingState.update { it.copy(isClaiming = true, errorMessage = null) }
            try {
                val prefs = repository.getCachedUserPreferences()
                val userId = prefs.userId
                if (userId.isNullOrBlank()) {
                    _pairingState.update {
                        it.copy(
                            isClaiming = false,
                            errorMessage = "Sesi akun tidak ditemukan. Silakan masuk kembali."
                        )
                    }
                    return@launch
                }

                val claimed = repository.claimPairingCode(
                    code = normalizedCode,
                    userId = userId
                )

                if (claimed == null) {
                    _pairingState.update {
                        it.copy(
                            isClaiming = false,
                            errorMessage = "Kode tidak valid, sudah digunakan, atau kedaluwarsa. Minta kode baru ke Wali."
                        )
                    }
                    return@launch
                }

                // Pastikan data elder & profil terbaru tersinkron ke Room
                runCatching { repository.triggerSyncNow() }

                _pairingState.update {
                    it.copy(
                        isClaiming = false,
                        isPaired = true,
                        pairedElderId = claimed.elderId,
                        errorMessage = null
                    )
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase()
                val friendly = if ("network" in msg || "unable to resolve" in msg || "timeout" in msg || "connect" in msg) {
                    "Koneksi terputus saat pairing. Periksa internet lalu coba lagi."
                } else {
                    "Gagal menghubungkan perangkat. Pastikan kode masih berlaku lalu coba lagi."
                }
                _pairingState.update {
                    it.copy(
                        isClaiming = false,
                        errorMessage = friendly
                    )
                }
            }
        }
    }

    private fun extractOrNormalizeCode(raw: String): String? {
        QrBitmapGenerator.extractPairingCode(raw)?.let { return it }
        val clean = raw.trim().uppercase().replace(" ", "")
        return if (clean.matches(Regex("[A-Z0-9]{6}"))) {
            "KETUK-$clean"
        } else {
            null
        }
    }
}
