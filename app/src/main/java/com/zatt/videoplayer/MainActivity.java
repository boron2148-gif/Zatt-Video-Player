package com.zatt.videoplayer;

import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

public class MainActivity extends AppCompatActivity {
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView statusText, emptyText;
    private final ActivityResultLauncher<String[]> videoPicker =
        registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) playVideo(uri);
        });

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        playerView = findViewById(R.id.player_view);
        statusText = findViewById(R.id.status_text);
        emptyText = findViewById(R.id.empty_text);
        Button choose = findViewById(R.id.choose_button);
        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        choose.setOnClickListener(v -> videoPicker.launch(new String[]{"video/*"}));
    }

    private void playVideo(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) { }
        player.setMediaItem(MediaItem.fromUri(uri));
        player.prepare();
        player.play();
        emptyText.setVisibility(android.view.View.GONE);
        statusText.setText("Now playing");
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