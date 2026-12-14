package com.melati.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.text.InputType;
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
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.util.Base64;
import android.content.SharedPreferences;

public class MainActivity extends Activity {
    private LinearLayout root, toolbar;
    private WebView web;
    private TextView status, report;
    private EditText nameField, apiKeyField;
    private String lastPageText = "";
    private String lastControls = "";
    private volatile boolean aiBusy = false;
    private String lastSuggestedAnswer = "";
    private boolean agentMode = false;
    private boolean autoStartAttempted = false;
    private int agentPages = 0;
    private boolean seekingNextTask = false;
    private static final int MAX_AGENT_STEPS = 500;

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
        Button start = makeButton("Jalankan Agent");
        Button stop = makeButton("Hentikan Agent");
        Button scan = makeButton("Baca Halaman");
        toolbar.addView(open, new LinearLayout.LayoutParams(0,-2,1));
        toolbar.addView(start, new LinearLayout.LayoutParams(0,-2,1));
        toolbar.addView(stop, new LinearLayout.LayoutParams(0,-2,1));
        toolbar.addView(scan, new LinearLayout.LayoutParams(0,-2,1));
        root.addView(toolbar);

        nameField = new EditText(this);
        nameField.setSingleLine(true);
        nameField.setText("Rohmat Jiono");
        nameField.setHint("Nama peserta");
        nameField.setPadding(12,4,12,4);
        root.addView(nameField);

        apiKeyField = new EditText(this);
        apiKeyField.setSingleLine(true);
        apiKeyField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        apiKeyField.setHint("API key Gemini (disimpan terenkripsi di perangkat)");
        apiKeyField.setPadding(12,4,12,4);
        root.addView(apiKeyField);
        apiKeyField.setText(loadApiKey());

        Button askAi = makeButton("Analisis Soal dengan AI");
        Button chooseAi = makeButton("Pilih Jawaban yang Disarankan");
        chooseAi.setTextColor(Color.WHITE);
        chooseAi.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(35,115,150)));
        root.addView(chooseAi, new LinearLayout.LayoutParams(-1,-2));
        askAi.setTextColor(Color.WHITE);
        askAi.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(16,105,87)));
        root.addView(askAi, new LinearLayout.LayoutParams(-1,-2));

        status = new TextView(this);
        status.setText("Siap. Buka pelatihan, lalu baca halaman atau analisis soal.");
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
                status.setText("Halaman terbuka. Membaca materi dan soal yang terlihat...");
                view.postDelayed(() -> {
                    scanPage();
                    if (!autoStartAttempted) {
                        autoStartAttempted = true;
                        String savedKey = loadApiKey();
                        if (!savedKey.isEmpty()) {
                            apiKeyField.setText(savedKey);
                            status.setText("API key aman ditemukan. Agent dimulai otomatis...");
                            startAgent();
                        } else {
                            status.setText("Siap. Masukkan API key Gemini satu kali, lalu Jalankan Agent. Pada pembukaan berikutnya agent akan mulai otomatis.");
                        }
                    }
                    if (agentMode) view.postDelayed(() -> { if (agentMode && !aiBusy) analyzeWithGemini(); }, 1700);
                }, 1300);
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(-1,0,1));

        ScrollView outputScroll = new ScrollView(this);
        report = new TextView(this);
        report.setText("Hasil pembacaan materi dan analisis AI akan tampil di sini.");
        report.setTextSize(13);
        report.setTextColor(Color.DKGRAY);
        report.setPadding(12,10,12,14);
        outputScroll.addView(report);
        root.addView(outputScroll, new LinearLayout.LayoutParams(-1, dp(170)));

        setContentView(root);
        open.setOnClickListener(v -> web.loadUrl(siteUrl));
        start.setOnClickListener(v -> startAgent());
        stop.setOnClickListener(v -> stopAgent("Agent dihentikan oleh pengguna."));
        scan.setOnClickListener(v -> scanPage());
        askAi.setOnClickListener(v -> analyzeWithGemini());
        chooseAi.setOnClickListener(v -> chooseSuggestedAnswer());
        web.loadUrl(siteUrl);
    }


    // API key disimpan terenkripsi memakai Android Keystore; tidak ditanam sebagai teks di APK.
    private SecretKey getOrCreateSecretKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        String alias = "MelatiAssistantApiKey";
        if (ks.containsAlias(alias)) return ((KeyStore.SecretKeyEntry) ks.getEntry(alias, null)).getSecretKey();
        KeyGenerator kg = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        android.security.keystore.KeyGenParameterSpec spec =
            new android.security.keystore.KeyGenParameterSpec.Builder(alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build();
        kg.init(spec);
        return kg.generateKey();
    }

    private void saveApiKey(String key) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey());
            byte[] encrypted = cipher.doFinal(key.getBytes("UTF-8"));
            String value = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":" +
                Base64.encodeToString(encrypted, Base64.NO_WRAP);
            getSharedPreferences("melati_secure", MODE_PRIVATE).edit().putString("gemini_key", value).apply();
        } catch (Exception e) {
            status.setText("Gagal menyimpan API key secara aman: " + e.getMessage());
        }
    }

    private String loadApiKey() {
        try {
            String value = getSharedPreferences("melati_secure", MODE_PRIVATE).getString("gemini_key", "");
            if (value.isEmpty()) return "";
            String[] parts = value.split(":", 2);
            if (parts.length != 2) return "";
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(),
                new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), "UTF-8");
        } catch (Exception e) {
            return "";
        }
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

    private void startAgent() {
        if (apiKeyField.getText().toString().trim().isEmpty()) {
            status.setText("Masukkan API key Gemini terlebih dahulu. Kunci hanya digunakan dari perangkat ini.");
            return;
        }
        saveApiKey(apiKeyField.getText().toString().trim());
        agentMode = true;
        agentPages = 0;
        seekingNextTask = false;
        status.setText("Agent aktif. Memeriksa daftar tugas yang belum dikerjakan...");
        selectPendingTask();
    }

    // Memilih hanya kartu tugas yang secara eksplisit berstatus belum dikerjakan.
    private void selectPendingTask() {
        if (!agentMode) return;
        String js = "(function(){"
          + "const vis=e=>!!(e&&(e.getClientRects().length||e.offsetWidth||e.offsetHeight));"
          + "const norm=s=>(s||'').replace(/\\s+/g,' ').trim().toLowerCase();"
          + "const done=/selesai|completed|sudah dikerjakan|telah dikerjakan|lulus|100%/;"
          + "const pending=/belum dikerjakan|belum dimulai|belum selesai|not started|not completed|0%/;"
          + "const actions=[...document.querySelectorAll('button,a,[role=button],[role=link]')].filter(vis);"
          + "let candidates=[];"
          + "for(const a of actions){const label=norm(a.innerText||a.getAttribute('aria-label')||a.title);"
          + "if(!/mulai|kerjakan|buka|lihat|lanjutkan|start|open|continue/.test(label))continue;"
          + "let p=a;for(let i=0;i<5&&p;i++,p=p.parentElement){const t=norm(p.innerText);"
          + "if(t.length>25&&t.length<2500&&pending.test(t)&&!done.test(t)){candidates.push({a,t});break;}}}"
          + "if(candidates.length){candidates.sort((x,y)=>x.t.length-y.t.length);const x=candidates[0];"
          + "x.a.click();window.MelatiBot.pendingTask(true,'Membuka tugas yang belum dikerjakan.');return;}"
          + "window.MelatiBot.pendingTask(false,'Tidak ada tugas tertunda yang terdeteksi dengan pasti. Memeriksa halaman saat ini.');"
          + "})();";
        web.evaluateJavascript(js, null);
    }

    private void stopAgent(String message) {
        agentMode = false;
        status.setText(message);
    }

    private void advanceAgent() {
        if (!agentMode) return;
        if (agentPages++ >= MAX_AGENT_STEPS) {
            stopAgent("Agent mencapai batas 30 langkah. Periksa progres sebelum melanjutkan.");
            return;
        }
        // Cari kontrol navigasi di dokumen, iframe same-origin, dan open shadow roots.
        // Poll sebentar karena aplikasi pelatihan dapat merender tombol secara terlambat.
        String js = "(function(){"
          + "const bad=/kirim|submit|selesai|akhiri|finish|serahkan|hentikan|logout|keluar|jawaban akhir|konfirmasi akhir/i;"
          + "const good=/lanjut\\s+ke\\s+bagian\\s+berikutnya|bagian\\s+berikutnya|berikutnya|selanjutnya|lanjut|next|continue|mulai materi|buka materi/i;"
          + "const visible=e=>!!(e&&(e.getClientRects().length||e.offsetWidth||e.offsetHeight));"
          + "const roots=[];const addRoot=r=>{if(!r||roots.includes(r))return;roots.push(r);for(const el of r.querySelectorAll('*')){if(el.shadowRoot)addRoot(el.shadowRoot);}};"
          + "addRoot(document);for(const fr of document.querySelectorAll('iframe')){try{if(fr.contentDocument)addRoot(fr.contentDocument);}catch(e){}}"
          + "let attempts=0;function seek(){attempts++;let found=null;"
          + "for(const root of roots){const nodes=[...root.querySelectorAll('button,a,[role=button],[role=link],input[type=button],[tabindex]')];"
          + "for(const n of nodes){if(!visible(n))continue;const label=(n.innerText||n.value||n.getAttribute('aria-label')||n.getAttribute('title')||'').replace(/\\s+/g,' ').trim();"
          + "if(good.test(label)&&!bad.test(label)&&!n.disabled&&n.getAttribute('aria-disabled')!=='true'){found={el:n,label};break;}}if(found)break;}"
          + "if(found){found.el.click();window.MelatiBot.agentStep(true,'Berhasil mengeklik: '+found.label+'. Memuat bagian berikutnya...');return;}"
          + "if(attempts<8){setTimeout(seek,700);return;}"
          + "window.MelatiBot.nextTask();}"
          + "seek();})();";
        web.evaluateJavascript(js, null);
    }
    private void findNextTask() {
        if (!agentMode) return;
        seekingNextTask = true;
        status.setText("Mencari tugas berikutnya yang belum dikerjakan...");
        selectPendingTask();
    }

    private void continueAgentAfterNavigation() {
        if (!agentMode) return;
        web.postDelayed(() -> {
            if (!agentMode) return;
            scanPage();
            web.postDelayed(() -> {
                if (agentMode) analyzeWithGemini();
            }, 900);
        }, 1400);
    }

    private void runBot() {
        String name = nameField.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "Isi nama peserta terlebih dahulu", Toast.LENGTH_SHORT).show();
            return;
        }
        status.setText("Bot berjalan: mencoba mengisi identitas peserta...");
        String safeName = JSONObject.quote(name);
        String js = "(function(){"
          + "const wanted=" + safeName + ";"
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
          + "if(btn){btn.click();window.MelatiBot.status('Identitas diproses. Periksa halaman pelatihan.');}else{window.MelatiBot.status('Formulir belum dikenali otomatis. Silakan periksa halaman.');}"
          + "},900);"
          + "},900);"
          + "})();";
        web.evaluateJavascript(js, null);
    }

    private void scanPage() {
        if (web == null) return;
        String js = "(function(){"
          + "const vis=e=>!!(e&&(e.getClientRects().length||e.offsetWidth||e.offsetHeight));"
          + "const roots=[];const addRoot=r=>{if(!r||roots.includes(r))return;roots.push(r);for(const el of r.querySelectorAll('*')){if(el.shadowRoot)addRoot(el.shadowRoot);}};"
          + "addRoot(document);for(const fr of document.querySelectorAll('iframe')){try{if(fr.contentDocument)addRoot(fr.contentDocument);}catch(e){}}"
          + "let chunks=[],controls=[];for(const r of roots){let main=r.querySelector('main')||r.querySelector('[role=main]')||r.body||r;"
          + "let t=(main.innerText||'').replace(/\\n{3,}/g,'\\n\\n').trim();if(t)chunks.push(t);"
          + "for(const e of main.querySelectorAll('button,a,[role=button],[role=radio],[role=option],input[type=radio],input[type=checkbox],label')){if(!vis(e))continue;"
          + "let s=(e.innerText||e.getAttribute('aria-label')||e.value||e.getAttribute('title')||'').replace(/\\s+/g,' ').trim();if(s&&!controls.includes(s))controls.push(s);}}"
          + "let txt=[...new Set(chunks)].join('\\n\\n').slice(0,18000);"
          + "window.MelatiBot.content(txt,controls.slice(0,160));"
          + "})();";
        web.evaluateJavascript(js, null);
    }

    private void analyzeWithGemini() {
        final String key = apiKeyField.getText().toString().trim();
        if (!key.isEmpty()) saveApiKey(key);
        if (key.isEmpty()) {
            Toast.makeText(this, "Masukkan API key Gemini pada kolom di atas.", Toast.LENGTH_LONG).show();
            return;
        }
        if (lastPageText.trim().length() < 20) {
            scanPage();
            Toast.makeText(this, "Halaman sedang dibaca. Tekan Analisis Soal lagi setelah selesai.", Toast.LENGTH_LONG).show();
            return;
        }
        if (aiBusy) return;
        aiBusy = true;
        status.setText("Gemini sedang menganalisis halaman...");
        final String page = lastPageText;
        final String controls = lastControls;
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String prompt = "Anda adalah asisten belajar untuk pelatihan internal audit. "
                    + "Gunakan hanya materi dan soal yang tampak pada halaman berikut. "
                    + "Identifikasi pertanyaan yang ada, pilihan jawaban A/B/C/D jika tersedia, "
                    + "pilih jawaban paling tepat berdasarkan materi, dan jelaskan alasan singkat. "
                    + "Untuk SETIAP soal yang terlihat, WAJIB tulis satu baris dengan format JAWABAN_SOAL_1: teks opsi persis, JAWABAN_SOAL_2: teks opsi persis, dan seterusnya sesuai nomor soal. Satu baris untuk tiap soal. Jika pilihan tidak terbaca, tulis JAWABAN_SOAL_n: TIDAK_DITEMUKAN. "
                    + "Jika teks soal atau pilihan tidak lengkap, nyatakan bagian yang kurang dan jangan menebak. "
                    + "Jangan mengarang isi modul. Pilih hanya opsi yang benar-benar tampak pada halaman. "
                    + "Susun hasil: RINGKASAN MATERI, SOAL TERDETEKSI, USULAN JAWABAN, ALASAN, "
                    + "dan BAGIAN YANG PERLU DIPERIKSA. Bahasa Indonesia.\n\nTEKS HALAMAN:\n"
                    + page + "\n\nLABEL KONTROL/PILIHAN YANG TERDETEKSI:\n" + controls;
                JSONObject part = new JSONObject();
                part.put("text", prompt);
                JSONArray parts = new JSONArray();
                parts.put(part);
                JSONObject contentObj = new JSONObject();
                contentObj.put("parts", parts);
                JSONArray contents = new JSONArray();
                contents.put(contentObj);
                JSONObject body = new JSONObject();
                body.put("contents", contents);
                JSONObject generation = new JSONObject();
                generation.put("maxOutputTokens", 1800);
                body.put("generationConfig", generation);

                URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setRequestProperty("x-goog-api-key", key);
                byte[] payload = body.toString().getBytes("UTF-8");
                try (OutputStream os = conn.getOutputStream()) { os.write(payload); }

                int code = conn.getResponseCode();
                InputStream stream = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder response = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
                    String line;
                    while ((line = br.readLine()) != null) response.append(line);
                }
                if (code < 200 || code >= 300) {
                    JSONObject err = new JSONObject(response.toString());
                    String msg = err.optJSONObject("error") != null
                        ? err.optJSONObject("error").optString("message", "Permintaan Gemini gagal.")
                        : "Permintaan Gemini gagal (HTTP " + code + ").";
                    throw new Exception(msg);
                }
                JSONObject rootJson = new JSONObject(response.toString());
                JSONArray candidates = rootJson.optJSONArray("candidates");
                if (candidates == null || candidates.length() == 0) throw new Exception("Gemini tidak memberikan jawaban. Coba baca ulang halaman.");
                JSONObject candidate = candidates.getJSONObject(0);
                JSONObject candidateContent = candidate.optJSONObject("content");
                JSONArray responseParts = candidateContent == null ? null : candidateContent.optJSONArray("parts");
                StringBuilder answer = new StringBuilder();
                if (responseParts != null) {
                    for (int i=0; i<responseParts.length(); i++) answer.append(responseParts.getJSONObject(i).optString("text", ""));
                }
                if (answer.length() == 0) throw new Exception("Jawaban AI kosong. Periksa halaman dan coba lagi.");
                final String result = answer.toString();
                runOnUiThread(() -> {
                    lastSuggestedAnswer = extractSuggestedAnswer(result);
                    report.setText("HASIL ANALISIS GEMINI\n\n" + result
                        + "\n\nCatatan: ini usulan untuk dipelajari. Periksa kembali dengan materi sebelum memilih jawaban di situs.");
                    status.setText("Analisis AI selesai. Memilih jawaban yang disarankan...");
                    if (agentMode) chooseSuggestedAnswer();
                });
            } catch (Exception e) {
                final String message = e.getMessage() == null ? "Terjadi kesalahan koneksi." : e.getMessage();
                runOnUiThread(() -> { status.setText("Analisis gagal: " + message); if (agentMode) stopAgent("Agent berhenti karena analisis gagal: " + message); });
            } finally {
                if (conn != null) conn.disconnect();
                aiBusy = false;
            }
        }).start();
    }


    private String extractSuggestedAnswer(String result) {
        if (result == null) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("(?im)^\\s*[*•-]?\\s*(?:\\*\\*)?(?:JAWABAN_SOAL_\\d+|SOAL\\s*\\d+\\s*[-:]?\\s*JAWABAN_DIPILIH)(?:\\*\\*)?\\s*:\\s*(.+?)\\s*$")
            .matcher(result);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            if (out.length() > 0) out.append("\n");
            out.append(m.group().trim());
        }
        return out.toString();
    }

    private void chooseSuggestedAnswer() {
        final String answers = lastSuggestedAnswer == null ? "" : lastSuggestedAnswer.trim();
        if (answers.isEmpty()) {
            status.setText("Belum ada daftar jawaban per soal. Tekan Baca Halaman lalu Analisis Soal dengan AI.");
            return;
        }
        String js = "(function(){"
            + "const raw=" + JSONObject.quote(answers) + ";"
            + "const norm=s=>(s||'').replace(/\\s+/g,' ').replace(/[.。]+$/,'').trim().toLowerCase();"
            + "const visible=e=>!!(e&&(e.getClientRects().length||e.offsetWidth||e.offsetHeight));"
            + "const rows=raw.split(/\\n+/).map(x=>x.trim()).filter(Boolean);"
            + "let done=0,miss=[];"
            + "for(const row of rows){"
            + "const m=row.match(/^[*•-]?\\s*(?:\\*\\*)?(?:JAWABAN_SOAL_(\\d+)|SOAL\\s*(\\d+)\\s*[-:]?\\s*JAWABAN_DIPILIH)(?:\\*\\*)?\\s*:\\s*(.*)$/i);"
            + "if(!m)continue;const num=Number(m[1]||m[2]);const wanted=norm(m[3]);"
            + "if(!wanted||wanted==='tidak_ditemukan'){miss.push(num);continue;}"
            + "const groups=[...document.querySelectorAll('fieldset,[role=group],.question-card,.quiz-question')].filter(visible);"
            + "let scope=groups.find(g=>new RegExp('soal\\\\s*'+num+'\\\\b','i').test(norm(g.innerText)));"
            + "if(!scope&&groups.length>=num)scope=groups[num-1];"
            + "if(!scope)scope=document.querySelector('main')||document.body;"
            + "const labels=[...scope.querySelectorAll('label,[role=radio],[role=checkbox],[role=option],button')].filter(visible);"
            + "let label=labels.find(e=>norm(e.innerText||e.getAttribute('aria-label'))===wanted);"
            + "if(!label)label=labels.find(e=>{const t=norm(e.innerText||e.getAttribute('aria-label'));return t&&(t.includes(wanted)||wanted.includes(t));});"
            + "if(label){const input=label.querySelector('input[type=radio],input[type=checkbox]');if(input&&!input.checked){label.click();input.dispatchEvent(new Event('change',{bubbles:true}));}else if(!input){label.click();}done++;}else{miss.push(num);}"
            + "}"
            + "window.MelatiBot.agentChoices(done,miss.join(','));"
            + "})();";
        web.evaluateJavascript(js, null);
    }

    private class BotBridge {
        @JavascriptInterface public void status(String s) {
            runOnUiThread(() -> status.setText(s));
        }
        @JavascriptInterface public void agentStep(boolean moved, String message) {
            runOnUiThread(() -> { if (!moved) stopAgent(message); else { status.setText(message); continueAgentAfterNavigation(); } });
        }
        @JavascriptInterface public void nextTask() {
            runOnUiThread(() -> findNextTask());
        }
        @JavascriptInterface public void pendingTask(boolean found, String message) {
            runOnUiThread(() -> {
                if (!agentMode) return;
                status.setText(message);
                if (found) {
                    seekingNextTask = false;
                    web.postDelayed(() -> { if (agentMode) continueAgentAfterNavigation(); }, 1400);
                } else if (seekingNextTask) {
                    stopAgent("Tidak ditemukan lagi tugas berstatus belum dikerjakan. Agen berhenti; periksa daftar tugas untuk memastikan semuanya selesai.");
                } else {
                    web.postDelayed(() -> {
                        if (!agentMode) return;
                        scanPage();
                        web.postDelayed(() -> { if (agentMode) analyzeWithGemini(); }, 1000);
                    }, 500);
                }
            });
        }
        @JavascriptInterface public void agentChoices(int selected, String missing) {
            runOnUiThread(() -> {
                if (!agentMode) return;
                if (selected <= 0 || (missing != null && !missing.trim().isEmpty())) {
                    stopAgent("Agent dijeda: " + selected + " jawaban dipilih. Soal yang belum cocok: " +
                        (missing == null || missing.isEmpty() ? "tidak terbaca" : missing) +
                        ". Periksa halaman agar tidak salah mengisi.");
                } else {
                    status.setText("Berhasil memilih " + selected + " jawaban. Mencari tombol lanjut...");
                    web.postDelayed(() -> { if (agentMode) advanceAgent(); }, 1200);
                }
            });
        }
        @JavascriptInterface public void content(String text, String[] controls) {
            runOnUiThread(() -> {
                lastPageText = text == null ? "" : text;
                StringBuilder controlText = new StringBuilder();
                StringBuilder out = new StringBuilder();
                out.append("HASIL PEMBACAAN HALAMAN\n\n").append(lastPageText);
                if (controls != null && controls.length > 0) {
                    out.append("\n\nKONTROL / PILIHAN TERDETEKSI\n");
                    for (String c : controls) {
                        controlText.append("• ").append(c).append("\n");
                        out.append("• ").append(c).append("\n");
                    }
                }
                lastControls = controlText.toString();
                report.setText(out.toString());
                status.setText("Halaman terbaca. Masukkan API key Gemini lalu tekan Analisis Soal dengan AI.");
            });
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
