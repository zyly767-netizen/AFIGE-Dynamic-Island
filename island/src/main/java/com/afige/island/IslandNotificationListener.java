package com.afige.island;

import android.app.Notification;
import android.content.ComponentName;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * 通知上岛 + 音乐岛（音乐优先）。
 */
public class IslandNotificationListener extends NotificationListenerService {

    private MediaSessionManager sessionManager;
    private ComponentName listenerComponent;
    private final Handler musicHandler = new Handler(Looper.getMainLooper());
    private String lastMusicPkg = null;

    private final Runnable musicPoll = new Runnable() {
        @Override
        public void run() {
            pollMusic();
            musicHandler.postDelayed(this, 3000);
        }
    };

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        Diag.connected = true;
        IslandLog.log(this, "listener connected");
        try {
            sessionManager = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
            listenerComponent = new ComponentName(this, IslandNotificationListener.class);
            // 音乐轮询改到 IslandService 里做（更可靠），这里不再启动
        } catch (Throwable t) {
            IslandLog.log(this, "media session init failed: " + t);
        }
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        musicHandler.removeCallbacks(musicPoll);
    }

    /** 直接读 MediaSession：所有音乐软件通用，不依赖通知 */
    private void pollMusic() {
        try {
            if (!Prefs.musicIsland(this) || sessionManager == null || listenerComponent == null) {
                return;
            }
            java.util.List<MediaController> list = sessionManager.getActiveSessions(listenerComponent);
            for (MediaController c : list) {
                PlaybackState st = c.getPlaybackState();
                if (st == null) {
                    continue;
                }
                int state = st.getState();
                if (state != PlaybackState.STATE_PLAYING
                        && state != PlaybackState.STATE_PAUSED) {
                    continue;
                }
                boolean playing = state == PlaybackState.STATE_PLAYING;
                boolean paused = state == PlaybackState.STATE_PAUSED;
                MediaMetadata md = c.getMetadata();
                if (md == null) {
                    continue;
                }
                String title = md.getString(MediaMetadata.METADATA_KEY_TITLE);
                String artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
                if (title == null || title.isEmpty()) {
                    continue;
                }
                String pkg = c.getPackageName();
                lastMusicPkg = pkg;
                MediaBridge.set(c);
                IslandBus.setMusic(pkg);
                MediaBridge.set(c);
                android.graphics.Bitmap art = null;
                try {
                    art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                    if (art == null) {
                        art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
                    }
                } catch (Throwable ignored) {
                }
                final boolean pausedNow = paused;
                final long pos = st.getPosition();
                final String song = title;
                final String singer = artist == null ? "" : artist;
                final android.graphics.Bitmap cover = art;
                LyricsFetcher.fetchLine(song, singer, pos, new LyricsFetcher.Callback() {
                    @Override
                    public void onLine(String line) {
                                    String body = (line != null && line.length() > 0)
                                    ? line : "♪ " + singer;
                        if (cover != null) {
                            IslandBus.showArt("com.tencent.qqmusic", song, body, cover);
                        } else {
                            IslandBus.show("com.tencent.qqmusic", song, body);
                        }
                    }
                });
                return;
            }
            // 没有在播放的会话：如果之前有音乐，收起卡片
            if (IslandBus.hasMusic()) {
                IslandBus.pauseMusic();
            }
        } catch (Throwable ignored) {
        }
    }

    /** 是否音乐类通知 */
    private boolean detectMusic(String pkg, Notification n) {
        if (!Prefs.musicIsland(this)) {
            return false;
        }
        java.util.HashSet<String> known = new java.util.HashSet<>();
        known.add("com.tencent.qqmusic");
        known.add("com.tencent.qqmusiclite");
        known.add("com.netease.cloudmusic");
        known.add("com.kugou.android");
        known.add("com.kuwo.music");
        known.add("cn.kuwo.player");
        known.add("com.ximalaya.ting.android");
        known.add("com.spotify.music");
        known.add("com.apple.android.music");
        known.add("com.migu.music");
        known.add("cmccwm.mobilemusic");
        if (known.contains(pkg)) {
            return true;
        }
        try {
            Bundle e = n.extras;
            if (e != null && e.get(Notification.EXTRA_MEDIA_SESSION) != null) {
                return true;
            }
            return Notification.CATEGORY_TRANSPORT.equals(n.category);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) {
            return;
        }
        String pkg = sbn.getPackageName();
        if (getPackageName().equals(pkg)) {
            return;
        }
        Notification n = sbn.getNotification();
        boolean music = detectMusic(pkg, n);
        boolean selected = music || Prefs.allApps(this) || Prefs.apps(this).contains(pkg);
        Diag.onEvent(pkg, selected ? "已选中→上岛" : "未选中→忽略");
        IslandLog.log(this, "notif pkg=" + pkg + " selected=" + selected + " music=" + music);
        if (!selected) {
            return;
        }
        // 音乐通知通常是常驻前台服务通知，不能因为 ONGOING 就丢掉
        if (!music
                && (n.flags & Notification.FLAG_ONGOING_EVENT) != 0
                && (n.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) {
            return;
        }
        // 音乐岛优先：播放中不让普通通知抢显示
        if (!music && IslandBus.hasMusic()) {
            IslandLog.log(this, "music playing, skip " + pkg);
            return;
        }
        Bundle extras = n.extras;
        if (extras == null) {
            return;
        }
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        if (text == null) {
            text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        }
        if (music) {
            CharSequence artist = extras.getCharSequence("android.media.metadata.ARTIST");
            if (artist == null) {
                artist = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);
            }
            if (artist == null) {
                artist = text;
            }
            IslandBus.setMusic(pkg);
            lastMusicPkg = pkg;
            text = "♪ " + (artist == null ? "" : artist);
        }
        try {
            if (n.contentIntent != null && !music) {
                IslandBus.setAction(n.contentIntent);
            } else if (!music) {
                IslandBus.clearAction();
            }
            IslandBus.show(pkg, title == null ? "" : title.toString(),
                    text == null ? "" : text.toString());
        } catch (Throwable t2) {
            IslandLog.log(this, "show failed: " + t2);
        }

        // 不再撤掉系统通知：保留通知栏里的那条，只是上岛显示
        // （横幅是否弹出由系统/该应用的通知重要性决定，第三方应用无法单独关掉别家的横幅）
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null || sbn.getPackageName() == null) {
            return;
        }
        String pkg = sbn.getPackageName();
        // 暂停时媒体通知可能被系统移除，这里不清音乐岛，交给轮询判断
    }
}
