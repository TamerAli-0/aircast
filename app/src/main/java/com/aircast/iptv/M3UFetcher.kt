package com.aircast.iptv

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class M3UFetcher @Inject constructor(
    private val okHttpClient: OkHttpClient,
    @ApplicationContext private val context: Context
) {
    suspend fun fetchFromUrl(url: String): BufferedReader = withContext(Dispatchers.IO) {
        val response = okHttpClient.newCall(Request.Builder().url(url).build()).execute()
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        response.body!!.byteStream().bufferedReader()
        // Caller is responsible for closing the reader
    }

    fun openFromUri(uri: Uri): BufferedReader =
        context.contentResolver.openInputStream(uri)!!.bufferedReader()
}
