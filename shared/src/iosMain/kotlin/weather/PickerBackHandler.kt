package weather

import androidx.compose.runtime.Composable

// The single UIKit root has no navigation stack. Use the shared on-screen return action.
@Composable
internal actual fun PickerBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit
