package com.melati.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private LinearLayout root, content;
    private SharedPreferences prefs;
    private WebView web;
    private TextView progressText;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("melati_progress", MODE_PRIVATE);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(246,248,247));

        TextView header = new TextView(this);
        header.setText("Melati AI Assistant");
        header.setTextSize(21);
        header.setTextColor(Color.WHITE);
        header.setPadding(18,18,18,18);
        header.setBackgroundColor(Color.rgb(16,76,66));
        root.addView(header);

        LinearLayout nav = new LinearLayout(this);
        nav.setPadding(8,8,8,8);
        Button site = makeButton("Buka Pelatihan");
        Button tracker = makeButton("Progres Modul");
        nav.addView(site, new LinearLayout.LayoutParams(0, -2, 1));
        nav.addView(tracker, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(nav);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        site.setOnClickListener(v -> showSite());
        tracker.setOnClickListener(v -> showTracker());
        showSite();
    }

    private Button makeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        return b;
    }

    private void showSite() {
        content.removeAllViews();
        LinearLayout bar = new LinearLayout(this);
        EditText address = new EditText(this);
        address.setSingleLine(true);
        address.setText("https://melati-learninghubs.lovable.app");
        Button go = makeButton("Buka");
        bar.addView(address, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(go);
        content.addView(bar);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        content.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        go.setOnClickListener(v -> {
            String url = address.getText().toString().trim();
            if (!url.startsWith("https://")) {
                Toast.makeText(this, "Gunakan alamat HTTPS yang valid", Toast.LENGTH_SHORT).show();
                return;
            }
            web.loadUrl(url);
        });
        web.loadUrl("https://melati-learninghubs.lovable.app");
    }

    private void showTracker() {
        content.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(16,8,16,16);
        TextView intro = new TextView(this);
        intro.setText("Centang modul setelah Anda menyelesaikannya di situs pelatihan. Status tersimpan di perangkat.");
        intro.setTextSize(15);
        list.addView(intro);

        progressText = new TextView(this);
        progressText.setTextSize(17);
        progressText.setPadding(0,12,0,12);
        list.addView(progressText);

        for (int i=1; i<=22; i++) {
            final String key = "module_" + i;
            CheckBox cb = new CheckBox(this);
            cb.setText("Modul " + i);
            cb.setTextSize(16);
            cb.setChecked(prefs.getBoolean(key, false));
            cb.setOnCheckedChangeListener((button, checked) -> {
                prefs.edit().putBoolean(key, checked).apply();
                updateProgress();
            });
            list.addView(cb);
        }

        Button reset = makeButton("Reset progres");
        reset.setOnClickListener(v -> {
            SharedPreferences.Editor e = prefs.edit();
            for (int i=1; i<=22; i++) e.putBoolean("module_" + i, false);
            e.apply();
            showTracker();
        });
        list.addView(reset);
        scroll.addView(list);
        content.addView(scroll);
        updateProgress();
    }

    private void updateProgress() {
        int done = 0;
        for (int i=1; i<=22; i++) if (prefs.getBoolean("module_" + i, false)) done++;
        if (progressText != null) progressText.setText("Progres: " + done + " dari 22 modul (" + (done * 100 / 22) + "%)");
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
