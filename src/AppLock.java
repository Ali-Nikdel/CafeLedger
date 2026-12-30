package ir.saleh.cafebook;

import android.content.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.biometrics.BiometricPrompt;
import android.os.*;
import android.security.keystore.*;
import android.text.*;
import android.util.Base64;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.security.*;
import javax.crypto.*;

final class AppLock {
    private final Main host;
    private final FrameLayout root;
    private final View book;
    private final SharedPreferences prefs;
    private static final String ALIAS="cafe.pin.v1";
    private static final int GREEN=0xff114d42;
    private ScrollView panel;
    private LinearLayout box;
    private CancellationSignal pending;
    private boolean locked,requested,recovering;
    private int generation;

    AppLock(Main host,FrameLayout root,View book){
        this.host=host; this.root=root; this.book=book;
        prefs=host.getSharedPreferences("lock",0);
        protect();
    }
    boolean enabled(){return prefs.contains("pin");}
    boolean bio(){return prefs.getBoolean("bio",false);}
    boolean blocked(){return locked;}
    void protect(){
        if(enabled())host.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else host.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    void cancel(){
        generation++;
        if(pending!=null){pending.cancel();pending=null;}
    }
    void leave(){
        recovering=false;
        cancel();
        if(enabled())gate();
        else if(panel!=null)open();
    }
    boolean back(){
        if(panel==null)return false;
        if(locked)host.moveTaskToBack(true);else open();
        return true;
    }
    void open(){
        cancel();
        hideKeys();
        locked=false;
        if(panel!=null)root.removeView(panel);
        panel=null; box=null;
        book.setVisibility(View.VISIBLE);
        host.showLedger();
    }
    private void hideKeys(){
        host.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
    }
    private int dp(int n){return Math.round(n*host.getResources().getDisplayMetrics().density);}
    private void add(View v){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(12);
        box.addView(v,lp);
    }
    private GradientDrawable shape(int color){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(15));return bg;
    }
    private TextView label(String t,int size,int color){
        TextView v=new TextView(host); v.setText(t);v.setTextSize(size);v.setTextColor(host.night()?(color==0xffab4528?0xffffad94:0xffccede3):color);
        v.setGravity(Gravity.CENTER);v.setTextDirection(View.TEXT_DIRECTION_RTL);
        add(v);return v;
    }
    private void page(String title,String hint){
        cancel();
        hideKeys();
        book.setVisibility(View.INVISIBLE);
        if(panel!=null)root.removeView(panel);
        panel=new ScrollView(host);panel.setFillViewport(true);panel.setBackgroundColor(host.night()?0xff101a18:0xfffaf8f3);
        box=new LinearLayout(host);box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(26),dp(18),dp(26),dp(30));box.setGravity(Gravity.CENTER);
        box.setFocusableInTouchMode(true);
        panel.addView(box);root.addView(panel);box.requestFocus();
        label("دفتر حساب کافه",16,GREEN);
        label(title,24,GREEN).setTypeface(null,1);
        label(hint,15,0xff445955);
    }
    private void action(String text,boolean primary,Runnable task){
        Button b=new Button(host);b.setText(text);b.setTextSize(16);b.setMinHeight(dp(52));
        b.setBackground(shape(primary?GREEN:(host.night()?0xff25473e:0xffe0eee8)));b.setTextColor(primary?0xffffffff:(host.night()?0xffbcf3de:GREEN));
        b.setOnClickListener(v->task.run());add(b);
    }
    private EditText field(String hint){
        EditText f=new EditText(host);f.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        f.setFilters(new InputFilter[]{new InputFilter.LengthFilter(12)});
        f.setHint(hint);f.setGravity(Gravity.CENTER);f.setTextColor(host.night()?0xffeeeeee:GREEN);f.setHintTextColor(host.night()?0xffb0ccc3:0xff63766f);
        f.setBackground(shape(host.night()?0xff23342f:0xffffffff));f.setMinHeight(dp(56));f.setSingleLine(true);f.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());f.setSaveEnabled(false);
        f.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        f.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        add(f);return f;
    }
    private void submit(EditText f,Runnable action){
        f.setOnEditorActionListener((v,id,e)->{
            if(id==EditorInfo.IME_ACTION_DONE||(e!=null&&e.getKeyCode()==66&&e.getAction()==KeyEvent.ACTION_DOWN)){action.run();return true;}
            return false;
        });
    }
    private String digits(EditText f){
        StringBuilder s=new StringBuilder();
        for(char c:f.getText().toString().toCharArray()){
            int n=Character.digit(c,10);if(n<0)return "";s.append(n);
        }
        return s.toString();
    }
    // Only the verifier is stored in preferences. Its key stays in Android Keystore.
    private byte[] verifier(String pin) throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        Key key=store.getKey(ALIAS,null);
        if(key==null){
            if(enabled())throw new KeyStoreException();
            KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256,"AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_SIGN).build());
            key=gen.generateKey();
        }
        Mac m=Mac.getInstance("HmacSHA256");m.init(key);
        return m.doFinal(pin.getBytes("UTF-8"));
    }
    void gate(){
        if(!enabled()){open();return;}
        locked=true;
        verify(false);
    }
    void settings(){
        if(locked||panel!=null)return;
        if(enabled())verify(true);else setup();
    }
    private void verify(boolean manage){
        page(manage?"تنظیمات قفل":"دفتر قفل است",manage?"برای تغییر تنظیمات، رمز فعلی را وارد کن.":"رمز عددی برنامه را وارد کن.");
        EditText f=field("رمز عبور");
        TextView msg=label("",14,0xffab4528);
        Runnable test=()->{
            long now=System.currentTimeMillis();
            long wait=prefs.getLong("until",0)-now;
            if(wait>0&&wait<=30000){msg.setText("لطفاً "+((wait+999)/1000)+" ثانیه صبر کن.");return;}
            try{
                boolean ok=MessageDigest.isEqual(verifier(digits(f)),Base64.decode(prefs.getString("pin",""),Base64.NO_WRAP));
                f.setText("");
                if(!ok){
                    int tries=prefs.getInt("tries",0)+1;
                    prefs.edit().putInt("tries",tries).putLong("until",tries>=5?now+30000:0).commit();
                    msg.setText(tries>=5?"رمز اشتباه است. ۳۰ ثانیه صبر کن.":"رمز اشتباه است.");
                    return;
                }
                reset();
                if(manage)options();else open();
            }catch(Exception e){msg.setText("بررسی رمز ممکن نشد. دوباره تلاش کن.");}
        };
        action(manage?"ادامه":"ورود",true,test);submit(f,test);
        if(manage)action("انصراف",false,this::open);
        else if(bio()&&Build.VERSION.SDK_INT>=28)action("ورود بیومتریک",false,()->authenticate(false));
        if(!manage)action("رمز را فراموش کرده‌ام",false,()->{
            android.app.KeyguardManager km=host.getSystemService(android.app.KeyguardManager.class);
            if(!km.isDeviceSecure()){host.notice("بازیابی به قفل امن گوشی نیاز دارد.");return;}
            android.content.Intent intent=km.createConfirmDeviceCredentialIntent("دفتر حساب کافه","برای تعیین رمز جدید هویت خود را تأیید کن.");
            if(intent==null){host.notice("تأیید هویت در دسترس نیست.");return;}
            try{requested=true;host.startActivityForResult(intent,93);}
            catch(RuntimeException e){requested=false;host.notice("تأیید هویت در دسترس نیست.");}
        });
    }
    void recoveryResult(boolean ok){
        boolean allowed=ok&&requested&&locked&&enabled();
        requested=false;
        if(allowed){recovering=true;setup();}
    }
    private void reset(){prefs.edit().remove("until").remove("tries").apply();}
    private void setup(){
        page(enabled()?"تغییر رمز":"تعیین رمز عبور","رمز عددی ۶ تا ۱۲ رقمی انتخاب کن. بازیابی با احراز هویت گوشی انجام می‌شود. فایل پشتیبان با این رمز قفل نمی‌شود.");
        EditText first=field("رمز جدید"),second=field("تکرار رمز");
        first.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        first.setOnEditorActionListener((v,i,e)->{second.requestFocus();return true;});
        TextView msg=label("",14,0xffab4528);
        Runnable save=()->{
            String pin=digits(first);
            if(pin.length()<6){msg.setText("حداقل ۶ رقم لازم است.");return;}
            if(!pin.equals(digits(second))){msg.setText("دو رمز یکسان نیستند.");return;}
            try{
                String data=Base64.encodeToString(verifier(pin),Base64.NO_WRAP);
                if(!prefs.edit().putString("pin",data).commit())throw new Exception();
                if(recovering){
                    prefs.edit().putBoolean("bio",false).apply();recovering=false;locked=false;
                }
                reset();protect();options();
            }catch(Exception e){msg.setText("ذخیره رمز ممکن نشد.");}
        };
        action("ذخیره رمز",true,save);submit(second,save);
        action("انصراف",false,()->{if(recovering){recovering=false;gate();}else open();});
    }
    private void options(){
        page("قفل برنامه فعال است","با خروج از برنامه، دفتر قفل می‌شود. هر بیومتریک ثبت‌شده روی گوشی می‌تواند برای ورود استفاده شود.");
        if(Build.VERSION.SDK_INT>=28){
            action(bio()?"غیرفعال کردن ورود بیومتریک":"فعال کردن ورود بیومتریک",true,()->{
                if(bio()){prefs.edit().putBoolean("bio",false).apply();options();}
                else authenticate(true);
            });
        }else label("ورود بیومتریک از اندروید ۹ در دسترس است.",14,GREEN);
        action("تغییر رمز",false,this::setup);
        action("حذف قفل برنامه",false,()->{
            page("حذف قفل برنامه","رمز و ورود بیومتریک غیرفعال شوند؟ حساب‌ها باقی می‌مانند.");
            action("تأیید حذف قفل",true,()->{prefs.edit().clear().commit();protect();open();});
            action("انصراف",false,this::options);
        });
        action("بازگشت به دفتر",false,this::open);
    }
    private void authenticate(boolean enable){
        cancel();hideKeys();
        final int request=generation;
        pending=new CancellationSignal();
        try{
            new BiometricPrompt.Builder(host).setTitle("دفتر حساب کافه")
                .setSubtitle(enable?"فعال کردن ورود بیومتریک":"باز کردن دفتر")
                .setNegativeButton(enable?"انصراف":"ورود با رمز",host.getMainExecutor(),(d,w)->cancel())
                .build().authenticate(pending,host.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){
                        if(request!=generation||host.isFinishing()||host.isDestroyed())return;
                        if(enable){prefs.edit().putBoolean("bio",true).apply();options();}
                        else {reset();open();}
                    }
                    public void onAuthenticationError(int code,CharSequence reason){
                        if(request==generation)host.notice("ورود بیومتریک انجام نشد. "+reason);
                    }
                });
        }catch(RuntimeException e){host.notice("بیومتریک گوشی در دسترس نیست.");}
    }
}
