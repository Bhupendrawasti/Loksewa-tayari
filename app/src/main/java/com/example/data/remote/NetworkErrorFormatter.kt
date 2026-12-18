package com.example.data.remote

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object NetworkErrorFormatter {
    const val CONNECT_TO_NETWORK_MESSAGE = "Please connect to the network to sync data."

    fun isConnectivityError(throwable: Throwable?): Boolean {
        var current = throwable
        while (current != null) {
            if (current is UnknownHostException ||
                current is ConnectException ||
                current is SocketTimeoutException ||
                current is NoRouteToHostException ||
                current is SSLException ||
                current is IOException
            ) {
                return true
            }
            if (looksLikeConnectivityText(current.message)) {
                return true
            }
            current = current.cause
        }
        return false
    }

    fun looksLikeConnectivityText(message: String?): Boolean {
        val msg = message.orEmpty()
        if (msg.isBlank()) return false
        return msg.contains("Unable to resolve host", ignoreCase = true) ||
            msg.contains("No address associated", ignoreCase = true) ||
            msg.contains("Failed to connect", ignoreCase = true) ||
            msg.contains("Network is unreachable", ignoreCase = true) ||
            msg.contains("Software caused connection abort", ignoreCase = true) ||
            msg.contains("Connection reset", ignoreCase = true) ||
            msg.contains("Connection refused", ignoreCase = true) ||
            msg.contains("timeout", ignoreCase = true) ||
            msg.contains("Unable to reach", ignoreCase = true) ||
            msg.contains("bhupendrawasti.com.np", ignoreCase = true) ||
            msg.contains("blogspot.com", ignoreCase = true)
    }

    fun userMessage(
        throwable: Throwable?,
        fallback: String = CONNECT_TO_NETWORK_MESSAGE
    ): String {
        if (throwable == null || isConnectivityError(throwable)) {
            return CONNECT_TO_NETWORK_MESSAGE
        }
        return fallback
    }

    fun sanitizeStoredMessage(stored: String?): String {
        if (stored.isNullOrBlank() || looksLikeConnectivityText(stored)) {
            return CONNECT_TO_NETWORK_MESSAGE
        }
        return if (stored.contains("http", ignoreCase = true) ||
            stored.contains("Sync failed", ignoreCase = true) ||
            stored.contains("Sync error", ignoreCase = true) ||
            stored.contains("Exception", ignoreCase = true)
        ) {
            CONNECT_TO_NETWORK_MESSAGE
        } else {
            stored
        }
    }
}
