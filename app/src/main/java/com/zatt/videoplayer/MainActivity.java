package com.zatt.videoplayer;

import android.Manifest;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView statusText, emptyText;
    private ListView libraryList;
    private final ArrayList<Uri> videoUris = new ArrayList<>();
    private final ArrayList<String> videoNames = new ArrayList<>();
    private AudioManager audioManager;
    private int rotation = 0;
    private float startBrightness = 0.5f;
    private int startVolume = 0;

    private final ActivityResultLauncher<String[]> videoPicker =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) playVideo(uri, "Selected video");
        });

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        playerView = findViewById(R.id.player_view);
        statusText = findViewById(R.id.status_text);
        emptyText = findViewById(R.id.empty_text);
        libraryList = findViewById(R.id.library_list);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);

        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);

        findViewById(R.id.choose_button).setOnClickListener(v ->
            videoPicker.launch(new String[]{"video/*"}));
        findViewById(R.id.rotate_button).setOnClickListener(v -> rotateVideo());
        findViewById(R.id.refresh_button).setOnClickListener(v -> loadLibrary());

        libraryList.setOnItemClickListener((parent, view, position, id) ->
            playVideo(videoUris.get(position), videoNames.get(position)));

        setupSwipeControls();
        checkVideoPermission();
    }

    private void checkVideoPermission() {
        String permission = Build.VERSION.SDK_INT >= 33
            ? Manifest.permission.READ_MEDIA_VIDEO
            : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadLibrary();
        } else {
            requestPermissions(new String[]{permission}, 20);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 20 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            loadLibrary();
        } else {
            statusText.setText("Allow video access to show your library");
        }
    }

    private void loadLibrary() {
        videoUris.clear();
        videoNames.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME};
        try (Cursor cursor = getContentResolver().query(collection, projection, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (cursor != null) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idColumn);
                    String name = cursor.getString(nameColumn);
                    videoUris.add(ContentUris.withAppendedId(collection, id));
                    videoNames.add(name == null ? "Video" : name);
                }
            }
        } catch (SecurityException e) {
            Toast.makeText(this, "Video permission is needed", Toast.LENGTH_SHORT).show();
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
            android.R.layout.simple_list_item_1, videoNames);
        libraryList.setAdapter(adapter);
        statusText.setText(videoNames.size() + " videos in your library");
    }

    private void playVideo(Uri uri, String name) {
        player.setMediaItem(MediaItem.fromUri(uri));
        player.prepare();
        player.play();
        emptyText.setVisibility(View.GONE);
        statusText.setText(name);
    }

    private void rotateVideo() {
        rotation = (rotation + 90) % 360;
        playerView.setRotation(rotation);
        Toast.makeText(this, "Rotation: " + rotation + "°", Toast.LENGTH_SHORT).show();
    }

    private void setupSwipeControls() {
        GestureDetector detector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onScroll(MotionEvent first, MotionEvent current,
                                               float distanceX, float distanceY) {
                if (first == null || Math.abs(distanceY) < Math.abs(distanceX)) return false;
                float x = first.getX();
                if (x < playerView.getWidth() / 2f) {
                    WindowManager.LayoutParams params = getWindow().getAttributes();
                    float brightness = params.screenBrightness < 0 ? 0.5f : params.screenBrightness;
                    brightness = Math.max(0.02f, Math.min(1f, brightness - distanceY / 700f));
                    params.screenBrightness = brightness;
                    getWindow().setAttributes(params);
                    statusText.setText("Brightness " + Math.round(brightness * 100) + "%");
                } else {
                    int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                    int change = Math.round(-distanceY / 35f);
                    int volume = Math.max(0, Math.min(max, currentVolume + change));
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0);
                    statusText.setText("Volume " + Math.round(volume * 100f / max) + "%");
                }
                return true;
            }
        });
        playerView.setOnTouchListener((v, event) -> {
            detector.onTouchEvent(event);
            return false;
        });
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override protected void onDestroy() {
        if (player != null) {
            playerView.setPlayer(null);
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}