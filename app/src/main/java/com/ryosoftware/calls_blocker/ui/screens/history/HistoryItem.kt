package com.ryosoftware.calls_blocker.ui.screens.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.ryosoftware.calls_blocker.PhoneUtils
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.Country
import com.ryosoftware.calls_blocker.data.db.Direction
import com.ryosoftware.calls_blocker.data.db.FLAG_CALL_SILENCED
import com.ryosoftware.calls_blocker.data.db.FLAG_SKIP_CALL_LOG
import com.ryosoftware.calls_blocker.data.db.FLAG_SKIP_NOTIFICATION
import com.ryosoftware.calls_blocker.data.db.HistoryEntry
import com.ryosoftware.calls_blocker.data.db.NumberType.Companion.toString
import com.ryosoftware.calls_blocker.data.db.Reason
import com.ryosoftware.calls_blocker.data.db.Reason.Companion.toString
import com.ryosoftware.calls_blocker.data.findCountryByPhoneNumber
import com.ryosoftware.calls_blocker.ui.rememberContactInfo
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryItem(
    context: Context,
    entry: HistoryEntry,
    getCountryName: (Country) -> String,
    isBlocked: Boolean,
    isAllowed: Boolean,
    isSelected: Boolean,
    multiSelect: Boolean,
    expanded: Boolean,
    blockHidden: Boolean,
    onBlockHidden: () -> Unit,
    onUnblockHidden: () -> Unit,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onAllow: () -> Unit,
    onUnallow: () -> Unit,
    onDelete: () -> Unit
) {
    fun Int.flagsToText(context: Context): String? {
        val labels = mutableListOf<String>()
        if ((this and FLAG_CALL_SILENCED) != 0) labels.add(context.getString(R.string.flag_call_silenced))
        if ((this and FLAG_SKIP_CALL_LOG) != 0) labels.add(context.getString(R.string.flag_skip_call_log))
        if ((this and FLAG_SKIP_NOTIFICATION) != 0) labels.add(context.getString(R.string.flag_skip_notification))
        return labels.ifEmpty { null }?.joinToString("\n")
    }

    val dateFormat = remember {
        DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.MEDIUM,
            Locale.getDefault()
        )
    }
    val countryInfo = remember(entry.phoneNumber) {
        findCountryByPhoneNumber(entry.phoneNumber)
    }
    val numberTypeString = remember(entry.type) {
        entry.type.toString(context)
    }

    val contactInfo = rememberContactInfo(entry.phoneNumber, context)

    val callColor = when (entry.reason) {
        Reason.BLOCK_ALL,
        Reason.HIDDEN_NUMBER,
        Reason.BLACKLISTED_NUMBER,
        Reason.BLACKLISTED_PREFIX,
        Reason.NOT_A_CONTACT,
        Reason.MEMBER_OF_BLOCKED_GROUP_OF_CONTACTS,
        Reason.INTERNATIONAL_NUMBER,
        Reason.NOT_CALLED,
        Reason.REJECTED_BEFORE,
        Reason.REPEATED_CALL,
        Reason.SCHEDULE,
        Reason.DND_ACTIVE,
        Reason.FIND_MY_PHONE,
        Reason.FIND_MY_PHONE_CANCELLED -> colorResource(if ((entry.flags and FLAG_CALL_SILENCED) == 0) R.color.blocked_call else R.color.silenced_call)
        Reason.WHITELISTED_NUMBER,
        Reason.WHITELISTED_PREFIX,
        Reason.ALLOWED_REPEATED_CALL -> colorResource(R.color.allowed_call)
        Reason.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        colors = if (isSelected) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        } else {
            CardDefaults.cardColors()
        },

        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (multiSelect) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onLongClick() },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }

                Icon(
                    imageVector = when (entry.direction) {
                        Direction.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
                        Direction.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
                    },
                    contentDescription = null,
                    tint = callColor,
                    modifier = Modifier.size(24.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    if (!contactInfo.name.isNullOrBlank()) {
                        Text(
                            text = contactInfo.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = callColor
                        )

                        Spacer(Modifier.height(8.dp))
                    }

                    Text(
                        text = entry.phoneNumber.takeIf { it.isNotEmpty() }?.let { PhoneUtils.formatPhoneNumber(it) } ?: stringResource(R.string.hidden_number),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = callColor
                    )

                    if (countryInfo != null) {
                        val (country, _) = countryInfo

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = if (numberTypeString != null) stringResource(R.string.country_name_and_flag_and_number_type, getCountryName(country), country.flag, numberTypeString)
                                   else stringResource(R.string.country_name_and_flag, getCountryName(country), country.flag),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else if (numberTypeString != null) {
                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = numberTypeString,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    if (entry.reason != Reason.NONE) {
                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = stringResource(R.string.reason, entry.reason.toString(context)!!),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    val flagsText = remember(entry.flags, context) { entry.flags.flagsToText(context) }
                    if (flagsText != null) {
                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = flagsText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = dateFormat.format(Date(entry.timeStamp)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                contactInfo.photo?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(40.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            if (!multiSelect && expanded) {
                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    if (entry.phoneNumber.isNotEmpty()) {
                        IconButton(onClick = {
                            val intent = Intent(Intent.ACTION_DIAL).apply {
                                data = "tel:${entry.phoneNumber}".toUri()
                            }
                            context.startActivity(intent)
                        }) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = stringResource(R.string.call),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText("phone", entry.phoneNumber)
                            )
                        }) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.copy),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (isBlocked) {
                            IconButton(onClick = onUnblock) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = stringResource(R.string.action_unblock),
                                    modifier = Modifier.size(20.dp),
                                    tint = colorResource(R.color.unblock)
                                )
                            }
                        } else if (!isAllowed) {
                            IconButton(onClick = onBlock) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = stringResource(R.string.action_block),
                                    modifier = Modifier.size(20.dp),
                                    tint = colorResource(R.color.block)
                                )
                            }
                        }

                        if (isAllowed) {
                            IconButton(onClick = onUnallow) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircleOutline,
                                    contentDescription = stringResource(R.string.action_unallow),
                                    modifier = Modifier.size(20.dp),
                                    tint = colorResource(R.color.unallow)
                                )
                            }
                        } else if (!isBlocked) {
                            IconButton(onClick = onAllow) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircleOutline,
                                    contentDescription = stringResource(R.string.action_allow),
                                    modifier = Modifier.size(20.dp),
                                    tint = colorResource(R.color.allow)
                                )
                            }
                        }
                    }

                    if (entry.phoneNumber.isEmpty() && !blockHidden) {
                        IconButton(onClick = onBlockHidden) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = stringResource(R.string.block_hidden_title),
                                modifier = Modifier.size(20.dp),
                                tint = colorResource(R.color.block)
                            )
                        }
                    }

                    if (entry.phoneNumber.isEmpty() && blockHidden) {
                        IconButton(onClick = onUnblockHidden) {
                            Icon(
                                imageVector = Icons.Default.CheckCircleOutline,
                                contentDescription = stringResource(R.string.action_unblock),
                                modifier = Modifier.size(20.dp),
                                tint = colorResource(R.color.unblock)
                            )
                        }
                    }

                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.delete),
                            modifier = Modifier.size(20.dp),
                            tint = colorResource(R.color.delete)
                        )
                    }
                }
            }
        }
    }
}
