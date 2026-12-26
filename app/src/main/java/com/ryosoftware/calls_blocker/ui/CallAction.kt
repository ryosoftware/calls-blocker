package com.ryosoftware.calls_blocker.ui

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.ryosoftware.calls_blocker.Main.Companion.hasCallPhonePermission
import com.ryosoftware.calls_blocker.Main.Companion.hasTelephony
import com.ryosoftware.calls_blocker.Main.Companion.safeStartActivity

@Composable
fun rememberCallPhoneNumber(): (String) -> Unit {
    val context = LocalContext.current
    var pendingPhoneNumber by rememberSaveable { mutableStateOf<String?>(null) }

    fun startCall(phoneNumber: String, useDialer: Boolean) {
        val intent = Intent(
            if (useDialer) Intent.ACTION_DIAL else Intent.ACTION_CALL,
            "tel:$phoneNumber".toUri()
        )
        context.safeStartActivity(intent)
    }

    val callPhonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingPhoneNumber?.let { startCall(it, useDialer = !granted) }
        pendingPhoneNumber = null
    }

    return { phoneNumber ->
        if (context.hasTelephony()) {
            if (context.hasCallPhonePermission()) {
                startCall(phoneNumber, useDialer = false)
            } else {
                pendingPhoneNumber = phoneNumber
                callPhonePermissionLauncher.launch(Manifest.permission.CALL_PHONE)
            }
        }
    }
}
