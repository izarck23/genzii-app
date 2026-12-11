package com.example.ui.components

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.GenziiPurple
import com.example.ui.theme.GenziiWhite
import com.example.ui.theme.PoppinsFontFamily
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun RealVideoPlayer(
  videoFile: File?,
  videoUriString: String?,
  videoName: String,
  modifier: Modifier = Modifier,
  onFullscreenToggle: ((Boolean) -> Unit)? = null
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var isPlaying by remember { mutableStateOf(false) }
  var isBuffering by remember { mutableStateOf(true) }
  var hasError by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var currentPositionMs by remember { mutableIntStateOf(0) }
  var durationMs by remember { mutableIntStateOf(0) }
  var showControls by remember { mutableStateOf(true) }
  var isMuted by remember { mutableStateOf(false) }
  var isFullscreen by remember { mutableStateOf(false) }
  var retryTrigger by remember { mutableIntStateOf(0) }

  var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
  var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

  // Format millisecond duration into "mm:ss" or "hh:mm:ss"
  fun formatDuration(ms: Int): String {
    if (ms <= 0) return "00:00"
    val totalSecs = ms / 1000
    val hours = totalSecs / 3600
    val minutes = (totalSecs % 3600) / 60
    val seconds = totalSecs % 60
    return if (hours > 0) {
      String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  // Periodic polling for playback progress and duration
  LaunchedEffect(isPlaying, retryTrigger) {
    while (true) {
      videoViewRef?.let { vv ->
        try {
          if (vv.isPlaying) {
            currentPositionMs = vv.currentPosition
            durationMs = vv.duration.coerceAtLeast(0)
            isPlaying = true
          }
        } catch (_: Exception) {}
      }
      delay(400)
    }
  }

  // Auto-hide controls after 3.5 seconds when playing
  LaunchedEffect(showControls, isPlaying) {
    if (showControls && isPlaying) {
      delay(3500)
      showControls = false
    }
  }

  // Lifecycle observer: pause video when screen is paused / app sent to background
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE) {
        try {
          videoViewRef?.pause()
          isPlaying = false
        } catch (_: Exception) {}
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      try {
        videoViewRef?.stopPlayback()
      } catch (_: Exception) {}
      mediaPlayerRef = null
      videoViewRef = null
    }
  }

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(Color.Black)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null
      ) {
        showControls = !showControls
      }
      .testTag("real_video_player_box"),
    contentAlignment = Alignment.Center
  ) {
    if (hasError) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(24.dp)
      ) {
        Icon(
          imageVector = Icons.Default.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
          modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = errorMessage ?: "Unable to play video",
          color = Color.White,
          fontFamily = PoppinsFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "The file may be corrupted or using an unsupported codec.",
          color = Color.White.copy(alpha = 0.7f),
          fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
          onClick = {
            hasError = false
            isBuffering = true
            retryTrigger++
          },
          colors = ButtonDefaults.buttonColors(containerColor = GenziiPurple),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("video_retry_button")
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Retry Playback")
        }
      }
    } else {
      AndroidView(
        factory = { ctx ->
          VideoView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT
            )

            setOnPreparedListener { mp ->
              mediaPlayerRef = mp
              isBuffering = false
              hasError = false
              durationMs = mp.duration.coerceAtLeast(0)
              if (isMuted) {
                mp.setVolume(0f, 0f)
              }
              // Auto-start playback
              start()
              isPlaying = true
            }

            setOnCompletionListener {
              isPlaying = false
              currentPositionMs = duration
              showControls = true
            }

            setOnErrorListener { _, what, extra ->
              isBuffering = false
              hasError = true
              errorMessage = "Playback error (code $what, extra $extra)"
              true
            }

            // Set video source
            if (videoFile != null && videoFile.exists()) {
              setVideoPath(videoFile.absolutePath)
            } else if (!videoUriString.isNullOrBlank()) {
              setVideoURI(Uri.parse(videoUriString))
            } else {
              hasError = true
              errorMessage = "Video file not found in local vault storage."
            }

            videoViewRef = this
          }
        },
        update = { vv ->
          videoViewRef = vv
        },
        modifier = Modifier.fillMaxSize()
      )

      if (isBuffering) {
        CircularProgressIndicator(
          modifier = Modifier.size(48.dp),
          color = GenziiPurple,
          strokeWidth = 3.dp
        )
      }

      // Video Controls Overlay
      AnimatedVisibility(
        visible = showControls,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
        ) {
          // Top bar with video title and mute toggle
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .align(Alignment.TopCenter)
              .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = videoName,
              color = Color.White,
              fontFamily = PoppinsFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp,
              maxLines = 1,
              modifier = Modifier.weight(1f)
            )

            IconButton(
              onClick = {
                isMuted = !isMuted
                mediaPlayerRef?.let { mp ->
                  if (isMuted) mp.setVolume(0f, 0f) else mp.setVolume(1f, 1f)
                }
              },
              modifier = Modifier.testTag("video_mute_toggle")
            ) {
              Icon(
                imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                contentDescription = if (isMuted) "Unmute" else "Mute",
                tint = Color.White
              )
            }
          }

          // Center Controls: Rewind 10s, Play/Pause, Forward 10s
          Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            // Rewind 10 seconds
            Surface(
              shape = CircleShape,
              color = Color.Black.copy(alpha = 0.6f),
              modifier = Modifier
                .size(44.dp)
                .clickable {
                  videoViewRef?.let { vv ->
                    val newPos = (vv.currentPosition - 10000).coerceAtLeast(0)
                    vv.seekTo(newPos)
                    currentPositionMs = newPos
                  }
                }
                .testTag("video_rewind_10_button")
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Replay10,
                  contentDescription = "Rewind 10s",
                  tint = Color.White,
                  modifier = Modifier.size(24.dp)
                )
              }
            }

            // Large Play / Pause button
            Surface(
              shape = CircleShape,
              color = GenziiPurple,
              modifier = Modifier
                .size(56.dp)
                .clickable {
                  videoViewRef?.let { vv ->
                    if (vv.isPlaying) {
                      vv.pause()
                      isPlaying = false
                    } else {
                      vv.start()
                      isPlaying = true
                    }
                  }
                }
                .testTag("video_play_pause_button")
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  tint = Color.White,
                  modifier = Modifier.size(32.dp)
                )
              }
            }

            // Forward 10 seconds
            Surface(
              shape = CircleShape,
              color = Color.Black.copy(alpha = 0.6f),
              modifier = Modifier
                .size(44.dp)
                .clickable {
                  videoViewRef?.let { vv ->
                    val maxDur = vv.duration.coerceAtLeast(0)
                    val newPos = (vv.currentPosition + 10000).coerceAtMost(maxDur)
                    vv.seekTo(newPos)
                    currentPositionMs = newPos
                  }
                }
                .testTag("video_forward_10_button")
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Forward10,
                  contentDescription = "Forward 10s",
                  tint = Color.White,
                  modifier = Modifier.size(24.dp)
                )
              }
            }
          }

          // Bottom Bar: Time progress, Seekbar, Fullscreen
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .align(Alignment.BottomCenter)
              .padding(horizontal = 16.dp, vertical = 10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${formatDuration(currentPositionMs)} / ${formatDuration(durationMs)}",
                color = Color.White.copy(alpha = 0.9f),
                fontFamily = PoppinsFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
              )

              IconButton(
                onClick = {
                  isFullscreen = !isFullscreen
                  onFullscreenToggle?.invoke(isFullscreen)
                },
                modifier = Modifier
                  .size(32.dp)
                  .testTag("video_fullscreen_button")
              ) {
                Icon(
                  imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                  contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp)
                )
              }
            }

            Slider(
              value = if (durationMs > 0) currentPositionMs.toFloat() else 0f,
              onValueChange = { newPos ->
                currentPositionMs = newPos.toInt()
                videoViewRef?.seekTo(newPos.toInt())
              },
              valueRange = 0f..(durationMs.toFloat().coerceAtLeast(1f)),
              colors = SliderDefaults.colors(
                thumbColor = GenziiPurple,
                activeTrackColor = GenziiPurple,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .testTag("video_seek_slider")
            )
          }
        }
      }
    }
  }
}
