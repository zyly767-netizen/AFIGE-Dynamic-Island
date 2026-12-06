package com.afige.island.glx;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;

/** 探针：逐个加载 Compose 相关类，把缺哪个写到文件里 */
public class GlassProbeActivity extends Activity {

    private static final String[] CLASSES = {
            "androidx.activity.ComponentActivity",
            "androidx.activity.compose.ComponentActivityKt",
            "androidx.compose.ui.platform.ComposeView",
            "androidx.compose.ui.platform.AndroidComposeView",
            "androidx.compose.runtime.Composer",
            "androidx.compose.runtime.Recomposer",
            "androidx.compose.runtime.snapshots.Snapshot",
            "androidx.compose.ui.graphics.layer.GraphicsLayer",
            "androidx.compose.ui.graphics.layer.GraphicsLayerKt",
            "androidx.compose.ui.graphics.drawscope.DrawScope",
            "androidx.compose.ui.graphics.RenderEffect",
            "androidx.compose.foundation.layout.RowKt",
            "androidx.compose.foundation.text.BasicTextKt",
            "com.kyant.backdrop.Backdrop",
            "com.kyant.backdrop.backdrops.LayerBackdropKt",
            "com.kyant.backdrop.DrawBackdropModifierKt",
            "com.kyant.backdrop.effects.BlurKt",
            "com.kyant.shapes.RoundedRectangularShape",
            "androidx.lifecycle.ViewModelStoreOwner",
            "androidx.savedstate.SavedStateRegistryOwner",
            "androidx.lifecycle.HasDefaultViewModelProviderFactory",
            "com.afige.island.glass.GlassWebActivity",
            "com.afige.island.glass.GlassRootKt",
            "kotlin.jvm.internal.Intrinsics",
            "kotlinx.coroutines.CoroutineScope",
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        StringBuilder sb = new StringBuilder();
        for (String c : CLASSES) {
            try {
                Class.forName(c);
                sb.append("OK    ").append(c).append('\n');
            } catch (Throwable t) {
                sb.append("FAIL  ").append(c).append("  →  ").append(t).append('\n');
            }
        }
        try {
            File dir = new File("/sdcard/Download/AFIGE");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "glass-probe.txt");
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(sb.toString().getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {
        }
        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextSize(11f);
        tv.setPadding(40, 160, 40, 40);
        ScrollView sv = new ScrollView(this);
        sv.addView(tv);
        setContentView(sv);
    }
}
