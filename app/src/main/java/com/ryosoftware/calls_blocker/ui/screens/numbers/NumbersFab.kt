package com.ryosoftware.calls_blocker.ui.screens.numbers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ryosoftware.calls_blocker.R

@Composable
internal fun NumbersFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAddManually: () -> Unit,
    onAddFromCallLog: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically()
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExtendedFloatingActionButton(
                    onClick = onAddManually,
                    text = {
                        Text(stringResource(R.string.add_manually))
                    },
                    icon = {
                        Icon(
                            Icons.Default.EditNote,
                            contentDescription = stringResource(R.string.add_manually)
                        )
                    }
                )

                ExtendedFloatingActionButton(
                    onClick = onAddFromCallLog,
                    text = {
                        Text(stringResource(R.string.add_from_call_log))
                    },
                    icon = {
                        Icon(
                            Icons.Default.Call,
                            contentDescription = stringResource(R.string.add_from_call_log)
                        )
                    }
                )
            }
        }

        FloatingActionButton(
            onClick = { onExpandedChange(!expanded) }
        ) {
            Icon(
                if (expanded) Icons.Default.Close else Icons.Default.Add,
                contentDescription = stringResource(R.string.add_number)
            )
        }
    }
}
