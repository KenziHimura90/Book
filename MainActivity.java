package com.kenzi.bookshelf;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends BridgeActivity {

    static final int REQ_AUDIO = 7711;

    MediaPlayer mp;
    final ArrayList<String> list = new ArrayList<String>();
    int idx = 0;
    boolean prepared = false;
    boolean wantPlay = false;
    boolean stopAtEnd = false;
    float speed = 1f;
    final Handler h = new Handler(Looper.getMainLooper());
    Runnable sleepRun = null;
    AudioManager am;

    final AudioManager.OnAudioFocusChangeListener focus = new AudioManager.OnAudioFocusChangeListener() {
        public void onAudioFocusChange(int change) {
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                doPause();
            }
        }
    };

    static void put(JSONObject o, String k, Object v) {
        try {
            o.put(k, v);
        } catch (Exception e) {
        }
    }

    void js(final String code) {
        runOnUiThread(new Runnable() {
            public void run() {
                try {
                    getBridge().getWebView().evaluateJavascript(code, null);
                } catch (Exception e) {
                }
            }
        });
    }

    void ev(String name, int a, int b) {
        js("window.onAudioEvent&&window.onAudioEvent('" + name + "'," + a + "," + b + ")");
    }

    void releasePlayer() {
        prepared = false;
        if (mp != null) {
            try {
                mp.setOnPreparedListener(null);
                mp.setOnCompletionListener(null);
                mp.setOnErrorListener(null);
                mp.release();
            } catch (Exception e) {
            }
            mp = null;
        }
    }

    void applySpeed() {
        try {
            if (mp != null) {
                mp.setPlaybackParams(new PlaybackParams().setSpeed(speed));
            }
        } catch (Exception e) {
        }
    }

    void startPlayback() {
        if (mp == null || !prepared) return;
        try {
            if (am != null) am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            applySpeed();
            mp.start();
        } catch (Exception e) {
        }
    }

    void doPause() {
        wantPlay = false;
        try {
            if (mp != null && prepared && mp.isPlaying()) mp.pause();
        } catch (Exception e) {
        }
    }

    void doPlay() {
        wantPlay = true;
        startPlayback();
    }

    boolean isPlayingNow() {
        try {
            return mp != null && prepared && mp.isPlaying();
        } catch (Exception e) {
            return false;
        }
    }

    void openTrack(int i, final int startMs, boolean play) {
        if (i < 0 || i >= list.size()) return;
        releasePlayer();
        idx = i;
        wantPlay = play;
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build());
            try {
                mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            } catch (Exception e) {
            }
            mp.setDataSource(this, Uri.parse(list.get(i)));
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer m) {
                    prepared = true;
                    try {
                        if (startMs > 0) m.seekTo(startMs);
                    } catch (Exception e) {
                    }
                    if (wantPlay) startPlayback();
                    int d = 0;
                    try {
                        d = m.getDuration();
                    } catch (Exception e) {
                    }
                    ev("prepared", idx, d);
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer m) {
                    h.post(new Runnable() {
                        public void run() {
                            if (stopAtEnd) {
                                stopAtEnd = false;
                                wantPlay = false;
                                ev("stopped", idx, 0);
                                return;
                            }
                            if (idx < list.size() - 1) {
                                openTrack(idx + 1, 0, true);
                                ev("track", idx, 0);
                            } else {
                                wantPlay = false;
                                ev("done", idx, 0);
                            }
                        }
                    });
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer m, int what, int extra) {
                    ev("error", idx, what);
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Exception e) {
            ev("error", idx, -1);
        }
    }

    void doLoad(String json, int i, int ms, boolean play, float sp) {
        try {
            JSONArray a = new JSONArray(json);
            list.clear();
            for (int k = 0; k < a.length(); k++) {
                String u = a.getString(k);
                if (u != null && u.startsWith("content://")) list.add(u);
            }
            if (list.isEmpty()) {
                ev("error", 0, -3);
                return;
            }
            speed = sp > 0 ? sp : 1f;
            stopAtEnd = false;
            openTrack(i, ms, play);
        } catch (Exception e) {
            ev("error", 0, -2);
        }
    }

    void doNext() {
        boolean pl = wantPlay || isPlayingNow();
        if (idx < list.size() - 1) openTrack(idx + 1, 0, pl);
    }

    void doPrev() {
        boolean pl = wantPlay || isPlayingNow();
        int pos = 0;
        try {
            if (mp != null && prepared) pos = mp.getCurrentPosition();
        } catch (Exception e) {
        }
        if (pos > 3000 || idx == 0) {
            try {
                if (mp != null && prepared) mp.seekTo(0);
            } catch (Exception e) {
            }
        } else {
            openTrack(idx - 1, 0, pl);
        }
    }

    void doSkip(int delta) {
        if (mp == null || !prepared) return;
        try {
            int t = mp.getCurrentPosition() + delta;
            if (t < 0) t = 0;
            if (t >= mp.getDuration()) doNext();
            else mp.seekTo(t);
        } catch (Exception e) {
        }
    }

    void doSeek(int ms) {
        try {
            if (mp != null && prepared) mp.seekTo(ms);
        } catch (Exception e) {
        }
    }

    void doSpeed(float sp) {
        speed = sp > 0 ? sp : 1f;
        if (isPlayingNow()) applySpeed();
    }

    void doSleep(int minutes) {
        if (sleepRun != null) {
            h.removeCallbacks(sleepRun);
            sleepRun = null;
        }
        if (minutes > 600) minutes = 600;
        if (minutes > 0) {
            sleepRun = new Runnable() {
                public void run() {
                    doPause();
                    ev("stopped", idx, 0);
                }
            };
            h.postDelayed(sleepRun, minutes * 60000L);
        }
    }

    void doRelease() {
        doSleep(0);
        wantPlay = false;
        stopAtEnd = false;
        releasePlayer();
        list.clear();
        try {
            if (am != null) am.abandonAudioFocus(focus);
        } catch (Exception e) {
        }
    }

    String stateJson() {
        JSONObject o = new JSONObject();
        int pos = 0;
        int dur = 0;
        boolean pl = false;
        boolean ok = false;
        try {
            if (mp != null && prepared) {
                ok = true;
                pos = mp.getCurrentPosition();
                dur = mp.getDuration();
                pl = mp.isPlaying();
            }
        } catch (Exception e) {
        }
        put(o, "i", idx);
        put(o, "ok", ok);
        put(o, "pos", pos);
        put(o, "dur", dur);
        put(o, "playing", pl);
        return o.toString();
    }

    void pickAudio() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_AUDIO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_AUDIO) return;
        if (res != RESULT_OK || data == null) {
            js("window.onAudioPicked&&window.onAudioPicked({files:[]})");
            return;
        }
        final ArrayList<Uri> uris = new ArrayList<Uri>();
        ClipData cd = data.getClipData();
        if (cd != null) {
            for (int k = 0; k < cd.getItemCount(); k++) uris.add(cd.getItemAt(k).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        js("window.onAudioBusy&&window.onAudioBusy()");
        new Thread(new Runnable() {
            public void run() {
                processPicked(uris);
            }
        }).start();
    }

    String coverOf(byte[] pic) {
        try {
            Bitmap b = BitmapFactory.decodeByteArray(pic, 0, pic.length);
            if (b == null || b.getWidth() <= 0) return "";
            int w = 220;
            int hh = Math.max(1, b.getHeight() * w / b.getWidth());
            Bitmap s = Bitmap.createScaledBitmap(b, w, hh, true);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            s.compress(Bitmap.CompressFormat.JPEG, 75, bo);
            return "data:image/jpeg;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    void processPicked(ArrayList<Uri> uris) {
        JSONObject root = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            for (int k = 0; k < uris.size(); k++) {
                Uri u = uris.get(k);
                try {
                    getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception e) {
                }
                JSONObject o = new JSONObject();
                put(o, "uri", u.toString());
                String name = "";
                long size = 0;
                Cursor c = null;
                try {
                    c = getContentResolver().query(u, null, null, null, null);
                    if (c != null && c.moveToFirst()) {
                        int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        int si = c.getColumnIndex(OpenableColumns.SIZE);
                        if (ni >= 0) name = c.getString(ni);
                        if (si >= 0 && !c.isNull(si)) size = c.getLong(si);
                    }
                } catch (Exception e) {
                } finally {
                    if (c != null) c.close();
                }
                put(o, "name", name == null ? "" : name);
                put(o, "size", size);
                long dur = 0;
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                try {
                    r.setDataSource(this, u);
                    String d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                    if (d != null) dur = Long.parseLong(d);
                    if (k == 0) {
                        String al = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
                        String ar = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
                        if (al != null) put(root, "album", al);
                        if (ar != null) put(root, "artist", ar);
                        byte[] pic = r.getEmbeddedPicture();
                        if (pic != null) {
                            String cv = coverOf(pic);
                            if (cv.length() > 0) put(root, "cover", cv);
                        }
                    }
                } catch (Exception e) {
                } finally {
                    try {
                        r.release();
                    } catch (Exception e) {
                    }
                }
                put(o, "dur", dur);
                arr.put(o);
            }
        } catch (Exception e) {
        }
        put(root, "files", arr);
        js("window.onAudioPicked&&window.onAudioPicked(" + root.toString() + ")");
    }

    public static class Hw {
        private final MainActivity a;

        Hw(MainActivity a) {
            this.a = a;
        }

        @JavascriptInterface
        public void setBrightness(final float v) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    WindowManager.LayoutParams lp = a.getWindow().getAttributes();
                    lp.screenBrightness = v;
                    a.getWindow().setAttributes(lp);
                }
            });
        }

        @JavascriptInterface
        public void keepAwake(final boolean on) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    if (on) a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    else a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
        }

        @JavascriptInterface
        public void pickAudio() {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.pickAudio();
                }
            });
        }

        @JavascriptInterface
        public void load(final String json, final int i, final int ms, final boolean play, final float sp) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doLoad(json, i, ms, play, sp);
                }
            });
        }

        @JavascriptInterface
        public void openTrack(final int i, final int ms, final boolean play) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.openTrack(i, ms, play);
                }
            });
        }

        @JavascriptInterface
        public void toggle() {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    if (a.isPlayingNow()) a.doPause();
                    else a.doPlay();
                }
            });
        }

        @JavascriptInterface
        public void skip(final int ms) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doSkip(ms);
                }
            });
        }

        @JavascriptInterface
        public void seekTo(final int ms) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doSeek(ms);
                }
            });
        }

        @JavascriptInterface
        public void next() {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doNext();
                }
            });
        }

        @JavascriptInterface
        public void prev() {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doPrev();
                }
            });
        }

        @JavascriptInterface
        public void setSpeed(final float sp) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doSpeed(sp);
                }
            });
        }

        @JavascriptInterface
        public void setSleep(final int minutes) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doSleep(minutes);
                }
            });
        }

        @JavascriptInterface
        public void setStopAtEnd(final boolean on) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.stopAtEnd = on;
                }
            });
        }

        @JavascriptInterface
        public void release() {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    a.doRelease();
                }
            });
        }

        @JavascriptInterface
        public String getState() {
            return a.stateJson();
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        getBridge().getWebView().addJavascriptInterface(new Hw(this), "AndroidBridge");
    }

    @Override
    public void onDestroy() {
        doRelease();
        super.onDestroy();
    }
}
