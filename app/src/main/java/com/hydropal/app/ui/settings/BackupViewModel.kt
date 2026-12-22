package com.hydropal.app.ui.settings

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hydropal.app.HydroPalApplication
import com.hydropal.app.data.Backup
import com.hydropal.app.data.BackupException
import com.hydropal.app.data.BackupFormat
import com.hydropal.app.data.Hydration
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [toRestore] is a checked file waiting for the user's yes. */
data class BackupState(val message: String? = null, val failed: Boolean = false, val toRestore: Backup? = null)

class BackupViewModel(private val hydration: Hydration, private val files: ContentResolver) : ViewModel() {
    private val _state = MutableStateFlow(BackupState())
    val state: StateFlow<BackupState> = _state.asStateFlow()

    fun save(file: Uri) = run("The backup could not be saved. Try another folder.") {
        val text = withContext(Dispatchers.Default) { BackupFormat.write(hydration.backup()) }
        withContext(Dispatchers.IO) {
            val output = files.openOutputStream(file, "wt") ?: throw IOException("No output stream")
            output.use { it.write(text.toByteArray()) }
        }
        BackupState("Backup saved.")
    }

    fun open(file: Uri) = run("The file could not be opened.") {
        val text = withContext(Dispatchers.IO) {
            val input = files.openInputStream(file) ?: throw IOException("No input stream")
            input.use { stream ->
                val bytes = stream.readNBytesCompat(MAX_BYTES + 1)
                if (bytes.size > MAX_BYTES) throw BackupException("This file is too big to be a HydroPal backup.")
                bytes.decodeToString()
            }
        }
        BackupState(toRestore = withContext(Dispatchers.Default) { BackupFormat.read(text) })
    }

    fun confirmRestore() {
        val backup = _state.value.toRestore ?: return
        run("Restoring failed. Your data is unchanged.") {
            hydration.restore(backup)
            BackupState("Backup restored.")
        }
    }

    fun cancelRestore() {
        _state.value = BackupState()
    }

    fun deleteEverything() = run("The data could not be deleted.") {
        hydration.deleteEverything()
        BackupState()
    }

    private fun run(failure: String, action: suspend () -> BackupState) {
        viewModelScope.launch {
            _state.value = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                BackupState(e.message, failed = true)
            } catch (e: Exception) {
                Log.e("HydroPalBackup", failure, e)
                BackupState(failure, failed = true)
            } catch (e: StackOverflowError) {
                BackupState("This file is damaged.", failed = true)
            } catch (e: OutOfMemoryError) {
                BackupState("This file is damaged or too big.", failed = true)
            }
        }
    }

    /** InputStream.readNBytes needs Android 13. */
    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (output.size() < limit) {
            val count = read(buffer, 0, minOf(buffer.size, limit - output.size()))
            if (count < 0) break
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    companion object {
        private const val MAX_BYTES = 20 * 1024 * 1024

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as HydroPalApplication
                BackupViewModel(app.container.hydration, app.contentResolver)
            }
        }
    }
}
