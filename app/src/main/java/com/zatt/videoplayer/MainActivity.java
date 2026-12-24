package com.zatt.videoplayer;

import android.Manifest;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.LinkedHashSet;

public class MainActivity extends AppCompatActivity {
    private final ArrayList<Uri> videoUris = new ArrayList<>();
    private final ArrayList<String> videoNames = new ArrayList<>();
    private final ArrayList<String> folderNames = new ArrayList<>();
    private ListView libraryList;
    private TextView statusText, folderCount;
    private LinearLayout recentContainer, folderContainer;
    private ActivityResultLauncher<String[]> videoPicker;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        libraryList = findViewById(R.id.library_list);
        statusText = findViewById(R.id.status_text);
        folderCount = findViewById(R.id.folder_count);
        recentContainer = findViewById(R.id.recent_container);
        folderContainer = findViewById(R.id.folder_container);

        videoPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri != null) openPlayer(uri, "Selected video");
        });
        findViewById(R.id.choose_button).setOnClickListener(v -> videoPicker.launch(new String[]{"video/*"}));
        findViewById(R.id.refresh_button).setOnClickListener(v -> checkVideoPermission());
        findViewById(R.id.search_button).setOnClickListener(v -> showSearch());
        findViewById(R.id.menu_button).setOnClickListener(v ->
            Toast.makeText(this, "Zatt Video Player", Toast.LENGTH_SHORT).show());
        findViewById(R.id.video_tab).setOnClickListener(v -> {});
        findViewById(R.id.music_tab).setOnClickListener(v ->
            Toast.makeText(this, "Music library coming soon", Toast.LENGTH_SHORT).show());
        findViewById(R.id.playlist_tab).setOnClickListener(v ->
            Toast.makeText(this, "Playlists coming soon", Toast.LENGTH_SHORT).show());

        libraryList.setOnItemClickListener((parent, view, position, id) ->
            openPlayer(videoUris.get(position), videoNames.get(position)));
        checkVideoPermission();
    }

    private void checkVideoPermission() {
        String permission = Build.VERSION.SDK_INT >= 33
            ? Manifest.permission.READ_MEDIA_VIDEO : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadLibrary();
        } else requestPermissions(new String[]{permission}, 20);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 20 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) loadLibrary();
        else statusText.setText("Allow video access to show your videos");
    }

    private void loadLibrary() {
        videoUris.clear(); videoNames.clear(); folderNames.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.RELATIVE_PATH};
        try (Cursor cursor = getContentResolver().query(collection, projection, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int pathCol = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH);
                LinkedHashSet<String> folders = new LinkedHashSet<>();
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String name = cursor.getString(nameCol);
                    String path = pathCol >= 0 ? cursor.getString(pathCol) : "Videos";
                    videoUris.add(ContentUris.withAppendedId(collection, id));
                    videoNames.add(name == null ? "Video" : name);
                    if (path != null) {
                        String clean = path.replaceAll("/+$", "");
                        String[] parts = clean.split("/");
                        folders.add(parts.length == 0 ? "Videos" : parts[parts.length - 1]);
                    }
                }
                folderNames.addAll(folders);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not load videos", Toast.LENGTH_SHORT).show();
        }
        statusText.setText(videoNames.size() + " VIDEOS");
        folderCount.setText(folderNames.size() + " FOLDERS");
        libraryList.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, videoNames));
        buildRecent();
        buildFolders();
    }

    private void buildRecent() {
        recentContainer.removeAllViews();
        int count = Math.min(videoUris.size(), 8);
        for (int i = 0; i < count; i++) {
            final int index = i;
            TextView item = new TextView(this);
            item.setText("▶  " + videoNames.get(i));
            item.setTextColor(0xFFFFFFFF);
            item.setTextSize(13);
            item.setMaxLines(2);
            item.setPadding(dp(14), dp(18), dp(14), dp(18));
            item.setBackgroundColor(0xFF383838);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(190), dp(82));
            lp.setMargins(0, 0, dp(10), 0);
            recentContainer.addView(item, lp);
            item.setOnClickListener(v -> openPlayer(videoUris.get(index), videoNames.get(index)));
        }
    }

    private void buildFolders() {
        folderContainer.removeAllViews();
        for (String folder : folderNames) {
            TextView row = new TextView(this);
            row.setText("▰     " + folder);
            row.setTextColor(0xFFE5E5E5);
            row.setTextSize(16);
            row.setPadding(dp(18), dp(15), dp(12), dp(15));
            folderContainer.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void openPlayer(Uri uri, String name) {
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("video_uri", uri.toString());
        intent.putExtra("video_name", name);
        startActivity(intent);
    }

    private void showSearch() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine(true);
        input.setHint("Search videos");
        new androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Search").setView(input)
            .setPositiveButton("Search", (d, w) -> {
                String q = input.getText().toString().toLowerCase();
                ArrayList<String> filtered = new ArrayList<>();
                for (String name : videoNames) if (name.toLowerCase().contains(q)) filtered.add(name);
                libraryList.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, filtered));
                libraryList.setOnItemClickListener((p, v, pos, id) -> {
                    String selected = filtered.get(pos);
                    int original = videoNames.indexOf(selected);
                    if (original >= 0) openPlayer(videoUris.get(original), selected);
                });
            }).setNegativeButton("Cancel", null).show();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override protected void onResume() { super.onResume(); if (libraryList != null && videoUris.isEmpty()) checkVideoPermission(); }
}