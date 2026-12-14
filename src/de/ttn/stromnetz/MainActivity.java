package de.ttn.stromnetz;

import android.app.Activity;
import android.os.*;
import android.webkit.*;
import android.view.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.util.*;

public final class MainActivity extends Activity {
    private WebView web;
    private static final String ORIGIN="https://appassets.androidplatform.net/";
    private String endpoint(String id) throws IOException {
        String ec="https://api.energy-charts.info/v2/";
        LocalDate day=LocalDate.now(ZoneId.of("Europe/Berlin"));
        String range="?country=de&start="+day.minusDays(1)+"&end="+day;
        long now=System.currentTimeMillis()/1000;
        if (id.matches("eu-(gen|pr|cb)-(de|fr|es|it|uk|ie|pt|nl|be|at|ch|cz|sk|pl|dk|no|se|fi|ee|lv|lt|hu|ro|bg|gr|si|hr|rs)")) {
            String[] parts = id.split("-");
            String country = parts[2];
            if (parts[1].equals("pr")) {
                String zone;
                switch (country) {
                    case "de": zone="DE-LU"; break;
                    case "it": zone="IT-North"; break;
                    case "dk": zone="DK1"; break;
                    case "no": zone="NO1"; break;
                    case "se": zone="SE3"; break;
                    case "ie": zone="IE(SEM)"; break;
                    default: zone=country.toUpperCase(Locale.ROOT);
                }
                return ec+"price?bzn="+zone+"&start="+day;
            }
            return ec+(parts[1].equals("gen")?"public_power":"cbpf")+"?country="+country+"&start="+(now-28800)+"&end="+now;
        }
        switch(id) {
            case "feed-pv": return "https://www.pv-magazine.de/feed/";
            case "feed-solar": return "https://www.solarserver.de/feed/";
            case "feed-bk2": return "https://balkon.solar/feed/";
            case "feed-ere": return "https://www.erneuerbareenergien.de/rss_feed/ere-rss-feed-meldungen";
            case "feed-press": return "https://www.bundesnetzagentur.de/SiteGlobals/Functions/RSSFeed/DE/RSSNewsfeed/RSSNewsfeed_Pressemitteilungen.xml?nn=693926";
            case "feed-gb": return "https://www.bundesnetzagentur.de/SiteGlobals/Functions/RSSFeed/DE/RSSNewsfeed/RSSNewsfeed_GrosseBeschlusskammer.xml";
            case "gen": return ec+"public_power"+range;
            case "pr": return ec+"price?bzn=DE-LU&start="+day;
            case "cb": return ec+"cbpf"+range;
            case "trade": return ec+"cbet"+range;
            case "fr": return ec+"frequency?start="+(now-1800)+"&end="+now;
            case "wd": return "https://www.dwd.de/DWD/warnungen/warnapp/json/warnings.json";
            case "extra": return "https://stromnetz-live.de/api/live";
            default: throw new IOException();
        }
    }
    private static final class RateLimit extends IOException {
        final String delay;
        RateLimit(String value){ delay=value!=null && value.matches("[0-9]{1,6}")?value:"60"; }
    }
    private InputStream data(String id) throws IOException {
        HttpURLConnection c=(HttpURLConnection)new URL(endpoint(id)).openConnection();
        c.setRequestProperty("User-Agent","TTN-Stromnetz-DE-Live/1.3 (Android)");
        c.setConnectTimeout(10000); c.setReadTimeout(15000); c.setUseCaches(false);
        c.setInstanceFollowRedirects(id.startsWith("feed-"));
        try {
            if(c.getResponseCode()==429)throw new RateLimit(c.getHeaderField("Retry-After"));
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] buf=new byte[16384];
                for(int n;(n=in.read(buf))!=-1;){
                    if(out.size()+n>8000000)throw new IOException();
                    out.write(buf,0,n);
                }
                return new ByteArrayInputStream(out.toByteArray());
            }
        }finally{c.disconnect();}
    }
    private class Client extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
            android.net.Uri uri=r.getUrl();
            if(r.isForMainFrame() && r.hasGesture() && "https".equals(uri.getScheme()) && uri.getUserInfo()==null &&
               Arrays.asList("pv-magazine.de","solarserver.de","balkon.solar","erneuerbareenergien.de","bundesnetzagentur.de")
                 .contains(String.valueOf(uri.getHost()).replaceFirst("^www\\.",""))){
                try {startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,uri));}
                catch(android.content.ActivityNotFoundException ex){message("No browser available","Kein Browser verfügbar");}
            }
            return true;
        }
        @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
            String url=r.getUrl().toString();
            try{
                if(!url.startsWith(ORIGIN)) throw new IOException();
                String file=r.getUrl().getPath().substring(1);
                boolean page=file.equals("index.html") || file.equals("en.html") || file.equals("europa.html") || file.equals("europe.html") || file.equals("news.html") || file.equals("nachrichten.html");
                InputStream in=page?getAssets().open(file):data(file);
                return new WebResourceResponse(page?"text/html":"text/plain","utf-8",200,"OK",Collections.singletonMap("Cache-Control","no-store"),in);
            }catch(RateLimit e){
                return new WebResourceResponse("text/plain","utf-8",429,"Too Many Requests",Collections.singletonMap("Retry-After",e.delay),new ByteArrayInputStream(new byte[0]));
            }catch(Exception e){
                return new WebResourceResponse("text/plain","utf-8",503,"Unavailable",null,new ByteArrayInputStream(new byte[0]));
            }
        }
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff08121c);
        getWindow().setNavigationBarColor(0xff101f2c);
        web=new WebView(this);
        web.setBackgroundColor(0xff08121c);
        android.widget.FrameLayout root=new android.widget.FrameLayout(this);root.setBackgroundColor(0xff08121c);root.addView(web);if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left,a.top,a.right,a.bottom);return WindowInsets.CONSUMED;
        });
        WebSettings s=web.getSettings();
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setDomStorageEnabled(true);s.setJavaScriptEnabled(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.addJavascriptInterface(new Region(), "Region");
        web.addJavascriptInterface(new Export(), "FileExport");
        web.setWebViewClient(new Client());
        setContentView(root);
        openRegion(getPreferences(MODE_PRIVATE).getBoolean("europe",false));
    }
    private void openRegion(boolean europe) {
        String page = europe ? (german() ? "europa.html" : "europe.html") : (german() ? "index.html" : "en.html");
        web.loadUrl(ORIGIN + page);
    }
    private com.google.mlkit.nl.translate.Translator translator;
    private com.google.android.gms.tasks.Task<Void> model;
    private final class Region {
        @JavascriptInterface public void news(){runOnUiThread(()->web.loadUrl(ORIGIN+(german()?"nachrichten.html":"news.html")));}
        @JavascriptInterface public void returnToDashboard(){runOnUiThread(()->openRegion(getPreferences(MODE_PRIVATE).getBoolean("europe",false)));}
        @JavascriptInterface public void translate(String title){
            if(title==null || title.length()>300 || german())return;
            runOnUiThread(()->{
                if(isDestroyed())return;
                if(translator==null)translator=com.google.mlkit.nl.translate.Translation.getClient(
                    new com.google.mlkit.nl.translate.TranslatorOptions.Builder().setSourceLanguage("de").setTargetLanguage("en").build());
                if(model==null || (model.isComplete()&&!model.isSuccessful()))
                    model=translator.downloadModelIfNeeded(new com.google.mlkit.common.model.DownloadConditions.Builder().build());
                model.onSuccessTask(ignored->translator.translate(title)).addOnCompleteListener(task->{
                    if(!isDestroyed() && (ORIGIN+"news.html").equals(web.getUrl()))
                        web.evaluateJavascript("window.translated && translated("+org.json.JSONObject.quote(title)+","+org.json.JSONObject.quote(task.isSuccessful()?task.getResult():"")+")",null);
                });
            });
        }

        @JavascriptInterface public void show(boolean europe) {
            runOnUiThread(() -> {
                getPreferences(MODE_PRIVATE).edit().putBoolean("europe", europe).apply();
                openRegion(europe);
            });
        }
    }
    private boolean german() {
        return "de".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
    }
    private byte[] pendingExport;
    private void message(String en, String de) {
        android.widget.Toast.makeText(this, german() ? de : en, android.widget.Toast.LENGTH_LONG).show();
    }
    private class Export {
        @JavascriptInterface public void save(String format, String content) {
            if (content == null || content.length() > 4000000) return;
            boolean png = "png".equals(format);
            if (!png && !"csv".equals(format)) return;
            byte[] bytes;
            try {
                bytes = png ? android.util.Base64.decode(content, android.util.Base64.DEFAULT)
                            : content.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ex) { return; }
            runOnUiThread(() -> {
                if (pendingExport != null) return;
                pendingExport = bytes;
                String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
                android.content.Intent pick = new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(android.content.Intent.CATEGORY_OPENABLE)
                    .setType(png ? "image/png" : "text/csv")
                    .putExtra(android.content.Intent.EXTRA_TITLE, "TTN-Stromnetz-" + stamp + "." + format);
                try { startActivityForResult(pick, 7); }
                catch (android.content.ActivityNotFoundException e) {
                    pendingExport = null;
                    message("File picker unavailable", "Dateiauswahl nicht verfügbar");
                }
            });
        }
    }
    @Override protected void onActivityResult(int request, int result, android.content.Intent intent) {
        super.onActivityResult(request, result, intent);
        if (request != 7) return;
        byte[] bytes = pendingExport;
        pendingExport = null;
        if (result != RESULT_OK || intent == null || intent.getData() == null) return;
        if (bytes == null) { message("Please export again", "Bitte erneut exportieren"); return; }
        try (OutputStream out = getContentResolver().openOutputStream(intent.getData(), "wt")) {
            out.write(bytes);
            message("File saved", "Datei gespeichert");
        } catch (Exception ex) { message("Export failed", "Export fehlgeschlagen"); }
    }
    @Override public void onBackPressed(){
        web.evaluateJavascript("window.backApp && backApp()",v->{if(!"true".equals(v))finish();});
    }
    @Override protected void onPause(){web.onPause();web.pauseTimers();super.onPause();}
    @Override protected void onResume(){super.onResume();web.resumeTimers();web.onResume();web.evaluateJavascript("window.wake && wake()",null);}
    @Override protected void onDestroy(){if(translator!=null)translator.close();web.destroy();super.onDestroy();}
}
