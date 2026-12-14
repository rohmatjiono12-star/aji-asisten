package com.melati.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.view.ViewGroup;

public class MainActivity extends Activity {
    private LinearLayout root, toolbar;
    private WebView web;
    private TextView status, report;
    private EditText nameField;
    private boolean botStarted = false;

    private final String siteUrl = "https://melati-learninghubs.lovable.app";

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(246,248,247));

        TextView header = new TextView(this);
        header.setText("Melati AI Assistant • Bot Pelatihan");
        header.setTextSize(19);
        header.setTextColor(Color.WHITE);
        header.setPadding(16,16,16,16);
        header.setBackgroundColor(Color.rgb(16,76,66));
        root.addView(header);

        toolbar = new LinearLayout(this);
        toolbar.setPadding(6,4,6,4);
        Button open = makeButton("Buka Situs");
        Button start = makeButton("Jalankan Bot");
        Button scan = makeButton("Analisis Materi");
        toolbar.addView(open, new LinearLayout.LayoutParams(0,-2,1));
        toolbar.addView(start, new LinearLayout.LayoutParams(0,-2,1));
        toolbar.addView(scan, new LinearLayout.LayoutParams(0,-2,1));
        root.addView(toolbar);

        nameField = new EditText(this);
        nameField.setSingleLine(true);
        nameField.setText("Rohmat Jiono");
        nameField.setHint("Nama peserta");
        nameField.setPadding(12,4,12,4);
        root.addView(nameField);

        status = new TextView(this);
        status.setText("Siap. Tekan Jalankan Bot untuk mengisi identitas dan memulai halaman pelatihan.");
        status.setTextColor(Color.rgb(20,80,70));
        status.setPadding(12,8,12,8);
        root.addView(status);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setDatabaseEnabled(true);
        web.addJavascriptInterface(new BotBridge(), "MelatiBot");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                status.setText("Halaman terbuka. Bot memeriksa konten...");
                view.postDelayed(() -> scanPage(), 1300);
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1,0,1));

        ScrollView outputScroll = new ScrollView(this);
        report = new TextView(this);
        report.setText("Hasil analisis materi akan tampil di sini.");
        report.setTextSize(13);
        report.setTextColor(Color.DKGRAY);
        report.setPadding(12,10,12,14);
        outputScroll.addView(report);
        root.addView(outputScroll, new LinearLayout.LayoutParams(-1, dp(145)));

        setContentView(root);
        open.setOnClickListener(v -> web.loadUrl(siteUrl));
        start.setOnClickListener(v -> runBot());
        scan.setOnClickListener(v -> scanPage());
        web.loadUrl(siteUrl);
    }

    private int dp(int n) {
        return (int)(n * getResources().getDisplayMetrics().density);
    }

    private Button makeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setAllCaps(false);
        return b;
    }

    private void runBot() {
        String name = nameField.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "Isi nama peserta terlebih dahulu", Toast.LENGTH_SHORT).show();
            return;
        }
        botStarted = true;
        status.setText("Bot berjalan: mengisi identitas peserta...");
        String safeName = name.replace("\\", "\\\\").replace("'", "\\'");
        String js = "(function(){"
          + "const wanted='" + safeName + "';"
          + "const visible=e=>!!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const fields=[...document.querySelectorAll('input')].filter(visible);"
          + "let f=fields.find(x=>/nama|name|jabatan|posisi/i.test((x.placeholder||'')+' '+(x.getAttribute('aria-label')||'')))||fields[0];"
          + "if(f){let setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(f,wanted);f.dispatchEvent(new Event('input',{bubbles:true}));f.dispatchEvent(new Event('change',{bubbles:true}));}"
          + "setTimeout(()=>{"
          + "let opts=[...document.querySelectorAll('button,[role=option],li,[role=listbox] *')].filter(visible);"
          + "let match=opts.find(e=>(e.innerText||'').trim().toLowerCase()===wanted.toLowerCase());"
          + "if(match){match.click();}"
          + "else {let manual=[...document.querySelectorAll('button,a,[role=button]')].find(e=>visible(e)&&/nama saya belum ada|tulis sendiri/i.test(e.innerText||''));if(manual)manual.click();}"
          + "setTimeout(()=>{"
          + "let fs=[...document.querySelectorAll('input')].filter(visible);"
          + "fs.forEach(x=>{let label=((x.placeholder||'')+' '+(x.getAttribute('aria-label')||'')+' '+(x.name||'')).toLowerCase();if(/nama/.test(label)&&!x.value){let s=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;s.call(x,wanted);x.dispatchEvent(new Event('input',{bubbles:true}));}if(/jabatan|posisi|pekerjaan/.test(label)){let s=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;s.call(x,'Staf Audit Pusat');x.dispatchEvent(new Event('input',{bubbles:true}));}});"
          + "let btn=[...document.querySelectorAll('button,[role=button]')].find(e=>visible(e)&&/mulai belajar/i.test(e.innerText||''));"
          + "if(btn){btn.click();window.MelatiBot.status('Identitas diproses. Menunggu halaman materi terbuka...');}else{window.MelatiBot.status('Nama sudah dicoba diisi. Pilihan nama atau formulir belum terdeteksi; periksa halaman yang tampil.');}"
          + "},900);"
          + "},900);"
          + "})();";
        web.evaluateJavascript(js, null);
    }

    private void scanPage() {
        if (web == null) return;
        String js = "(function(){"
          + "const vis=e=>!!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "let main=document.querySelector('main')||document.querySelector('[role=main]')||document.body;"
          + "let txt=(main.innerText||'').replace(/\\n{3,}/g,'\\n\\n').trim();"
          + "let controls=[...main.querySelectorAll('button,a,[role=button],input[type=radio],input[type=checkbox]')].filter(vis).map(e=>(e.innerText||e.getAttribute('aria-label')||e.value||e.type||'Kontrol').trim()).filter(Boolean);"
          + "window.MelatiBot.content(txt.slice(0,14000),controls.slice(0,80));"
          + "})();";
        web.evaluateJavascript(js, null);
    }

    private class BotBridge {
        @JavascriptInterface public void status(String s) {
            runOnUiThread(() -> status.setText(s));
        }
        @JavascriptInterface public void content(String text, String[] controls) {
            runOnUiThread(() -> {
                StringBuilder out = new StringBuilder();
                out.append("HASIL PEMBACAAN HALAMAN\n\n").append(text);
                if (controls != null && controls.length > 0) {
                    out.append("\n\nKONTROL / NAVIGASI TERDETEKSI\n");
                    for (int i=0;i<controls.length;i++) out.append("• ").append(controls[i]).append("\n");
                }
                report.setText(out.toString());
                status.setText("Analisis halaman selesai. Materi dan pilihan yang terlihat sudah dikumpulkan.");
            });
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
