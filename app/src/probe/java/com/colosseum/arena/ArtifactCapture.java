package com.colosseum.arena;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.webkit.WebView;
import android.webkit.URLUtil;
import android.widget.Toast;
import org.json.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** First-stage artifact receiver. Files are local, not forwarded to an AI. */
final class ArtifactCapture {
 private final Activity activity;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Consumer<String> log;
 private Job job;
 ArtifactCapture(Activity a,Consumer<String> log){activity=a;this.log=log;}
 boolean busy(){return job!=null;}
 void cancel(String reason){if(job!=null)job.fail(reason);}
 void pageChanged(WebView view){if(job!=null&&job.view==view)job.fail("ページ遷移");}
 private void tell(String text){Toast.makeText(activity,text,Toast.LENGTH_LONG).show();}
 private File directory(){return new File(activity.getFilesDir(),"artifacts");}
 void menu(int tab,WebView view,String page,BooleanSupplier guard){
  if(busy()){tell("成果物取得中。STOPで中止");return;}
  new AlertDialog.Builder(activity).setTitle("成果物取得試験")
   .setItems(new String[]{"最新回答のダウンロードリンク","手動ダウンロード待機","取得済みファイル"},(d,i)->{
    if(i==2){showSaved();return;}
    if(!guard.getAsBoolean()||busy()){tell("対象画面が変化");return;}
    job=new Job(tab,view,page,guard);
    if(i==0)job.scan();else{job.waiting=true;job.armTimeout();log.accept("ARTIFACT armed manual "+tab);tell("回答のダウンロードリンクを押してください");}
   }).setNegativeButton("取消",null).show();
 }
 void onDownload(int tab,WebView view,String url,String disposition,String mime,long length){
  Job j=job;
  if(j==null||j.tab!=tab||j.view!=view||!j.waiting||!j.valid()){
   log.accept("ARTIFACT download event (not armed)");tell("成果物取得試験→手動ダウンロード待機から開始してください");return;
  }
  String protocol=android.net.Uri.parse(url==null?"":url).getScheme();
  log.accept("ARTIFACT download event scheme="+("https".equals(protocol)||"blob".equals(protocol)||"data".equals(protocol)?protocol:"other")+" size="+length);
  if(!"https".equals(protocol)&&!"blob".equals(protocol)&&!"data".equals(protocol)){j.fail("未対応のダウンロード方式");return;}
  j.waiting=false;
  String fileName=URLUtil.guessFileName(url,disposition,mime);
  j.eval("event",url,fileName,mime==null?"":mime,-1,0,r->j.started(r));
 }
 private void showSaved(){
  File[] dirs=directory().listFiles(File::isDirectory);
  java.util.ArrayList<String> lines=new java.util.ArrayList<>();
  if(dirs!=null){java.util.Arrays.sort(dirs,(a,b)->Long.compare(b.lastModified(),a.lastModified()));for(File dir:dirs){File[] fs=dir.listFiles(File::isFile);if(fs!=null)for(File f:fs)if(!f.getName().endsWith(".partial"))lines.add(f.getName()+" / "+f.length()+" bytes");}}
  new AlertDialog.Builder(activity).setTitle("取得済みファイル（端末内）").setMessage(lines.isEmpty()?"まだありません":String.join("\n",lines)).setPositiveButton("閉じる",null).show();
 }
 private final class Job {
  final int tab;final WebView view;final String page,key="__colosseum_artifact_"+UUID.randomUUID().toString().replace("-","");final BooleanSupplier guard;
  boolean waiting;long size=-1,offset;File folder,temp,finalFile;OutputStream out;MessageDigest digest;Runnable expiry;
  Job(int tab,WebView view,String page,BooleanSupplier guard){this.tab=tab;this.view=view;this.page=page;this.guard=guard;}
  boolean valid(){if(job!=this)return false;if(!guard.getAsBoolean()||!page.equals(view.getUrl())){fail("対象画面変更");return false;}return true;}
  void armTimeout(){if(expiry!=null)handler.removeCallbacks(expiry);expiry=()->{if(job==this)fail(waiting?"ダウンロードイベント未検知":"取得応答タイムアウト");};handler.postDelayed(expiry,180000);}
  void later(Runnable r,long delay){handler.postDelayed(()->{if(valid())r.run();},delay);}
  void eval(String op,String url,String name,String mime,int index,long offset,Consumer<JSONObject> next){
   if(!valid())return;
   final boolean[] done={false};Runnable timeout=()->{if(!done[0]&&job==this){done[0]=true;fail("WebView応答なし");}};handler.postDelayed(timeout,12000);
   try{view.evaluateJavascript(ArtifactScripts.js(tab,page,key,op,url,name,mime,index,offset),raw->{
    if(done[0]||job!=this)return;done[0]=true;handler.removeCallbacks(timeout);
    if(!valid())return;
    try{next.accept(new JSONObject(raw));}catch(Exception e){fail("取得応答処理失敗 "+e.getClass().getSimpleName());}
   });}catch(Exception e){handler.removeCallbacks(timeout);fail("WebView呼出失敗");}
  }
  void scan(){
   armTimeout();
   eval("scan","","","",-1,0,r->{
    JSONArray links=r.optJSONArray("links");int n=links==null?0:links.length();log.accept("ARTIFACT scan "+tab+" links="+n);
    if(n==0){fail("リンク未検出。手動ダウンロード待機も試せます");return;}
    String[] names=new String[n];
    for(int i=0;i<n;i++){JSONObject o=links.optJSONObject(i);names[i]=o.optString("label")+" ["+o.optString("scheme")+"]";}
    new AlertDialog.Builder(activity).setTitle("取得するリンク").setItems(names,(d,i)->{
     if(!valid())return;waiting=true;armTimeout();
     eval("choose","","","",i,0,this::started);
    }).setNegativeButton("取消",(d,i)->fail("取消")).setOnCancelListener(d->fail("取消")).show();
   });
  }
  void started(JSONObject r){
   String state=r.optString("status");log.accept("ARTIFACT start "+state+" scheme="+r.optString("scheme"));
   if("clicked".equals(state)){if(waiting)tell("ダウンロードイベント待機中");return;}
   waiting=false;
   if(!"fetch_started".equals(state)){fail(state);return;}
   armTimeout();later(this::poll,300);
  }
  void poll(){
   eval("status","","","",-1,0,r->{
    String state=r.optString("status");
    if("fetching".equals(state)){later(this::poll,500);return;}
    if(!"ready".equals(state)){fail(state+" HTTP="+r.optInt("code"));return;}
    size=r.optLong("size",-1);
    if(size<0){fail("サイズ不明");return;}
    String name=safeName(r.optString("name"));
    try{
     folder=new File(directory(),UUID.randomUUID().toString());if(!folder.mkdirs())throw new IOException();
     temp=new File(folder,name+".partial");finalFile=new File(folder,name);
     out=new BufferedOutputStream(new FileOutputStream(temp));digest=MessageDigest.getInstance("SHA-256");
    }catch(Exception e){fail("保存領域を作成できません");return;}
    log.accept("ARTIFACT bytes ready size="+size);armTimeout();read();
   });
  }
  void read(){
   eval("chunk","","","",-1,offset,r->{
    String state=r.optString("status");
    if("reading".equals(state)){later(this::read,70);return;}
    if("eof".equals(state)){finish();return;}
    if(!"chunk".equals(state)||r.optLong("offset",-1)!=offset){fail("チャンク不一致 "+state);return;}
    try{
     byte[] bytes=android.util.Base64.decode(r.getString("data"),android.util.Base64.DEFAULT);
     if(bytes.length<=0||bytes.length!=r.optInt("count")||offset+bytes.length>size)throw new IOException();
     out.write(bytes);digest.update(bytes);offset+=bytes.length;
     armTimeout();later(this::read,0);
    }catch(Exception e){fail("ファイル書込失敗");}
   });
  }
  void finish(){
   if(offset!=size){fail("サイズ不一致");return;}
   try{out.close();out=null;if(!temp.renameTo(finalFile))throw new IOException();
    StringBuilder hash=new StringBuilder();for(byte b:digest.digest())hash.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
    log.accept("ARTIFACT SAVED bytes="+size+" sha256="+hash);
    String text=finalFile.getName()+"\n"+size+" bytes\nSHA-256: "+hash;
    cleanup(false);
    new AlertDialog.Builder(activity).setTitle("成果物取得成功").setMessage(text).setPositiveButton("閉じる",null).show();
   }catch(Exception e){fail("保存確定失敗");}
  }
  void cleanup(boolean remove){
   if(job!=this)return;job=null;handler.removeCallbacksAndMessages(null);
   if(out!=null)try{out.close();}catch(Exception ignored){}out=null;
   if(remove){if(temp!=null)temp.delete();if(folder!=null)folder.delete();}
   try{if(page.equals(view.getUrl()))view.evaluateJavascript(ArtifactScripts.js(tab,page,key,"clear","","","",-1,0),null);}catch(Exception ignored){}
  }
  void fail(String why){if(job!=this)return;log.accept("ARTIFACT STOP "+why);cleanup(true);tell("成果物取得停止: "+why);}
 }
 private static String safeName(String raw){
  String s=raw==null?"":raw.replaceAll("[\\\\/\\p{Cntrl}]","_").trim();
  if(s.isEmpty()||s.equals(".")||s.equals(".."))s="artifact.bin";
  if(s.length()>120)s=s.substring(0,120);
  return s;
 }
}
