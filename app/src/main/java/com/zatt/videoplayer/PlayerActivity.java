package com.zatt.videoplayer;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.MotionEvent;
import android.view.GestureDetector;
import android.view.WindowManager;
import android.media.AudioManager;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends AppCompatActivity {
    private ExoPlayer player;
    private PlayerView playerView;
    private AspectRatioFrameLayout videoFrame;
    private View overlay;
    private SeekBar seekBar;
    private TextView currentTime, remainingTime, playButton, speedButton, muteButton, unlockButton, volumeValue, brightnessValue;
    private View gestureArea;
    private GestureDetector gestureDetector;
    private SeekBar volumeSlider, brightnessSlider;
    private AudioManager audioManager;
    private float downX, downY, activeGestureWidth;
    private boolean adjustingSide = false;
    private int sideMode = 0;
        private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean locked = false, muted = false, userSeeking = false;
    private int savedVolumeLevel = 1;
    private final float[] speeds = {1f, 1.25f, 1.5f, 1.75f, 2f, 0.5f, 0.75f};
    private int speedIndex = 0;

    private final Runnable progressTask = new Runnable() {
        @Override public void run() {
            if (player != null && player.isPlaying()) updateProgress();
            handler.postDelayed(this, 500);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.player_view);
        videoFrame = playerView.findViewById(androidx.media3.ui.R.id.exo_content_frame);
        gestureArea = findViewById(R.id.video_gesture_area);
        overlay = findViewById(R.id.control_overlay);
        volumeSlider = findViewById(R.id.volume_slider);
        brightnessSlider = findViewById(R.id.brightness_slider);
        volumeValue = findViewById(R.id.volume_value);
        brightnessValue = findViewById(R.id.brightness_value);
        audioManager = (AudioManager)getSystemService(AUDIO_SERVICE);
        int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        savedVolumeLevel = currentVolume > 0 ? currentVolume : Math.max(1, maxVolume / 2);
        muted = currentVolume == 0;
        volumeSlider.setProgress(maxVolume == 0 ? 0 : Math.round(currentVolume * 100f / maxVolume));
        brightnessSlider.setProgress(100);
        volumeValue.setText(volumeSlider.getProgress() + "%");
        brightnessValue.setText("100%");
        volumeSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                volumeValue.setText(value + "%");
                if (fromUser) {
                    int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int level = Math.round(max * value / 100f);
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0);
                    if (level > 0) savedVolumeLevel = level;
                    muted = level == 0;
                    if (player != null) player.setVolume(muted ? 0f : 1f);
                    updateMuteButton();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { showSidePanel(1); }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        brightnessSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                WindowManager.LayoutParams params = getWindow().getAttributes();
                params.screenBrightness = Math.max(0.01f, value / 100f);
                getWindow().setAttributes(params);
                brightnessValue.setText(value + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { showSidePanel(2); }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        seekBar = findViewById(R.id.seek_bar);
        currentTime = findViewById(R.id.current_time);
        remainingTime = findViewById(R.id.remaining_time);
        playButton = findViewById(R.id.play_button);
        speedButton = findViewById(R.id.speed_button);
        muteButton = findViewById(R.id.mute_button);
        updateMuteButton();
        unlockButton = findViewById(R.id.unlock_button);

        String uriText = getIntent().getStringExtra("video_uri");
        String name = getIntent().getStringExtra("video_name");
        ((TextView)findViewById(R.id.video_title)).setText(name == null ? "Zatt Player" : name);
        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        player.setMediaItem(MediaItem.fromUri(Uri.parse(uriText)));
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) { return true; }
            @Override public boolean onDoubleTap(MotionEvent event) {
                long jump = event.getX() < activeGestureWidth / 2f ? -10000L : 10000L;
                skipBy(jump);
                return true;
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent event) {
                if (!locked) overlay.setVisibility(overlay.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                return true;
            }
        });
        player.prepare();
        player.play();

        findViewById(R.id.back_button).setOnClickListener(v -> finish());
        findViewById(R.id.play_button).setOnClickListener(v -> togglePlay());
        findViewById(R.id.rewind_button).setOnClickListener(v -> player.seekTo(Math.max(0, player.getCurrentPosition()-10000)));
        findViewById(R.id.forward_button).setOnClickListener(v -> player.seekTo(Math.min(player.getDuration(), player.getCurrentPosition()+10000)));
        findViewById(R.id.previous_button).setOnClickListener(v -> player.seekTo(0));
        findViewById(R.id.next_button).setOnClickListener(v -> Toast.makeText(this, "No next video in queue", Toast.LENGTH_SHORT).show());
        findViewById(R.id.speed_label).setOnClickListener(v -> cycleSpeed());
        speedButton.setOnClickListener(v -> cycleSpeed());
        findViewById(R.id.ratio_button).setOnClickListener(v -> showRatioSelector());
        findViewById(R.id.mute_button).setOnClickListener(v -> toggleMute());
        findViewById(R.id.lock_button).setOnClickListener(v -> toggleLock());
        findViewById(R.id.bottom_lock_button).setOnClickListener(v -> toggleLock());
        unlockButton.setOnClickListener(v -> toggleLock());
        findViewById(R.id.cast_button).setOnClickListener(v -> toast("Connect a supported cast device"));
        findViewById(R.id.subtitle_button).setOnClickListener(v -> toast("Subtitle selection is not available for this video"));
        findViewById(R.id.quality_button).setOnClickListener(v -> toast("Playback quality depends on the video file"));
        findViewById(R.id.audio_button).setOnClickListener(v -> toast("Audio track options"));
        findViewById(R.id.headphone_button).setOnClickListener(v -> toast("Audio output follows your Android device"));
        findViewById(R.id.extra_button).setOnClickListener(v -> showRatioSelector());
        findViewById(R.id.more_button).setOnClickListener(v -> showRatioSelector());
        findViewById(R.id.fullscreen_button).setOnClickListener(v -> getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512));
        seekBar.setMax(1000);
        seekBar.setEnabled(false);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser && player != null) {
                    long duration = player.getDuration();
                    if (duration != C.TIME_UNSET && duration > 0) {
                        long previewPosition = duration * progress / 1000L;
                        currentTime.setText(format(previewPosition));
                        remainingTime.setText("-" + format(Math.max(0, duration - previewPosition)));
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {
                userSeeking = true;
            }
            @Override public void onStopTrackingTouch(SeekBar s) {
                if (player != null) {
                    long duration = player.getDuration();
                    if (duration != C.TIME_UNSET && duration > 0 && player.isCurrentMediaItemSeekable()) {
                        long target = duration * s.getProgress() / 1000L;
                        player.seekTo(target);
                        currentTime.setText(format(target));
                        remainingTime.setText("-" + format(Math.max(0, duration - target)));
                    }
                }
                userSeeking = false;
            }
        });
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int playbackState) {
                refreshSeekBarAvailability();
            }
            @Override public void onEvents(Player currentPlayer, Player.Events events) {
                refreshSeekBarAvailability();
            }
            @Override public void onPositionDiscontinuity(Player.PositionInfo oldPosition,
                    Player.PositionInfo newPosition, int reason) {
                updateProgress();
            }
        });
        gestureArea.setOnTouchListener((v, event) -> handlePlayerTouch(v, event));
        playerView.setOnTouchListener((v, event) -> handlePlayerTouch(v, event));
        handler.post(progressTask);
    }

    private boolean handlePlayerTouch(View source, MotionEvent event) {
        if (locked) return true;
        activeGestureWidth = source.getWidth();
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            adjustingSide = false;
            gestureDetector.onTouchEvent(event);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            float y = event.getY();
            if (!adjustingSide && Math.abs(y - downY) > 12
                    && (downX < activeGestureWidth * 0.25f || downX > activeGestureWidth * 0.75f)) {
                adjustingSide = true;
                sideMode = downX < activeGestureWidth * 0.25f ? 2 : 1;
                showSidePanel(sideMode);
            }
            if (adjustingSide) {
                int change = Math.round((downY - y) * 100f / Math.max(300f, source.getHeight()));
                SeekBar activeSlider = sideMode == 1 ? volumeSlider : brightnessSlider;
                activeSlider.setProgress(Math.max(0, Math.min(100, activeSlider.getProgress() + change)));
                downY = y;
                return true;
            }
            gestureDetector.onTouchEvent(event);
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (adjustingSide) {
                adjustingSide = false;
                return true;
            }
            gestureDetector.onTouchEvent(event);
            return true;
        }
        gestureDetector.onTouchEvent(event);
        return true;
    }

    private void skipBy(long offsetMs) {
        if (player == null) return;
        long duration = player.getDuration();
        long target = Math.max(0L, player.getCurrentPosition() + offsetMs);
        if (duration != C.TIME_UNSET && duration > 0) target = Math.min(target, duration);
        player.seekTo(target);
        toast(offsetMs < 0 ? "10 seconds back" : "10 seconds forward");
    }

    private void refreshSeekBarAvailability() {
        if (player == null || seekBar == null) return;
        long duration = player.getDuration();
        boolean canSeek = player.getPlaybackState() == Player.STATE_READY
                && duration != C.TIME_UNSET && duration > 0
                && player.isCurrentMediaItemSeekable();
        seekBar.setEnabled(canSeek);
        if (canSeek) updateProgress();
    }

    private void showSidePanel(int mode) {
        findViewById(R.id.volume_panel).setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
        findViewById(R.id.brightness_panel).setVisibility(mode == 2 ? View.VISIBLE : View.GONE);
    }

    private void showRatioSelector() {
        String[] options = {"Original / Fit", "16:9", "18:9", "4:3", "1:1", "Fill screen", "Zoom"};
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Video aspect ratio")
            .setItems(options, (dialog, which) -> applyRatio(which))
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void applyRatio(int option) {
        if (videoFrame == null) return;
        videoFrame.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        switch (option) {
            case 0:
                videoFrame.setAspectRatio(0f);
                break;
            case 1:
                videoFrame.setAspectRatio(16f / 9f);
                break;
            case 2:
                videoFrame.setAspectRatio(18f / 9f);
                break;
            case 3:
                videoFrame.setAspectRatio(4f / 3f);
                break;
            case 4:
                videoFrame.setAspectRatio(1f);
                break;
            case 5:
                videoFrame.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FILL);
                videoFrame.setAspectRatio(0f);
                break;
            case 6:
                videoFrame.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
                videoFrame.setAspectRatio(0f);
                break;
        }
        String[] labels = {"Original / Fit", "16:9", "18:9", "4:3", "1:1", "Fill screen", "Zoom"};
        ((TextView)findViewById(R.id.ratio_button)).setText(labels[option]);
    }

    private void togglePlay() {
        if (player.isPlaying()) { player.pause(); playButton.setText("▶"); }
        else { player.play(); playButton.setText("Ⅱ"); }
    }
    private void cycleSpeed() {
        speedIndex = (speedIndex + 1) % speeds.length;
        float speed = speeds[speedIndex];
        player.setPlaybackParameters(new PlaybackParameters(speed));
        String label = (speed == (int)speed) ? ((int)speed) + "X" : speed + "X";
        speedButton.setText(label);
        ((TextView)findViewById(R.id.speed_label)).setText(label);
    }
    private void toggleMute() {
        int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (!muted) {
            int current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            if (current > 0) savedVolumeLevel = current;
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
            muted = true;
        } else {
            int restore = Math.max(1, Math.min(savedVolumeLevel, max));
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0);
            savedVolumeLevel = restore;
            muted = false;
        }
        if (player != null) player.setVolume(muted ? 0f : 1f);
        int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        volumeSlider.setProgress(max == 0 ? 0 : Math.round(currentVolume * 100f / max));
        volumeValue.setText(volumeSlider.getProgress() + "%");
        updateMuteButton();
    }

    private void updateMuteButton() {
        if (muteButton != null) muteButton.setText(muted ? "🔇" : "🔊");
    }
    private void toggleLock() {
        locked = !locked;
        overlay.setVisibility(locked ? View.GONE : View.VISIBLE);
        unlockButton.setVisibility(locked ? View.VISIBLE : View.GONE);
    }
    private void updateProgress() {
        if (userSeeking || player == null) return;
        long duration = player.getDuration(), position = player.getCurrentPosition();
        if (duration == C.TIME_UNSET || duration <= 0) return;
        seekBar.setEnabled(true);
        seekBar.setProgress((int)(position * 1000L / duration));
        currentTime.setText(format(position));
        remainingTime.setText("-" + format(Math.max(0, duration-position)));
    }
    private String format(long ms) {
        long total = ms / 1000, h = total / 3600, m = (total % 3600) / 60, s = total % 60;
        return String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s);
    }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }
    @Override protected void onStop() { super.onStop(); if (player != null) player.pause(); }
    @Override protected void onDestroy() {
        handler.removeCallbacks(progressTask);
        if (player != null) { playerView.setPlayer(null); player.release(); player = null; }
        super.onDestroy();
    }
}