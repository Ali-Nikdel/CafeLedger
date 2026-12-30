package ir.saleh.cafebook;

import android.app.job.*;
import android.content.*;
import android.util.AtomicFile;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import org.json.JSONArray;

public class Daily extends JobService {
    static final int JOB=207;
    static final long DAY=86400000L;
    static void schedule(Context c){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        try {
            if(js.getPendingJob(JOB)==null)js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Daily.class))
                .setPersisted(true).setPeriodic(DAY).build());
        }catch(RuntimeException ignored){}
        new Thread(()->capture(c,null)).start();
    }
    public boolean onStartJob(JobParameters p){
        new Thread(()->{capture(this,null);jobFinished(p,false);}).start();
        return true;
    }
    public boolean onStopJob(JobParameters p){return false;}
    static File folder(Context c){return new File(c.getFilesDir(),"daily");}
    static String[] files(Context c){
        String[] names=folder(c).list((dir,name)->name.matches("([0-9]{4}-[0-9]{2}-[0-9]{2}|previous)[.]json"));
        if(names==null)return new String[0];
        Arrays.sort(names,Collections.reverseOrder());
        return names;
    }
    static synchronized String list(Context c){
        JSONArray out=new JSONArray();
        for(String name:files(c))out.put(name);
        return out.toString();
    }
    static synchronized String read(Context c,String name){
        if(!Arrays.asList(files(c)).contains(name))return "";
        try{return Main.read(new AtomicFile(new File(folder(c),name)).openRead());}
        catch(IOException e){return "";}
    }
    static synchronized boolean capture(Context c,String data){
        File source=new File(c.getFilesDir(),"book.json");
        if(!source.isFile())return true;
        String name=LocalDate.now()+".json";
        File target=new File(folder(c),name);
        if(data==null && target.isFile() && source.lastModified()<=target.lastModified())return true;
        try{
            if(data==null)data=Main.read(new AtomicFile(source).openRead());
            if(data.isEmpty()||!write(target,data))return false;
            int count=0;
            for(String file:files(c))if(!file.equals("previous.json")&&++count>14)new AtomicFile(new File(folder(c),file)).delete();
            return true;
        }catch(IOException e){return false;}
    }
    static boolean write(File file,String data){
        AtomicFile dest=new AtomicFile(file);
        FileOutputStream out=null;
        try {
            byte[] bytes=data.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if(bytes.length>8000000)return false;
            out=dest.startWrite();out.write(bytes);dest.finishWrite(out);return true;
        }catch(IOException e){if(out!=null)dest.failWrite(out);return false;}
    }
    static synchronized boolean save(Context c,String data,boolean replacing){
        File book=new File(c.getFilesDir(),"book.json");
        if(replacing&&book.isFile()){
            try{if(!write(new File(folder(c),"previous.json"),Main.read(new AtomicFile(book).openRead())))return false;}
            catch(IOException ex){return false;}
        }
        if(!write(book,data))return false;
        if(!capture(c,data))((Main)c).runOnUiThread(()->((Main)c).notice("حساب ذخیره شد، ولی بکاپ روزانه ساخته نشد."));
        return true;
    }
}
