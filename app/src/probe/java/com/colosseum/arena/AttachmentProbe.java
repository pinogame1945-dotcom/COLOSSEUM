package com.colosseum.arena;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import java.util.Locale;
import java.util.function.Supplier;

/** First-stage attachment experiment. No automatic clicks or sends. */
final class AttachmentProbe {
 static final int REQUEST=716;
 private final Activity owner;
 private final Supplier<String> scope;
 private String picking="",bound="",name="",mime="";
 private Uri file;
 private ValueCallback<Uri[]> callback;
 private AlertDialog dialog;
 AttachmentProbe(Activity a,Supplier<String> s){owner=a;scope=s;}
 boolean busy(){return file!=null||!picking.isEmpty()||callback!=null;}
 boolean selected(){return file!=null;}
 String name(){return name;}
 private void tell(String text){android.widget.Toast.makeText(owner,text,android.widget.Toast.LENGTH_SHORT).show();}
 boolean valid(){return file!=null&&!bound.isEmpty()&&bound.equals(scope.get());}
 void pick(){
  if(callback!=null||!picking.isEmpty())return;
  String key=scope.get();if(key.isEmpty()){tell("停止中のChatGPT・モガドールのARENAが必要です");return;}
  picking=key;
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{owner.startActivityForResult(i,REQUEST);}catch(RuntimeException e){picking="";tell("ファイル選択を開始できません");}
 }
 void result(int result,Intent data){
  String key=picking;picking="";
  if(result!=Activity.RESULT_OK||data==null||key.isEmpty()||!key.equals(scope.get()))return;
  Uri uri=data.getData();
  if(uri==null||!"content".equals(uri.getScheme())){tell("対応外のファイルURI");return;}
  String n="選択ファイル",m;
  try{
   m=owner.getContentResolver().getType(uri);
   try(Cursor c=owner.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
    if(c!=null&&c.moveToFirst()&&!c.isNull(0))n=c.getString(0);
   }
  }catch(RuntimeException e){tell("ファイル情報を取得できません");return;}
  if(m==null||m.isEmpty()){tell("ファイル形式を確認できません");return;}
  file=uri;bound=key;mime=m;name=n.replaceAll("[\\p{Cntrl}]"," ");if(name.length()>120)name=name.substring(0,120);
 }
 private boolean accepts(String[] types){
  if(types==null||types.length==0)return true;
  boolean any=false;String actual=mime.toLowerCase(Locale.ROOT),filename=name.toLowerCase(Locale.ROOT);
  for(String group:types){if(group==null)continue;for(String raw:group.split(",")){
   String t=raw.trim().toLowerCase(Locale.ROOT);if(t.isEmpty())continue;any=true;
   if(t.equals("*/*")||t.equals(actual)||t.startsWith(".")&&filename.endsWith(t)||t.endsWith("/*")&&actual.startsWith(t.substring(0,t.length()-1)))return true;
  }}return !any;
 }
 boolean offer(String target,ValueCallback<Uri[]> cb,WebChromeClient.FileChooserParams p,Supplier<Boolean> allowed){
  if(!allowed.get()||!valid()||callback!=null||p==null||p.isCaptureEnabled()||(p.getMode()!=WebChromeClient.FileChooserParams.MODE_OPEN&&p.getMode()!=WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE)||!accepts(p.getAcceptTypes())){cb.onReceiveValue(null);return true;}
  callback=cb;
  AlertDialog d=new AlertDialog.Builder(owner).setTitle(target+" に添付")
   .setMessage(name+" を公式会話に渡します。サービスへのアップロードが開始される可能性があります。")
   .setNegativeButton("取消",null).setPositiveButton("添付",(x,i)->{
    if(callback!=cb)return;
    Uri uri=allowed.get()&&valid()?file:null;callback=null;cb.onReceiveValue(uri==null?null:new Uri[]{uri});
   }).create();
  dialog=d;
  d.setOnDismissListener(x->{if(dialog==d)dialog=null;if(callback==cb){callback=null;cb.onReceiveValue(null);}});
  d.show();return true;
 }
 void clear(){
  ValueCallback<Uri[]> cb=callback;callback=null;AlertDialog d=dialog;dialog=null;
  if(d!=null)d.dismiss();if(cb!=null)cb.onReceiveValue(null);
  file=null;bound="";picking="";name="";mime="";
 }
 /** Only structure/counts. Never read file names, values, content, credentials or arbitrary labels. */
 static String script(int tab){
  String origin=tab==0?"(location.hostname==='chatgpt.com'||location.hostname==='www.chatgpt.com')":"(location.hostname==='muse.ai'||location.hostname.endsWith('.muse.ai'))";
  return "(()=>{if(location.protocol!=='https:'||location.port&&location.port!=='443'||!"+origin+")return {status:'origin'};"+"""
   const visible=e=>e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
   const inputs=[...document.querySelectorAll('input[type=file]')];
   const safeAccept=s=>String(s||'').split(',').slice(0,20).map(x=>x.trim()).filter(x=>/^(?:[a-z0-9.+-]+\\/[a-z0-9.*+-]+|\\*\\/\\*|\\.[a-z0-9]{1,12})$/i.test(x)).join(',');
   const words=/^(attach|attach file|attach files|add files|upload|upload file|upload files|add photos and files|添付|ファイルを添付|ファイルを追加|ファイルをアップロード|写真とファイルを追加)$/i;
   const controls=[...document.querySelectorAll('button,[role=button],label')].filter(e=>visible(e)&&words.test((e.getAttribute('aria-label')||e.getAttribute('title')||'').trim()));
   return {status:'ok',fileInputs:inputs.length,inputs:inputs.slice(0,12).map(e=>({visible:visible(e),disabled:e.disabled,multiple:e.multiple,accept:safeAccept(e.accept),selected:e.files?e.files.length:0,form:!!e.closest('form')})),attachControls:controls.length,controls:controls.slice(0,12).map(e=>({tag:e.tagName,disabled:!!e.disabled||e.getAttribute('aria-disabled')==='true',form:!!e.closest('form')})),progress:[...document.querySelectorAll('progress,[role=progressbar]')].filter(visible).length,busy:[...document.querySelectorAll('[aria-busy=true]')].filter(visible).length};
  """+"})()";
 }
}
