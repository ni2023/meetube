package com.newtube.mobile.downloads;

import org.junit.Test;

import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocalVideosTest {
    @Test
    public void exactDownloadEntryIsExcluded() {
        assertTrue(LocalVideos.shouldExclude("Movies/",
                "/storage/emulated/0/Movies/home.mp4",
                Collections.emptySet(),
                new HashSet<>(java.util.Arrays.asList("/storage/emulated/0/Movies/home.mp4"))));
        assertTrue(LocalVideos.shouldExclude("Movies/MeeTube/",
                "/storage/emulated/0/Movies/MeeTube/clip.mp4",
                Collections.emptySet(), Collections.emptySet()));
    }

    @Test
    public void unrelatedVideosRemainIncluded() {
        assertFalse(LocalVideos.shouldExclude("DCIM/Camera/",
                "/storage/emulated/0/DCIM/Camera/family.mp4",
                Collections.emptySet(), Collections.emptySet()));
        assertFalse(LocalVideos.shouldExclude("Movies/",
                "/storage/emulated/0/Movies/family.mp4",
                Collections.emptySet(), Collections.emptySet()));
    }

    @Test
    public void exactAndOwnedPathsAreSeparated() {
        assertTrue(LocalVideos.shouldExclude("Movies/",
                "/storage/emulated/0/Movies/home.mp4",
                Collections.emptySet(),
                new HashSet<>(java.util.Arrays.asList("/storage/emulated/0/Movies/home.mp4"))));
        assertTrue(LocalVideos.shouldExclude("Movies/MeeTube/",
                "/storage/emulated/0/Movies/MeeTube/unrelated.mp4",
                Collections.emptySet(), Collections.emptySet()));
    }
}
