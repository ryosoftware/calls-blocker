package com.ryosoftware.calls_blocker.ui.screens.numbers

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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.ryosoftware.calls_blocker.PhoneUtils
import com.ryosoftware.calls_blocker.R
import com.ryosoftware.calls_blocker.data.Country
import com.ryosoftware.calls_blocker.data.db.Action
import com.ryosoftware.calls_blocker.data.db.Number
import com.ryosoftware.calls_blocker.data.db.Type
import com.ryosoftware.calls_blocker.data.findCountryByPhoneNumber
import com.ryosoftware.calls_blocker.ui.rememberContactInfo

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NumberItem(
    context: Context,
    number: Number,
    isFindMyPhoneNumber: Boolean,
    isSelected: Boolean,
    multiSelect: Boolean,
    expanded: Boolean,
    getCountryName: (Country) -> String,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    onEditDescription: () -> Unit,
    onRemove: () -> Unit,
) {
    val countryInfo = remember(number.phoneNumber) {
        findCountryByPhoneNumber(number.phoneNumber)
    }

    val contactInfo = rememberContactInfo(number.phoneNumber, context)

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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (multiSelect) 0.dp else 12.dp)
                ) {
                    if (!contactInfo.name.isNullOrBlank()) {
                        Text(
                            text = contactInfo.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colorResource(when (number.action) {
                                Action.BLOCK -> R.color.blocked_call
                                Action.ALLOW -> R.color.allowed_call
                            })
                        )

                        Spacer(Modifier.height(8.dp))
                    }

                    Text(
                        text = PhoneUtils.formatForDisplay(number.phoneNumber, number.type),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = colorResource(when (number.action) {
                            Action.BLOCK -> R.color.blocked_call
                            Action.ALLOW -> R.color.allowed_call
                        })
                    )

                    if (countryInfo != null) {
                        val (country, _) = countryInfo

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = stringResource(R.string.country_name_and_flag, getCountryName(country), country.flag),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = stringResource(when (number.type) {
                            Type.EXACT_COINCIDENCE -> R.string.label_exact
                            Type.PREFIX -> R.string.label_prefix
                        }),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isFindMyPhoneNumber) {
                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = context.getString(R.string.find_my_phone_contact),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (number.description.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = number.description,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontStyle = FontStyle.Italic
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                    if (number.type == Type.EXACT_COINCIDENCE) {
                        val callContext = LocalContext.current
                        IconButton(onClick = {
                            val intent = Intent(Intent.ACTION_DIAL).apply {
                                data = "tel:${number.phoneNumber}".toUri()
                            }
                            callContext.startActivity(intent)
                        }) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = stringResource(R.string.call),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("phone", number.phoneNumber)
                        )
                    }) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.copy),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(onClick = onEditDescription) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.edit_description),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(when (number.action) {
                                Action.BLOCK -> R.string.stop_blocking
                                Action.ALLOW -> R.string.stop_allowing
                            }),
                            modifier = Modifier.size(20.dp),
                            tint = colorResource(when (number.action) {
                                Action.BLOCK -> R.color.unblock
                                Action.ALLOW -> R.color.unallow
                            })
                        )
                    }
                }
            }
        }
    }
}
