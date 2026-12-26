package com.focusgate.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier

/**
 * Click modifier used by the shared rows.
 *
 * It is a thin wrapper so that the ripple behaviour can be changed in one place.
 */
fun Modifier.fgClickable(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
