package com.zatt.videoplayer;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.Locale;

public class FolderActivity extends AppCompatActivity {
    private final ArrayList<VideoItem> videos = new ArrayList<>();
    private String folderPath, folderName;
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private static class VideoItem {
        Uri uri; long id, duration, size; String name;
        VideoItem(Uri u, long i, long d, long s, String n) {
            uri=u; id=i; duration=d; size=s; name=n;
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_folder);
        folderPath = getIntent().getStringExtra("folder_path");
        folderName = getIntent().getStringExtra("folder_name");
        if (folderPath == null) folderPath = "";
        if (folderName == null) folderName = "Folder";
        ((TextView)findViewById(R.id.folder_title)).setText(folderName);
        findViewById(R.id.folder_back).setOnClickListener(v -> finish());
        loadVideos();
        ListView list = findViewById(R.id.folder_video_list);
        list.setAdapter(new VideoAdapter());
        list.setOnItemClickListener((parent, view, position, id) -> play(videos.get(position)));
    }

    private void loadVideos() {
        videos.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.RELATIVE_PATH, MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE};
        try (Cursor c = getContentResolver().query(collection, projection, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            if (c != null) {
                int idCol=c.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol=c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int pathCol=c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH);
                int durationCol=c.getColumnIndex(MediaStore.Video.Media.DURATION);
                int sizeCol=c.getColumnIndex(MediaStore.Video.Media.SIZE);
                while(c.moveToNext()) {
                    String path=pathCol>=0 ? c.getString(pathCol) : "";
                    if (path == null) path="";
                    path=path.replaceAll("/+$","")+"/";
                    if (!path.equals(folderPath)) continue;
                    long id=c.getLong(idCol);
                    String name=c.getString(nameCol);
                    videos.add(new VideoItem(ContentUris.withAppendedId(collection,id), id,
                            durationCol>=0?c.getLong(durationCol):0,
                            sizeCol>=0?c.getLong(sizeCol):0,
                            name==null?"Video":name));
                }
            }
        } catch(Exception e) {
            Toast.makeText(this,"Could not load this folder",Toast.LENGTH_SHORT).show();
        }
        long total=0;
        for(VideoItem item:videos) total+=item.size;
        ((TextView)findViewById(R.id.folder_summary)).setText(
                videos.size()+" VIDEOS     "+formatSize(total));
    }

    private void play(VideoItem item) {
        Intent intent=new Intent(this,PlayerActivity.class);
        intent.putExtra("video_uri",item.uri.toString());
        intent.putExtra("video_name",item.name);
        startActivity(intent);
    }

    private String formatDuration(long millis) {
        long sec=millis/1000, h=sec/3600, m=(sec%3600)/60, s=sec%60;
        return h>0?String.format(Locale.US,"%02d:%02d:%02d",h,m,s)
                :String.format(Locale.US,"%02d:%02d",m,s);
    }
    private String formatSize(long bytes) {
        if(bytes>=1024L*1024*1024) return String.format(Locale.US,"%.1f GB",bytes/(1024d*1024*1024));
        return String.format(Locale.US,"%.1f MB",bytes/(1024d*1024));
    }

    private class VideoAdapter extends BaseAdapter {
        @Override public int getCount(){return videos.size();}
        @Override public Object getItem(int p){return videos.get(p);}
        @Override public long getItemId(int p){return videos.get(p).id;}
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            VideoItem item=videos.get(position);
            LinearLayout row;
            if(recycled instanceof LinearLayout) row=(LinearLayout)recycled;
            else {
                row=new LinearLayout(FolderActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(dp(14),dp(12),dp(12),dp(12));
                ImageView thumb=new ImageView(FolderActivity.this);
                thumb.setId(1001);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                row.addView(thumb,new LinearLayout.LayoutParams(dp(108),dp(108)));
                LinearLayout details=new LinearLayout(FolderActivity.this);
                details.setOrientation(LinearLayout.VERTICAL);
                details.setGravity(Gravity.CENTER_VERTICAL);
                details.setPadding(dp(14),0,dp(4),0);
                TextView name=new TextView(FolderActivity.this);
                name.setId(1002); name.setTextColor(0xFFF0F0F0); name.setTextSize(14);
                name.setMaxLines(2); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                details.addView(name,new LinearLayout.LayoutParams(-1,-2));
                TextView duration=new TextView(FolderActivity.this);
                duration.setId(1003); duration.setTextColor(0xFFBBBBBB); duration.setTextSize(12);
                LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(-1,-2);
                dlp.topMargin=dp(8); details.addView(duration,dlp);
                row.addView(details,new LinearLayout.LayoutParams(0,-1,1));
                TextView more=new TextView(FolderActivity.this);
                more.setId(1004); more.setText("⋮"); more.setTextSize(25);
                more.setTextColor(0xFF888888); more.setGravity(Gravity.CENTER);
                row.addView(more,new LinearLayout.LayoutParams(dp(34),dp(64)));
            }
            ImageView image=row.findViewById(1001);
            TextView name=row.findViewById(1002), duration=row.findViewById(1003);
            TextView more=row.findViewById(1004);
            name.setText(item.name);
            duration.setText(formatDuration(item.duration));
            Bitmap bitmap=null;
            try {
                if(android.os.Build.VERSION.SDK_INT>=29)
                    bitmap=getContentResolver().loadThumbnail(item.uri,new android.util.Size(dp(216),dp(216)),null);
                else
                    bitmap=MediaStore.Video.Thumbnails.getThumbnail(getContentResolver(),item.id,
                            MediaStore.Video.Thumbnails.MINI_KIND,(BitmapFactory.Options)null);
            } catch(Exception ignored) { }
            if(bitmap!=null) image.setImageBitmap(bitmap);
            else image.setImageResource(android.R.drawable.ic_media_play);
            more.setOnClickListener(v -> {
                PopupMenu menu=new PopupMenu(FolderActivity.this,more);
                menu.getMenu().add("Play").setOnMenuItemClickListener(mi->{play(item);return true;});
                menu.getMenu().add("Details").setOnMenuItemClickListener(mi->{
                    new androidx.appcompat.app.AlertDialog.Builder(FolderActivity.this)
                        .setTitle(item.name).setMessage(formatDuration(item.duration)+" • "+formatSize(item.size))
                        .setPositiveButton("OK",null).show(); return true;
                });
                menu.show();
            });
            return row;
        }
    }
}