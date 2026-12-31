package com.newtube.mobile.ui.browse;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.newtube.mobile.downloads.LocalVideos;
import com.newtube.mobile.ui.common.MobileActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The in-app Library view for independently stored phone videos. */
public final class LocalVideosActivity extends MobileActivity {
    private RecyclerView mList;
    private ProgressBar mLoading;
    private TextView mEmpty;
    private TextView mTitle;
    private TextView mRefresh;
    private final List<Row> mRows = new ArrayList<>();
    @Nullable private String mFolder;
    @Nullable private Map<String, List<LocalVideos.Item>> mFolders;

    private static final class Row {
        final boolean folder;
        @Nullable final String name;
        @Nullable final String label;
        @Nullable final LocalVideos.Item item;
        final int count;

        Row(String name, String label, int count) { folder = true; this.name = name; this.label = label; this.item = null; this.count = count; }
        Row(LocalVideos.Item item) { folder = false; this.name = null; this.label = null; this.item = item; this.count = 0; }
    }

    @Override
    protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        int dp = Math.round(getResources().getDisplayMetrics().density);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getResources().getColor(R.color.mobile_color_background, getTheme()));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(16 * dp, 12 * dp, 12 * dp, 8 * dp);
        TextView back = new TextView(this);
        back.setText("\u2190");
        back.setTextSize(24);
        back.setPadding(0, 0, 12 * dp, 0);
        back.setOnClickListener(v -> onBackPressed());
        mTitle = new TextView(this);
        mTitle.setText(R.string.mobile_local_videos);
        mTitle.setTextSize(20);
        mTitle.setTextColor(getResources().getColor(R.color.mobile_color_on_surface, getTheme()));
        mTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        mRefresh = new TextView(this);
        mRefresh.setText(R.string.mobile_local_videos_refresh);
        mRefresh.setTextColor(getResources().getColor(R.color.mobile_color_on_surface, getTheme()));
        mRefresh.setPadding(12 * dp, 12 * dp, 12 * dp, 12 * dp);
        mRefresh.setOnClickListener(v -> load());
        bar.addView(back);
        bar.addView(mTitle);
        bar.addView(mRefresh);
        column.addView(bar);

        mLoading = new ProgressBar(this);
        mLoading.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) mLoading.getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;
        mLoading.setVisibility(View.GONE);
        column.addView(mLoading);

        mEmpty = new TextView(this);
        mEmpty.setGravity(Gravity.CENTER);
        mEmpty.setPadding(24 * dp, 24 * dp, 24 * dp, 24 * dp);
        mEmpty.setText(R.string.mobile_local_videos_empty);
        mEmpty.setTextColor(getResources().getColor(R.color.mobile_color_on_surface, getTheme()));
        mEmpty.setVisibility(View.GONE);
        column.addView(mEmpty);

        mList = new RecyclerView(this);
        mList.setLayoutManager(new LinearLayoutManager(this));
        mList.setAdapter(new Adapter());
        mList.setClipToPadding(false);
        mList.setPadding(12 * dp, 4 * dp, 12 * dp, 24 * dp);
        column.addView(mList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        load();
    }

    private void load() {
        if (!LocalVideos.allowed(this)) {
            requestPermissions(new String[]{LocalVideos.permission()}, LocalVideos.requestCode());
            return;
        }
        mLoading.setVisibility(View.VISIBLE);
        mEmpty.setVisibility(View.GONE);
        mRefresh.setEnabled(false);
        new Thread(() -> {
            List<LocalVideos.Item> items = LocalVideos.scan(this);
            runOnUiThread(() -> {
                mLoading.setVisibility(View.GONE);
                mRefresh.setEnabled(true);
                mFolders = LocalVideos.folders(items);
                rebuild();
            });
        }, "meetube-local-videos").start();
    }

    private void rebuild() {
        mRows.clear();
        if (mFolder == null) {
            if (mFolders != null) for (Map.Entry<String, List<LocalVideos.Item>> folder : mFolders.entrySet()) {
                mRows.add(new Row(folder.getKey(), folder.getValue().get(0).folderLabel, folder.getValue().size()));
            }
        } else {
            List<LocalVideos.Item> items = mFolders != null ? mFolders.get(mFolder) : null;
            if (items != null) for (LocalVideos.Item item : items) mRows.add(new Row(item));
            mTitle.setText(mFolder == null ? getString(R.string.mobile_local_videos) : folderLabel(mFolder));
        }
        if (mFolder == null) mTitle.setText(R.string.mobile_local_videos);
        mEmpty.setVisibility(mRows.isEmpty() ? View.VISIBLE : View.GONE);
        mList.getAdapter().notifyDataSetChanged();
    }

    private String folderLabel(String folder) {
        if (mFolders == null) return folder;
        List<LocalVideos.Item> items = mFolders.get(folder);
        return items != null && !items.isEmpty() ? items.get(0).folderLabel : folder;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LocalVideos.requestCode()) load();
    }

    @Override
    public void onBackPressed() {
        if (mFolder != null) {
            mFolder = null;
            rebuild();
        } else {
            super.onBackPressed();
        }
    }

    private final class Adapter extends RecyclerView.Adapter<VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            int dp = Math.round(parent.getResources().getDisplayMetrics().density);
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(8 * dp, 8 * dp, 8 * dp, 8 * dp);
            row.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            ImageView thumb = new ImageView(parent.getContext());
            thumb.setLayoutParams(new LinearLayout.LayoutParams(128 * dp, 72 * dp));
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setClipToOutline(true);
            LinearLayout text = new LinearLayout(parent.getContext());
            text.setOrientation(LinearLayout.VERTICAL);
            text.setPadding(12 * dp, 4 * dp, 4 * dp, 4 * dp);
            text.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView title = new TextView(parent.getContext());
            title.setTextColor(getResources().getColor(R.color.mobile_color_on_surface, getTheme()));
            title.setTextSize(16);
            TextView meta = new TextView(parent.getContext());
            meta.setTextColor(getResources().getColor(R.color.mobile_color_on_surface_secondary, getTheme()));
            meta.setTextSize(13);
            text.addView(title);
            text.addView(meta);
            row.addView(thumb);
            row.addView(text);
            return new VH(row, thumb, title, meta);
        }

        @Override public void onBindViewHolder(@NonNull VH h, int position) {
            Row row = mRows.get(position);
            if (row.folder) {
                h.title.setText(row.label);
                h.meta.setText(getResources().getQuantityString(R.plurals.mobile_local_videos_folder_count, row.count, row.count));
                h.thumb.setImageResource(R.drawable.ic_meetune_card_local);
                h.itemView.setOnClickListener(v -> {
                    mFolder = row.name;
                    rebuild();
                });
            } else {
                LocalVideos.Item item = row.item;
                h.title.setText(item.title);
                h.meta.setText(item.folderLabel + "  \u2022  " + formatDuration(item.durationMs));
                Glide.with(h.thumb).load(item.uri).thumbnail(0.1f).into(h.thumb);
                h.itemView.setOnClickListener(v -> play(item));
            }
        }
        @Override public int getItemCount() { return mRows.size(); }
    }

    private static final class VH extends RecyclerView.ViewHolder {
        final ImageView thumb;
        final TextView title;
        final TextView meta;
        VH(View itemView, ImageView thumb, TextView title, TextView meta) {
            super(itemView); this.thumb = thumb; this.title = title; this.meta = meta;
        }
    }

    private String formatDuration(long ms) {
        if (ms <= 0) return getString(R.string.mobile_local_videos_unknown_duration);
        return android.text.format.DateUtils.formatElapsedTime(ms / 1000);
    }

    private void play(LocalVideos.Item item) {
        List<LocalVideos.Item> items = mFolder != null && mFolders != null
                ? mFolders.get(mFolder) : null;
        if (items == null) items = new ArrayList<>();

        Playlist playlist = Playlist.instance();
        playlist.clear();
        Video current = null;
        for (LocalVideos.Item local : items) {
            Video video = new Video();
            video.videoId = "local-video:" + local.id;
            video.title = local.title;
            video.author = local.folderLabel;
            video.cardImageUrl = local.uri.toString();
            video.localUri = local.uri.toString();
            playlist.add(video);
            if (local.id == item.id) current = video;
        }
        if (current == null) {
            current = new Video();
            current.videoId = "local-video:" + item.id;
            current.title = item.title;
            current.author = item.folderLabel;
            current.cardImageUrl = item.uri.toString();
            current.localUri = item.uri.toString();
        }
        if (!items.isEmpty()) playlist.setCurrent(current);
        PlaybackPresenter.instance(this).openVideo(current);
    }
}
