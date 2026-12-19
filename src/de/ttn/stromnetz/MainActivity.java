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
    private static final String WEATHER_FIELDS="&current=temperature_2m,apparent_temperature,weather_code,cloud_cover,wind_speed_10m,relative_humidity_2m,precipitation,snowfall,is_day&hourly=temperature_2m,weather_code,precipitation_probability,wind_speed_10m,shortwave_radiation&timeformat=unixtime&forecast_hours=26";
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
            case "github-release": return "https://api.github.com/repos/starbase64/TTN-Stromnetz-DE-Live/releases/latest";
            case "wx0": return "https://api.open-meteo.com/v1/forecast?latitude=52.52,53.55,50.94,48.14,50.11,48.86,43.3,44.84,41.9,45.46,38.12,40.42,41.39,37.39,38.72,41.15,51.51,55.95,53.48,53.35,51.9,52.37,51.92,50.85&longitude=13.41,9.99,6.96,11.58,8.68,2.35,5.37,-0.58,12.5,9.19,13.36,-3.7,2.17,-5.99,-9.14,-8.61,-0.13,-3.19,-2.24,-6.26,-8.47,4.9,4.48,4.35"+WEATHER_FIELDS;
            case "wx1": return "https://api.open-meteo.com/v1/forecast?latitude=51.22,48.21,47.27,46.95,47.38,46.2,52.23,50.06,54.35,50.08,49.2,48.15,48.72,47.5,47.53,55.68,56.16,59.91,60.39,69.65,59.33,57.71,67.86,60.17&longitude=4.4,16.37,11.4,7.45,8.54,6.14,21.01,19.94,18.65,14.43,16.61,17.11,21.26,19.04,21.63,12.57,10.2,10.75,5.32,18.96,18.07,11.97,20.23,24.94"+WEATHER_FIELDS;
            case "wx2": return "https://api.open-meteo.com/v1/forecast?latitude=66.5,59.44,58.38,56.95,56.51,54.69,55.71,44.43,46.77,42.7,43.21,37.98,40.64,46.05,46.56,45.81,43.51,44.81,43.32,49.61,64.15,43.86,42.44,41.33&longitude=25.73,24.75,26.73,24.11,21.01,25.28,21.13,26.1,23.59,23.32,27.91,23.73,22.94,14.51,15.65,15.98,16.44,20.46,21.9,6.13,-21.94,18.41,19.26,19.82"+WEATHER_FIELDS;
            case "wx3": return "https://api.open-meteo.com/v1/forecast?latitude=42,50.45,49.84,47.01,53.9,39.93,41.01,42.66,55.75,42.51,47.14,35.9&longitude=21.43,30.52,24.03,28.86,27.57,32.86,28.98,21.16,37.62,1.52,9.52,14.51"+WEATHER_FIELDS;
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
            case "gasStorage": return "https://starbase64.github.io/TTN-Stromnetz-Live-HA/daten.json";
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
        c.setRequestProperty("User-Agent","TTN-Stromnetz-DE-Live/1.4 (Android)");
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
                boolean page=file.equals("index.html") || file.equals("en.html") || file.equals("europa.html") || file.equals("europe.html") || file.equals("weather.html") || file.equals("wetter.html") || file.equals("news.html") || file.equals("nachrichten.html");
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
        de.ttn.ui.SystemFrame.install(this);
        openRegion(getPreferences(MODE_PRIVATE).getBoolean("europe",false));
    }
    private void openRegion(boolean europe) {
        String page = europe ? (german() ? "europa.html" : "europe.html") : (german() ? "index.html" : "en.html");
        web.loadUrl(ORIGIN + page);
    }
    private com.google.mlkit.nl.translate.Translator translator;
    private com.google.android.gms.tasks.Task<Void> model;
    private final class Region {
        @JavascriptInterface public String installedVersion(){
            try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
            catch(android.content.pm.PackageManager.NameNotFoundException e){return "—";}
        }
        @JavascriptInterface public void project(){runOnUiThread(()->{
            try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/starbase64/TTN-Stromnetz-DE-Live")));}
            catch(android.content.ActivityNotFoundException e){message("No browser available","Kein Browser verfügbar");}
        });}
        @JavascriptInterface public void weather(){runOnUiThread(()->web.loadUrl(ORIGIN+(german()?"wetter.html":"weather.html")));}
        @JavascriptInterface public void enablePush(){runOnUiThread(()->de.ttn.update.ReleasePush.enable(MainActivity.this));}
        @JavascriptInterface public void updates(){runOnUiThread(()->checkUpdates(true));}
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
    private static final String RELEASES = "https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/";
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request==de.ttn.update.ReleasePush.REQUEST_NOTICES && grants.length>0 && grants[0]==0)de.ttn.update.ReleasePush.enable(this);
    }
    @Override protected void onNewIntent(android.content.Intent intent){super.onNewIntent(intent);setIntent(intent);}
    private boolean checkingUpdates;
    private static int compareVersions(String a, String b) {
        String[] x=a.split("\\."), y=b.split("\\.");
        for(int i=0;i<Math.max(x.length,y.length);i++){
            int n=Integer.compare(i<x.length?Integer.parseInt(x[i]):0,i<y.length?Integer.parseInt(y[i]):0);
            if(n!=0)return n;
        }
        return 0;
    }
    private void checkUpdates(boolean manual) {
        long now=System.currentTimeMillis();
        if(checkingUpdates || (!manual && now-getPreferences(MODE_PRIVATE).getLong("releaseChecked",0)<86400000L))return;
        checkingUpdates=true;
        new Thread(()->{
            try {
                String installed=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
                org.json.JSONObject release;
                try(InputStream in=data("github-release");Scanner scan=new Scanner(in,"UTF-8").useDelimiter("\\A")){
                    release=new org.json.JSONObject(scan.next());
                }
                String tag=release.getString("tag_name");
                if(!tag.matches("v[0-9]{1,6}(\\.[0-9]{1,6}){1,2}") || release.optBoolean("draft") || release.optBoolean("prerelease"))throw new IOException();
                String version=tag.substring(1);
                boolean newer=compareVersions(version,installed)>0;
                String name="TTN-Stromnetz-DE-Live-"+version+".apk", url=RELEASES+tag+"/"+name;
                boolean found=false;
                org.json.JSONArray assets=release.getJSONArray("assets");
                for(int i=0;i<assets.length();i++){
                    org.json.JSONObject asset=assets.getJSONObject(i);
                    if(name.equals(asset.optString("name")) && url.equals(asset.optString("browser_download_url")))found=true;
                }
                if(newer && !found)throw new IOException();
                runOnUiThread(()->{
                    checkingUpdates=false;
                    if(isFinishing()||isDestroyed())return;
                    getPreferences(MODE_PRIVATE).edit().putLong("releaseChecked",now).apply();
                    if(!newer){if(manual)message("Version "+installed+" is up to date","Version "+installed+" ist aktuell");return;}
                    if(!hasWindowFocus()&&!manual){getPreferences(MODE_PRIVATE).edit().remove("releaseChecked").apply();return;}
                    new android.app.AlertDialog.Builder(this).setTitle(german()?"Update verfügbar":"Update available")
                        .setMessage(installed+" → "+version+"\nGitHub · TTN Stromnetz DE Live")
                        .setNegativeButton(german()?"Später":"Later",null)
                        .setPositiveButton(german()?"APK herunterladen":"Download APK",(dialog,which)->{
                            de.ttn.update.UpdateInstall.open(this,url,version,0);
                        }).show();
                });
            }catch(Exception ex){runOnUiThread(()->{checkingUpdates=false;if(manual&&!isDestroyed())message("Could not check GitHub for updates","Update-Prüfung bei GitHub fehlgeschlagen");});}
        },"release-check").start();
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
    @Override protected void onResume(){super.onResume();boolean fromPush=(getPackageName()+".CHECK_UPDATE").equals(getIntent().getAction());if(fromPush)getIntent().setAction(null);checkUpdates(fromPush);web.resumeTimers();web.onResume();web.evaluateJavascript("window.wake && wake()",null);}
    @Override protected void onDestroy(){if(translator!=null)translator.close();web.destroy();super.onDestroy();}
}
