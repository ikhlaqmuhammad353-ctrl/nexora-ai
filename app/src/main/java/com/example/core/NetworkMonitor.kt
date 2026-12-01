package com.example.core

import android.content.Context
import com.example.data.local.LocalDataRepository

fun interface NetworkMonitor {
    fun isOnline(): Boolean
}

class AndroidNetworkMonitor(
    private val context: Context
) : NetworkMonitor {
    override fun isOnline(): Boolean = LocalDataRepository.isNetworkAvailable(context)
}
