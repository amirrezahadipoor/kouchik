package ir.kuchik.design

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

fun Modifier.tapTarget(): Modifier = minimumInteractiveComponentSize()

fun Modifier.asHeading(): Modifier = semantics { heading() }
