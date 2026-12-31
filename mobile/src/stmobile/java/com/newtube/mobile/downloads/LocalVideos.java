package com.newtube.mobile.downloads;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.annotation.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** MediaStore-backed phone video library. MeeTube downloads are filtered by exact registry entries and owned folders. */
public final class LocalVideos {
    public static final class Item {
        public final long id;
        public final Uri uri;
        public final String title;
        public final long durationMs;
        public final String folder;
        public final String folderLabel;

        Item(long id, Uri uri, String title, long durationMs, String folder, String folderLabel) {
            this.id = id;
            this.uri = uri;
            this.title = title;
            this.durationMs = durationMs;
            this.folder = folder;
            this.folderLabel = folderLabel;
        }
    }

    private LocalVideos() {}

    public static boolean allowed(Context context) {
        String permission = permission();
        return permission == null
                || context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    @Nullable
    public static String permission() {
        return Build.VERSION.SDK_INT >= 33
                ? android.Manifest.permission.READ_MEDIA_VIDEO
                : android.Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    public static int requestCode() {
        return 0x4c56; // LV
    }

    /** A pure filter seam used by tests: never matches by filename alone. */
    public static boolean shouldExclude(String relativePath, String dataPath,
                                        Set<String> exactUris, Set<String> exactPaths) {
        if (relativePath != null) {
            String rel = relativePath.replace('\\', '/').toLowerCase(Locale.ROOT);
            if (rel.startsWith("movies/meetube/")
                    || rel.startsWith("music/meetube/")
                    || rel.startsWith("download/meetube/")
                    || rel.startsWith("downloads/meetube/")) return true;
        }
        if (dataPath != null) {
            String path = dataPath.replace('\\', '/');
            String lower = path.toLowerCase(Locale.ROOT);
            if (exactPaths.contains(path)) return true;
            if (lower.contains("/android/media/") && lower.contains("/meetube/")) return true;
            if (lower.contains("/movies/meetube/")) return true;
            if (lower.contains("/downloads/meetube/")) return true;
            if (lower.contains("/download/meetube/")) return true;
        }
        return false;
    }

    public static List<Item> scan(Context context) {
        List<Item> out = new ArrayList<>();
        if (!allowed(context)) return out;

        Set<String> exactUris = new HashSet<>();
        Set<String> exactPaths = new HashSet<>();
        for (DownloadItem item : DownloadRegistry.instance(context).items()) {
            if (!item.song && item.outputUri != null) {
                exactUris.add(item.outputUri);
                Uri uri = Uri.parse(item.outputUri);
                if (uri.getScheme() == null || "file".equals(uri.getScheme())) {
                    exactPaths.add(uri.getPath() != null ? uri.getPath() : item.outputUri);
                }
            }
        }

        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        List<String> cols = new ArrayList<>();
        cols.add(MediaStore.Video.Media._ID);
        cols.add(MediaStore.Video.Media.DISPLAY_NAME);
        cols.add(MediaStore.Video.Media.DURATION);
        cols.add(MediaStore.Video.Media.DATA);
        if (Build.VERSION.SDK_INT >= 29) cols.add(MediaStore.Video.Media.RELATIVE_PATH);

        try (Cursor c = context.getContentResolver().query(collection, cols.toArray(new String[0]),
                MediaStore.Video.Media.IS_PENDING + "=0", null,
                MediaStore.Video.Media.DATE_MODIFIED + " DESC")) {
            while (c != null && c.moveToNext()) {
                long id = c.getLong(0);
                Uri uri = android.content.ContentUris.withAppendedId(collection, id);
                String exact = uri.toString();
                if (exactUris.contains(exact)) continue;

                String title = c.getString(1);
                long duration = c.getLong(2);
                String data = c.getString(3);
                String relative = Build.VERSION.SDK_INT >= 29 ? c.getString(4) : null;
                if (shouldExclude(relative, data, exactUris, exactPaths)) continue;

                String folder = folderOf(relative, data);
                String label = folderLabel(context, folder);
                out.add(new Item(id, uri, title != null ? title : "Video", duration, folder, label));
            }
        } catch (RuntimeException e) {
            android.util.Log.w("LocalVideos", "MediaStore video query failed", e);
        }
        return out;
    }

    static String folderOf(@Nullable String relative, @Nullable String data) {
        if (relative != null && !relative.isEmpty()) {
            String r = relative.replace('\\', '/');
            if (r.endsWith("/")) r = r.substring(0, r.length() - 1);
            return r.isEmpty() ? "Other" : r;
        }
        if (data != null) {
            File f = new File(data);
            return f.getParent() != null ? f.getParent() : "Other";
        }
        return "Other";
    }

    static String folderLabel(Context context, String folder) {
        String slash = folder.replace('\\', '/');
        String root = android.os.Environment.getExternalStorageDirectory().getAbsolutePath().replace('\\', '/') + "/";
        if (slash.startsWith(root)) slash = slash.substring(root.length());
        int last = slash.lastIndexOf('/');
        return last >= 0 && last + 1 < slash.length() ? slash.substring(last + 1) : slash;
    }

    public static Map<String, List<Item>> folders(List<Item> items) {
        Map<String, List<Item>> folders = new LinkedHashMap<>();
        for (Item item : items) {
            List<Item> list = folders.get(item.folder);
            if (list == null) folders.put(item.folder, list = new ArrayList<>());
            list.add(item);
        }
        return folders;
    }
}
