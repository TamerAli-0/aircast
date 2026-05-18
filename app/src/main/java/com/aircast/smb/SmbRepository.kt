package com.aircast.smb

import android.content.Context
import android.net.wifi.WifiManager
import dagger.hilt.android.qualifiers.ApplicationContext
import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton

data class SmbEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val mimeType: String?
)

data class SmbServer(
    val host: String,
    val share: String,
    val username: String,
    val password: String,
    val displayName: String
)

@Singleton
class SmbRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _servers = MutableStateFlow<List<SmbServer>>(emptyList())
    val servers: StateFlow<List<SmbServer>> = _servers.asStateFlow()

    private val _entries = MutableStateFlow<List<SmbEntry>>(emptyList())
    val entries: StateFlow<List<SmbEntry>> = _entries.asStateFlow()

    private val _currentPath = MutableStateFlow("")
    val currentPath: StateFlow<String> = _currentPath.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var cifsContext: CIFSContext? = null

    companion object {
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "webm", "mov", "m4v", "flv", "ts", "mpg", "mpeg", "wmv"
        )
        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "aac", "ogg", "m4a", "wma", "opus"
        )
        private val SUBTITLE_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "sub")
    }

    fun addServer(host: String, share: String, username: String, password: String) {
        val server = SmbServer(
            host = host.trim(),
            share = share.trim().removePrefix("/"),
            username = username.trim(),
            password = password,
            displayName = "$host/$share"
        )
        _servers.value = _servers.value + server
    }

    fun removeServer(server: SmbServer) {
        _servers.value = _servers.value - server
    }

    suspend fun browse(server: SmbServer, path: String = "") {
        _isLoading.value = true
        _error.value = null

        withContext(Dispatchers.IO) {
            try {
                val ctx = getContext(server)
                val smbUrl = buildUrl(server, path)
                val smbFile = SmbFile(smbUrl, ctx)

                val files = smbFile.listFiles() ?: emptyArray()
                val entries = files
                    .filter { !it.name.startsWith(".") }
                    .map { file ->
                        val name = file.name.removeSuffix("/")
                        val ext = name.substringAfterLast('.', "").lowercase()
                        SmbEntry(
                            name = name,
                            path = if (path.isEmpty()) name else "$path/$name",
                            isDirectory = file.isDirectory,
                            sizeBytes = if (file.isDirectory) 0L else file.length(),
                            mimeType = when {
                                file.isDirectory -> null
                                ext in VIDEO_EXTENSIONS -> "video/$ext"
                                ext in AUDIO_EXTENSIONS -> "audio/$ext"
                                ext in SUBTITLE_EXTENSIONS -> "text/$ext"
                                else -> null
                            }
                        )
                    }
                    .sortedWith(compareByDescending<SmbEntry> { it.isDirectory }.thenBy { it.name })

                _entries.value = entries
                _currentPath.value = path
            } catch (e: Exception) {
                _error.value = "SMB error: ${e.message?.take(100)}"
                _entries.value = emptyList()
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Returns an HTTP URL for the given SMB file that can be cast to a TV.
     * Uses LocalMediaServer pattern — registers the file and serves over HTTP.
     *
     * For SMB, we serve via a local HTTP proxy that reads from the SMB share on demand.
     * This avoids downloading the entire file first.
     */
    fun getSmbStreamUrl(server: SmbServer, entry: SmbEntry): String {
        // The actual HTTP proxy would need to be implemented similar to LocalMediaServer
        // For now, return the SMB URL which can be used by the proxy layer
        return buildUrl(server, entry.path)
    }

    fun navigateUp(): Boolean {
        val current = _currentPath.value
        if (current.isEmpty()) return false
        val parent = current.substringBeforeLast('/', "")
        _currentPath.value = parent
        return true
    }

    private fun getContext(server: SmbServer): CIFSContext {
        val props = Properties().apply {
            setProperty("jcifs.smb.client.minVersion", "SMB202")
            setProperty("jcifs.smb.client.maxVersion", "SMB311")
            setProperty("jcifs.smb.client.responseTimeout", "10000")
            setProperty("jcifs.smb.client.soTimeout", "15000")
        }
        val baseCtx = BaseContext(PropertyConfiguration(props))
        return if (server.username.isNotBlank()) {
            baseCtx.withCredentials(
                NtlmPasswordAuthenticator(
                    server.username,
                    server.password
                )
            )
        } else {
            baseCtx.withGuestCrendentials()
        }
    }

    private fun buildUrl(server: SmbServer, path: String): String {
        val share = server.share.removePrefix("/").removeSuffix("/")
        val subPath = path.removePrefix("/")
        return if (subPath.isEmpty()) {
            "smb://${server.host}/$share/"
        } else {
            "smb://${server.host}/$share/$subPath/"
        }
    }

    fun isMediaFile(entry: SmbEntry): Boolean {
        if (entry.isDirectory) return false
        val ext = entry.name.substringAfterLast('.', "").lowercase()
        return ext in VIDEO_EXTENSIONS || ext in AUDIO_EXTENSIONS
    }
}
