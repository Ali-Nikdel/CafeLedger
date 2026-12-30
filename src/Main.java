package ir.saleh.cafebook;
import android.app.*;
import android.net.Uri;
import android.database.MatrixCursor;
import android.provider.OpenableColumns;
import android.content.*;
import android.os.*;
import android.util.AtomicFile;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public class Main extends Activity {
    private WebView web;
    private AppLock lock;
    private boolean loaded;
    private Runnable deferred;
    private final BroadcastReceiver screenOff=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction()))lock.leave();}
    };
    private AtomicFile ledger;
    private static final int LIMIT=8000000;

    static String read(InputStream source) throws IOException {
        try(InputStream in=source; ByteArrayOutputStream buf=new ByteArrayOutputStream()){
            byte[] chunk=new byte[8192];
            int n;
            while((n=in.read(chunk))!=-1){
                if(buf.size()+n>LIMIT) throw new IOException();
                buf.write(chunk,0,n);
            }
            return buf.toString("UTF-8");
        }
    }
    void notice(String t){ Toast.makeText(this,t,Toast.LENGTH_LONG).show(); }
    public static class BackupProvider extends ContentProvider {
        public boolean onCreate(){return true;}
        private File snapshot(Uri uri){
            String name=uri.getLastPathSegment();
            if(name==null || !name.matches("Cafe-[0-9]+[.]json"))throw new IllegalArgumentException();
            return new File(getContext().getCacheDir(),name);
        }
        public String getType(Uri uri){return "application/json";}
        public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
            if(!"r".equals(mode))throw new FileNotFoundException();
            return ParcelFileDescriptor.open(snapshot(uri),ParcelFileDescriptor.MODE_READ_ONLY);
        }
        public MatrixCursor query(Uri uri,String[] fields,String filter,String[] args,String order){
            File f=snapshot(uri);
            if(fields==null)fields=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
            MatrixCursor c=new MatrixCursor(fields);
            MatrixCursor.RowBuilder row=c.newRow();
            for(String col:fields){
                if(OpenableColumns.DISPLAY_NAME.equals(col))row.add(f.getName());
                else if(OpenableColumns.SIZE.equals(col))row.add(f.length());
                else row.add(null);
            }
            return c;
        }
        public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
        public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
        public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    }
    public class Storage {
        @JavascriptInterface public boolean hasLock(){return lock.enabled();}
        @JavascriptInterface public void security(){runOnUiThread(()->{if(hasWindowFocus())lock.settings();});}
        @JavascriptInterface public void lockNow(){runOnUiThread(()->lock.gate());}
        @JavascriptInterface public int sortMode(){
            return getPreferences(0).getInt("sort",0);
        }
        @JavascriptInterface public void setSort(int mode){
            getPreferences(0).edit().putInt("sort",mode).apply();
        }
        @JavascriptInterface public void telegram(){
            try {
                File file=new File(getCacheDir(),"Cafe-"+System.currentTimeMillis()+".json");
                String json=read(ledger.openRead());
                try(FileOutputStream out=new FileOutputStream(file)){
                    out.write(json.getBytes(StandardCharsets.UTF_8));
                }
                Uri uri=Uri.parse("content://ir.saleh.cafebook.backup/"+file.getName());
                runOnUiThread(()->{
                    Intent send=new Intent(Intent.ACTION_SEND).setType("application/json")
                        .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    send.setClipData(ClipData.newRawUri("Cafe",uri));
                    for(String pkg:new String[]{"org.telegram.messenger","org.telegram.messenger.web","org.thunderdog.challegram"}){
                        try{startActivity(send.setPackage(pkg));return;}
                        catch(ActivityNotFoundException | SecurityException ignored){}
                    }
                    new AlertDialog.Builder(Main.this)
                        .setTitle("تلگرام پیدا نشد")
                        .setMessage("می‌خواهی فایل حساب‌ها را با برنامه دیگری به اشتراک بگذاری؟")
                        .setNegativeButton("انصراف",null)
                        .setPositiveButton("انتخاب برنامه",(dialog,which)->{
                            try{startActivity(Intent.createChooser(send.setPackage(null),"ارسال نسخه پشتیبان"));}
                            catch(ActivityNotFoundException e){notice("برنامه‌ای برای ارسال پیدا نشد");}
                        }).show();
                });
            }catch(IOException e){runOnUiThread(()->notice("ساخت فایل پشتیبان ممکن نشد"));}
        }
        @JavascriptInterface public String load(){
            try { return read(ledger.openRead()); }
            catch(FileNotFoundException e){ if(!ledger.getBaseFile().exists())return "[]"; }
            catch(IOException e){}
            return "";
        }
        @JavascriptInterface public boolean save(String json,boolean replacing){
            return Daily.save(Main.this,json,replacing);
        }
        @JavascriptInterface public String copies(){return Daily.list(Main.this);}
        @JavascriptInterface public String snapshot(String name){return Daily.read(Main.this,name);}
        @JavascriptInterface public boolean dark(){return night();}
        @JavascriptInterface public void theme(boolean enabled){
            getPreferences(0).edit().putBoolean("night",enabled).apply();
            runOnUiThread(()->colors());
        }
        @JavascriptInterface public void message(String channel,String phone,String text){
            runOnUiThread(()->{
                if(lock.blocked()||!hasWindowFocus())return;
                if(text.length()>150000){notice("صورت‌حساب طولانی است. بازه کوتاه‌تری انتخاب کن.");return;}
                try{
                    if("sms".equals(channel)){
                        if(!phone.matches("[+]?[0-9]{7,15}"))return;
                        startActivity(new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",phone,null)).putExtra("sms_body",text));
                        return;
                    }
                    Intent intent=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text);
                    String[] packages="telegram".equals(channel)?new String[]{"org.telegram.messenger","org.telegram.messenger.web","org.thunderdog.challegram"}:
                        "whatsapp".equals(channel)?new String[]{"com.whatsapp","com.whatsapp.w4b"}:new String[]{};
                    for(String pkg:packages){
                        try{startActivity(intent.setPackage(pkg));return;}
                        catch(ActivityNotFoundException | SecurityException ignored){}
                    }
                    if(packages.length!=0){notice("برنامه پیدا نشد. از گزینهٔ اشتراک‌گذاری استفاده کن.");return;}
                    startActivity(Intent.createChooser(intent,"اشتراک‌گذاری صورت‌حساب"));
                }catch(RuntimeException ex){notice("برنامه مناسب پیدا نشد.");}
            });
        }
        @JavascriptInterface public void backup(boolean export){
            runOnUiThread(()->{
                Intent i=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(export?"application/json":"*/*");
                if(export)i.putExtra(Intent.EXTRA_TITLE,"Cafe-"+System.currentTimeMillis()+".json");
                try{startActivityForResult(i,export?1:2);}
                catch(ActivityNotFoundException e){notice("فایل‌منیجر در دسترس نیست");}
            });
        }
    }
    protected void onActivityResult(int code,int result,Intent i){
        super.onActivityResult(code,result,i);
        if(code==93){lock.recoveryResult(result==RESULT_OK);return;}
        if(result!=RESULT_OK || i==null || i.getData()==null)return;
        Runnable handle=()->handleFile(code,i);
        if(lock.blocked())deferred=handle;else handle.run();
    }
    private void handleFile(int code,Intent i){
        try {
            if(code==1){
                try(InputStream in=ledger.openRead();OutputStream out=getContentResolver().openOutputStream(i.getData(),"wt")){
                    out.write(read(in).getBytes(StandardCharsets.UTF_8));
                }
                notice("نسخه پشتیبان ذخیره شد");
            } else if(code==2){
                String data=read(getContentResolver().openInputStream(i.getData()));
                web.evaluateJavascript("restore("+JSONObject.quote(data)+")",null);
            }
        } catch(Exception e){notice("خطا در خواندن یا نوشتن فایل");}
    }
    boolean night(){return getPreferences(0).getBoolean("night",false);}
    void colors(){
        int bg=night()?0xff101a18:0xfffaf8f3;
        web.setBackgroundColor(bg);
        ((View)web.getParent()).setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(night()?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);
        File[] copies=getCacheDir().listFiles();
        if(copies!=null)for(File f:copies)
            if(f.getName().matches("Cafe-[0-9]+[.]json") && System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
        ledger=new AtomicFile(new File(getFilesDir(),"book.json"));
        android.widget.FrameLayout root=new android.widget.FrameLayout(this);
        web=new WebView(this);
        root.addView(web);
        root.setBackgroundColor(0xfffaf8f3);
        web.setBackgroundColor(0xfffaf8f3);
        getWindow().getDecorView().setSystemUiVisibility( View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=35){
            root.setOnApplyWindowInsetsListener((v,w)->{
                android.graphics.Insets a=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                ViewGroup.MarginLayoutParams p=(ViewGroup.MarginLayoutParams)v.getLayoutParams();
                if(p.topMargin!=a.top||p.bottomMargin!=a.bottom||p.leftMargin!=a.left||p.rightMargin!=a.right){
                    p.setMargins(a.left,a.top,a.right,a.bottom); v.setLayoutParams(p);
                }
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(root);
        colors();
        Daily.schedule(this);
        lock=new AppLock(this,root,web);
        registerReceiver(screenOff,new IntentFilter(Intent.ACTION_SCREEN_OFF));
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::onBackPressed);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
        });
        web.addJavascriptInterface(new Storage(),"Phone");
        lock.gate();
    }
    void showLedger(){
        if(!loaded){
            loaded=true;
            web.loadUrl("file:///android_asset/index.html");
        }
        if(deferred!=null){Runnable r=deferred;deferred=null;r.run();}
    }
    protected void onResume(){
        super.onResume();
        if(loaded&&!lock.blocked())web.evaluateJavascript("if(typeof refreshDay==='function')refreshDay()",null);
    }
    protected void onStop(){
        super.onStop();
        lock.leave();
    }
    protected void onDestroy(){
        unregisterReceiver(screenOff);
        lock.cancel();
        super.onDestroy();
    }
    public void onBackPressed(){if(lock.back())return;web.evaluateJavascript("goBack()",r->{if("false".equals(r))moveTaskToBack(true);});}
}
