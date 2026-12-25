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
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private final ArrayList<Uri> videoUris = new ArrayList<>();
    private final ArrayList<String> videoNames = new ArrayList<>();
    private final ArrayList<String> videoPaths = new ArrayList<>();
    private final ArrayList<Integer> displayedIndexes = new ArrayList<>();
    private final LinkedHashMap<String, String> folders = new LinkedHashMap<>();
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
        findViewById(R.id.video_tab).setOnClickListener(v -> showAllVideos());
        findViewById(R.id.music_tab).setOnClickListener(v ->
            Toast.makeText(this, "Music library coming soon", Toast.LENGTH_SHORT).show());
        findViewById(R.id.playlist_tab).setOnClickListener(v ->
            Toast.makeText(this, "Playlists coming soon", Toast.LENGTH_SHORT).show());

        libraryList.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < displayedIndexes.size()) {
                int index = displayedIndexes.get(position);
                openPlayer(videoUris.get(index), videoNames.get(index));
            }
        });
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
        videoUris.clear();
        videoNames.clear();
        videoPaths.clear();
        folders.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.RELATIVE_PATH};
        try (Cursor cursor = getContentResolver().query(collection, projection, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int pathCol = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH);
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String name = cursor.getString(nameCol);
                    String path = pathCol >= 0 ? cursor.getString(pathCol) : null;
                    if (path == null || path.trim().isEmpty()) path = "Movies/";
                    path = path.replaceAll("/+$", "") + "/";
                    videoUris.add(ContentUris.withAppendedId(collection, id));
                    videoNames.add(name == null ? "Video" : name);
                    videoPaths.add(path);
                    String folderName = folderDisplayName(path);
                    folders.put(path, folderName);
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not load videos", Toast.LENGTH_SHORT).show();
        }
        folderCount.setText(folders.size() + " FOLDERS");
        buildRecent();
        buildFolders();
        showAllVideos();
    }

    private String folderDisplayName(String relativePath) {
        String clean = relativePath.replaceAll("/+$", "");
        int slash = clean.lastIndexOf('/');
        String name = slash >= 0 ? clean.substring(slash + 1) : clean;
        return name.isEmpty() ? "Videos" : name;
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
        for (Map.Entry<String, String> entry : folders.entrySet()) {
            String folderPath = entry.getKey();
            String folderName = entry.getValue();
            int count = 0;
            for (String path : videoPaths) if (path.equals(folderPath)) count++;
            TextView row = new TextView(this);
            row.setText("▰     " + folderName + "     " + count);
            row.setTextColor(0xFFE5E5E5);
            row.setTextSize(16);
            row.setPadding(dp(18), dp(15), dp(12), dp(15));
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            folderContainer.addView(row, new LinearLayout.LayoutParams(-1, -2));
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, FolderActivity.class);
                intent.putExtra("folder_path", folderPath);
                intent.putExtra("folder_name", folderName);
                startActivity(intent);
            });
        }
    }

    private void showAllVideos() {
        ArrayList<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < videoNames.size(); i++) indexes.add(i);
        showVideos(indexes, videoNames.size() + " VIDEOS");
    }

    private void showFolder(String folderPath, String folderName) {
        ArrayList<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < videoPaths.size(); i++) {
            if (videoPaths.get(i).equals(folderPath)) indexes.add(i);
        }
        showVideos(indexes, folderName + " • " + indexes.size() + " VIDEOS");
    }

    private void showVideos(ArrayList<Integer> indexes, String heading) {
        displayedIndexes.clear();
        displayedIndexes.addAll(indexes);
        ArrayList<String> names = new ArrayList<>();
        for (int index : indexes) names.add(videoNames.get(index));
        statusText.setText(heading);
        libraryList.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
        libraryList.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < displayedIndexes.size()) {
                int index = displayedIndexes.get(position);
                openPlayer(videoUris.get(index), videoNames.get(index));
            }
        });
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
                String q = input.getText().toString().toLowerCase(java.util.Locale.ROOT);
                ArrayList<Integer> indexes = new ArrayList<>();
                for (int i = 0; i < videoNames.size(); i++) {
                    if (videoNames.get(i).toLowerCase(java.util.Locale.ROOT).contains(q)) indexes.add(i);
                }
                showVideos(indexes, indexes.size() + " SEARCH RESULTS");
            }).setNegativeButton("Cancel", null).show();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override protected void onResume() {
        super.onResume();
        if (libraryList != null && videoUris.isEmpty()) checkVideoPermission();
    }
}