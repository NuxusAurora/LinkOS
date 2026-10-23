package dev.linkos.app.clipboard;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Bundle;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Separate APK/UID; uses only platform APIs so it can run without the target app's libraries. */
public final class ClipboardSourceActivity extends Activity {
    @Override public void onCreate(Bundle savedInstanceState) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(savedInstanceState);
        String value = getIntent().getStringExtra("text");
        final String text = value == null ? "island clipboard 文本" : value;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 64, 32, 32);
        root.setBackgroundColor(Color.WHITE);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(bars.left + 32, bars.top + 32, bars.right + 32, bars.bottom + 32);
            return insets;
        });
        TextView title = new TextView(this);
        title.setTextColor(Color.BLACK);
        title.setTextSize(20);
        title.setText("独立应用剪贴板测试");
        root.addView(title);
        Button copy = new Button(this);
        boolean automatic = getIntent().getBooleanExtra("automatic", false);
        copy.setText(automatic ? "复制" : "复制测试文本");
        copy.setOnClickListener(view -> {
            if (!getIntent().getBooleanExtra("stale", false))
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Test source", text));
            if (!automatic) copy.setText("已复制测试文本");
        });
        root.addView(copy);
        setContentView(root);
    }
}
