package com.kenzi.bookshelf;

import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    public static class Hw {
        private final MainActivity a;
        Hw(MainActivity a) { this.a = a; }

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
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getBridge().getWebView().addJavascriptInterface(new Hw(this), "AndroidBridge");
    }
}
