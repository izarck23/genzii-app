package com.example.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.ui.theme.GenziiPurple
import com.example.ui.theme.GenziiPurpleContainer
import com.example.ui.theme.PoppinsFontFamily

object StoragePermissionManager {

  /**
   * Returns modern, version-aware storage and media permissions.
   * On Android 13+ (API 33+), requests granular media permissions.
   * On Android 12 and below (API <= 32), requests standard READ_EXTERNAL_STORAGE.
   */
  fun getRequiredStoragePermissions(): Array<String> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO
      )
    } else {
      arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
  }

  /**
   * Checks whether the application currently has storage/media read permissions.
   */
  fun hasStoragePermission(context: Context): Boolean {
    val permissions = getRequiredStoragePermissions()
    return permissions.all { perm ->
      ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }
  }

  /**
   * Checks if user has permanently denied permission (shouldShowRequestPermissionRationale is false).
   */
  fun isPermanentlyDenied(activity: Activity): Boolean {
    val permissions = getRequiredStoragePermissions()
    return permissions.any { perm ->
      ContextCompat.checkSelfPermission(activity, perm) != PackageManager.PERMISSION_GRANTED &&
          !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
    }
  }

  /**
   * Opens the system application details settings page so the user can grant permissions manually.
   */
  fun openAppSettings(context: Context) {
    try {
      val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(intent)
    } catch (_: Exception) {}
  }
}

@Composable
fun StoragePermissionRationaleDialog(
  onGrantPermission: () -> Unit,
  onUseSystemPicker: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(GenziiPurpleContainer),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Security,
          contentDescription = null,
          tint = GenziiPurple,
          modifier = Modifier.size(26.dp)
        )
      }
    },
    title = {
      Text(
        text = "Secure Vault Storage Access",
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Genzii Vault requires permission to access your device documents, images, and videos so you can import and protect them inside your zero-knowledge AES-256 encrypted enclave.",
          fontFamily = PoppinsFontFamily,
          fontSize = 13.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          lineHeight = 18.sp
        )
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = GenziiPurple, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Imported files are encrypted locally and never transmitted without explicit action.",
              fontSize = 11.5.sp,
              fontFamily = PoppinsFontFamily,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onGrantPermission,
        colors = ButtonDefaults.buttonColors(containerColor = GenziiPurple),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("grant_storage_permission_button")
      ) {
        Text("Allow Access", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onUseSystemPicker,
        modifier = Modifier.testTag("use_system_picker_button")
      ) {
        Text("Use System Picker", fontFamily = PoppinsFontFamily, color = GenziiPurple)
      }
    }
  )
}

@Composable
fun StoragePermissionPermanentlyDeniedDialog(
  onOpenSettings: () -> Unit,
  onUseSystemPicker: () -> Unit,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(Color(0xFFFFF3E0)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Settings,
          contentDescription = null,
          tint = Color(0xFFE65100),
          modifier = Modifier.size(26.dp)
        )
      }
    },
    title = {
      Text(
        text = "Permission Required in Settings",
        fontFamily = PoppinsFontFamily,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
      )
    },
    text = {
      Text(
        text = "Storage access was previously declined. To browse and import documents directly from device storage, please enable permission in Android App Settings, or continue using the secure zero-permission Android System Picker.",
        fontFamily = PoppinsFontFamily,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 18.sp
      )
    },
    confirmButton = {
      Button(
        onClick = onOpenSettings,
        colors = ButtonDefaults.buttonColors(containerColor = GenziiPurple),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("open_settings_permission_button")
      ) {
        Text("Open Settings", fontFamily = PoppinsFontFamily, fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onUseSystemPicker,
        modifier = Modifier.testTag("denied_use_system_picker_button")
      ) {
        Text("Use System Picker", fontFamily = PoppinsFontFamily, color = GenziiPurple)
      }
    }
  )
}
