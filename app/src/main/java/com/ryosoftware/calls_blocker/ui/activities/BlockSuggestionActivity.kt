package com.ryosoftware.calls_blocker.ui.activities

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import com.ryosoftware.calls_blocker.PhoneUtils
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.db.Action
import com.ryosoftware.calls_blocker.data.db.Type
import com.ryosoftware.calls_blocker.data.repository.NumberRepository
import com.ryosoftware.calls_blocker.ui.theme.CallsBlockerTheme
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BlockSuggestionActivity : ComponentActivity() {
    companion object {
        const val EXTRA_PHONE_NUMBER = "phone-number"
        const val EXTRA_NOTIFICATION_ID = "notification-id"
    }

    @Inject
    lateinit var numberRepository: NumberRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)

        if (phoneNumber.isEmpty()) {
            finish()
            return
        }

        val formattedNumber = PhoneUtils.formatPhoneNumber(phoneNumber)

        setContent {
            var description by rememberSaveable { mutableStateOf("") }
            var saving by rememberSaveable { mutableStateOf(false) }

            CallsBlockerTheme {
                AlertDialog(
                    onDismissRequest = { if (!saving) finish() },
                    title = { Text(stringResource(R.string.confirm_block_number, formattedNumber)) },
                    text = {
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(stringResource(R.string.description_label)) },
                            singleLine = true,
                            enabled = !saving,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (saving) return@TextButton
                                saving = true
                                lifecycleScope.launch {
                                    try {
                                        numberRepository.add(
                                            phoneNumber = phoneNumber,
                                            description = description,
                                            action = Action.BLOCK,
                                            type = Type.EXACT_COINCIDENCE
                                        )
                                        if (notificationId != 0) {
                                            getSystemService(NotificationManager::class.java)
                                                .cancel(notificationId)
                                        }
                                    } finally {
                                        finish()
                                    }
                                }
                            },
                            enabled = !saving
                        ) {
                            Text(stringResource(R.string.action_block))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { if (!saving) finish() },
                            enabled = !saving
                        ) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }
        }
    }
}
