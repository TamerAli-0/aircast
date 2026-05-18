package com.spotify.protocol.client

interface Subscription<T> {
    fun setEventCallback(callback: (T) -> Unit): Subscription<T>?
    fun setErrorCallback(callback: (Throwable) -> Unit): Subscription<T>?
    fun cancel()
}

interface CallResult<T> {
    fun setResultCallback(callback: (T) -> Unit): CallResult<T>
    fun setErrorCallback(callback: (Throwable) -> Unit): CallResult<T>
}
