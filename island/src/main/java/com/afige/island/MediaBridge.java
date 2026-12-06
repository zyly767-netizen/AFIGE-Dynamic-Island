package com.afige.island;

import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;

/** 保存当前的音乐控制器，供岛上按钮调用。 */
public class MediaBridge {

    private static volatile MediaController controller;

    public static void set(MediaController c) {
        controller = c;
    }

    public static boolean isPlaying() {
        MediaController c = controller;
        if (c == null) {
            return false;
        }
        PlaybackState st = c.getPlaybackState();
        return st != null && st.getState() == PlaybackState.STATE_PLAYING;
    }

    public static void toggle() {
        MediaController c = controller;
        if (c == null) {
            return;
        }
        if (isPlaying()) {
            c.getTransportControls().pause();
        } else {
            c.getTransportControls().play();
        }
    }

    public static void next() {
        MediaController c = controller;
        if (c != null) {
            c.getTransportControls().skipToNext();
        }
    }

    public static void prev() {
        MediaController c = controller;
        if (c != null) {
            c.getTransportControls().skipToPrevious();
        }
    }
}
