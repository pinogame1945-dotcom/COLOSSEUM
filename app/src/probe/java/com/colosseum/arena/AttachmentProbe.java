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

/** Native, explicitly approved file handoff and read-only image readiness observations. */
final class AttachmentProbe {
 static final int REQUEST=716;
 private final Activity owner;
 private final Supplier<String> scope;
 private String picking="",bound="",name="",mime="";
 private Uri file;
 private ValueCallback<Uri[]> callback;
 private AlertDialog dialog;
 private int chooserCount=0,handoffMask=0;
 int chooserCount(){return chooserCount;}
 boolean handed(int tab){return (handoffMask&(1<<tab))!=0;}
 boolean chooserPending(){return callback!=null;}
 private final java.util.ArrayDeque<String> events=new java.util.ArrayDeque<>();
 private void event(String line){if(events.size()>=60)events.removeFirst();events.addLast(android.os.SystemClock.elapsedRealtime()+" / "+line);}
 String log(){return events.isEmpty()?"ファイル選択要求なし":String.join("\n",events);}
 void note(String line){event(line);}
 AttachmentProbe(Activity a,Supplier<String> s){owner=a;scope=s;}
 boolean busy(){return file!=null||!picking.isEmpty()||callback!=null;}
 boolean selected(){return file!=null;}
 boolean image(){return selected()&&mime.toLowerCase(Locale.ROOT).startsWith("image/");}
 String name(){return name;}
 private void tell(String text){android.widget.Toast.makeText(owner,text,android.widget.Toast.LENGTH_SHORT).show();}
 boolean valid(){return file!=null&&!bound.isEmpty()&&bound.equals(scope.get());}
 void pick(){
  if(callback!=null||!picking.isEmpty())return;
  String key=scope.get();if(key.isEmpty()){tell("停止中のChatGPT・モガドールのARENAが必要です");return;}
  picking=key;event("PICK requested");
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{owner.startActivityForResult(i,REQUEST);}catch(RuntimeException e){picking="";tell("ファイル選択を開始できません");}
 }
 void result(int result,Intent data){
  String key=picking;picking="";
  if(result!=Activity.RESULT_OK||data==null||key.isEmpty()||!key.equals(scope.get())){event("PICK canceled or scope changed");return;}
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
  file=uri;bound=key;mime=m;handoffMask=0;event("PICK selected");name=n.replaceAll("[\\p{Cntrl}]"," ");if(name.length()>120)name=name.substring(0,120);
 }
 private boolean accepts(String[] types){
  if(types==null||types.length==0)return true;
  boolean any=false;String actual=mime.toLowerCase(Locale.ROOT),filename=name.toLowerCase(Locale.ROOT);
  for(String group:types){if(group==null)continue;for(String raw:group.split(",")){
   String t=raw.trim().toLowerCase(Locale.ROOT);if(t.isEmpty())continue;any=true;
   if(t.equals("*/*")||t.equals(actual)||t.startsWith(".")&&filename.endsWith(t)||t.endsWith("/*")&&actual.startsWith(t.substring(0,t.length()-1)))return true;
  }}return !any;
 }
 boolean offer(int tab,String target,ValueCallback<Uri[]> cb,WebChromeClient.FileChooserParams p,Supplier<Boolean> allowed,Runnable onHandoff){
  chooserCount++;
  event("CHOOSER "+target+" mode="+(p==null?-1:p.getMode())+" capture="+(p!=null&&p.isCaptureEnabled())+" staged="+selected());
  String reason=!allowed.get()?"view_guard":!valid()?(file==null?"no_staged_file":"scope_changed"):callback!=null?"pending_callback":handed(tab)?"already_handed":p==null?"no_params":p.isCaptureEnabled()?"capture_request":(p.getMode()!=WebChromeClient.FileChooserParams.MODE_OPEN&&p.getMode()!=WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE)?"mode_unsupported":!accepts(p.getAcceptTypes())?"mime_rejected":"";
  if(!reason.isEmpty()){event("CHOOSER "+target+" rejected "+reason);cb.onReceiveValue(null);tell("添付拒否: "+reason);return true;}
  event("CHOOSER "+target+" confirmation");
  callback=cb;
  AlertDialog d=new AlertDialog.Builder(owner).setTitle(target+" に添付")
   .setMessage(name+" を公式会話に渡します。サービスへのアップロードが開始される可能性があります。")
   .setNegativeButton("取消",null).setPositiveButton("添付",(x,i)->{
    if(callback!=cb)return;
    Uri uri=allowed.get()&&valid()?file:null;callback=null;
    event("CHOOSER "+target+(uri==null?" canceled_at_confirm":" URI handed off"));cb.onReceiveValue(uri==null?null:new Uri[]{uri});if(uri!=null){handoffMask|=1<<tab;onHandoff.run();}
   }).create();
  dialog=d;
  d.setOnDismissListener(x->{if(dialog==d)dialog=null;if(callback==cb){callback=null;event("CHOOSER "+target+" dismissed");cb.onReceiveValue(null);}});
  d.show();return true;
 }
 void clear(){
  ValueCallback<Uri[]> cb=callback;callback=null;AlertDialog d=dialog;dialog=null;
  if(d!=null)d.dismiss();if(cb!=null)cb.onReceiveValue(null);
  if(file!=null)event("PICK cleared");file=null;bound="";picking="";name="";mime="";handoffMask=0;
 }
 /** One user-requested chooser attempt. No synthetic retry or send click. */
 static String openChooser(int tab){
  if(tab!=0&&tab!=1)throw new IllegalArgumentException("tab");
  String origin=tab==0?"(location.hostname==='chatgpt.com'||location.hostname==='www.chatgpt.com')":"(location.hostname==='muse.ai'||location.hostname.endsWith('.muse.ai'))";
  return "(()=>{if(location.protocol!=='https:'||location.port&&location.port!=='443'||!"+origin+")return {status:'origin'};const tab="+tab+";"+"""
   const visible=e=>e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
   const all=[...document.querySelectorAll('input[type=file]')];
   if(all.some(e=>e.files&&e.files.length))return {status:'existing_selection'};
   let candidates=[];
   if(tab===0){
    const forms=[...new Set(all.map(e=>e.closest('form')).filter(Boolean))];
    if(forms.length!==1)return {status:'form_ambiguous',count:forms.length};
    const form=forms[0];
    if(![...form.querySelectorAll('[contenteditable=true],textarea')].some(visible))return {status:'composer_missing'};
    candidates=all.filter(e=>e.closest('form')===form&&!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&e.multiple&&!e.accept.trim());
   }else{
    if(all.length!==1)return {status:'input_ambiguous',count:all.length};
    const roots=[...document.querySelectorAll('[data-hatch-composer-root]')].filter(visible);
    if(roots.length!==1)return {status:'composer_ambiguous',count:roots.length};
    candidates=all.filter(e=>!e.disabled&&e.getAttribute('aria-disabled')!=='true'&&e.multiple&&!e.accept.trim());
   }
   if(candidates.length!==1)return {status:'input_ambiguous',count:candidates.length};
   if(!candidates[0].isConnected)return {status:'input_changed'};
   candidates[0].click();
   return {status:'chooser_click_requested'};
  """+"})()";
 }
 /** Same conservative readiness predicate used at preview polling and the final send click. */
 static String imageGateFunction(){
  return """
   const imageGate=(root,tab)=>{
    if(!root)return {imageState:'no_composer',imageCount:0};
    const shown=e=>e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
    const imgs=[...root.querySelectorAll('img')].filter(shown);
    const n=imgs.length;
    const blocked=[...root.querySelectorAll('progress,[role=progressbar],[aria-busy=true],[role=alert]')].some(shown)||[...document.querySelectorAll('progress,[role=progressbar],[aria-busy=true]')].some(shown);
    if(blocked)return {imageState:'busy_or_alert',imageCount:n};
    if(n===0)return {imageState:'empty',imageCount:0};
    if(n!==1)return {imageState:'ambiguous',imageCount:n};
    const e=imgs[0],src=e.getAttribute('src')||'';
    const kind=src.startsWith('data:')?'data':src.startsWith('blob:')?'blob':'other';
    const rect=e.getBoundingClientRect();
    if(kind!==(tab===0?'data':'blob')||!e.complete||e.naturalWidth<=0||rect.width<24||rect.height<24)return {imageState:'not_ready',imageCount:n};
    return {imageState:'preview_ready',imageCount:n};
   };
  """;
 }
 /** Only structure/counts. Never read file names, values, content, credentials or arbitrary labels. */
 static String script(int tab){
  String origin=tab==0?"(location.hostname==='chatgpt.com'||location.hostname==='www.chatgpt.com')":"(location.hostname==='muse.ai'||location.hostname.endsWith('.muse.ai'))";
  return "(()=>{if(location.protocol!=='https:'||location.port&&location.port!=='443'||!"+origin+")return {status:'origin'};"+imageGateFunction()+"const gateTab="+tab+";"+"""
   const visible=e=>e.isConnected&&e.getClientRects().length>0&&getComputedStyle(e).visibility!=='hidden';
   const inputs=[...document.querySelectorAll('input[type=file]')];
   const safeAccept=s=>String(s||'').split(',').slice(0,20).map(x=>x.trim()).filter(x=>/^(?:[a-z0-9.+-]+\\/[a-z0-9.*+-]+|\\*\\/\\*|\\.[a-z0-9]{1,12})$/i.test(x)).join(',');
   const words=/^(attach|attach file|attach files|add files|upload|upload file|upload files|add photos and files|添付|ファイルを添付|ファイルを追加|ファイルをアップロード|写真とファイルを追加)$/i;
   const controls=[...document.querySelectorAll('button,[role=button],label')].filter(e=>visible(e)&&words.test((e.getAttribute('aria-label')||e.getAttribute('title')||'').trim()));
   const roots=[...document.querySelectorAll('[data-thread-scroll-footer],[data-hatch-composer-root]')].filter(visible);
   const forms=[...new Set(inputs.map(e=>e.closest('form')).filter(Boolean))];
   const scope=roots.length===1?roots[0]:roots.length===0&&forms.length===1?forms[0]:null;
   const count=(r,s)=>r?[...r.querySelectorAll(s)].filter(visible).length:0;
   const safeToken=v=>/^[a-z][a-z0-9_-]{0,70}$/i.test(v||'')?v:'';
   const known=/attach|upload|file|preview|remove|delete|image|photo|composer|progress/i;
   const candidates=scope?[...scope.querySelectorAll('button,[role=button],img,[data-testid],[data-slot],[role=progressbar]')].filter(visible):[];
   const summary=candidates.filter(e=>e.tagName==='IMG'||known.test((e.getAttribute('data-testid')||'')+' '+(e.getAttribute('aria-label')||'')+' '+(e.getAttribute('title')||''))).slice(0,40).map(e=>({tag:e.tagName,testid:known.test(e.getAttribute('data-testid')||'')?safeToken(e.getAttribute('data-testid')):'',slot:safeToken(e.getAttribute('data-slot')),ariaKind:/remove|delete|削除/i.test(e.getAttribute('aria-label')||'')?'remove':/attach|upload|file|添付/i.test(e.getAttribute('aria-label')||'')?'attachment':'other',disabled:!!e.disabled||e.getAttribute('aria-disabled')==='true',children:e.childElementCount,srcKind:e.tagName==='IMG'?((e.getAttribute('src')||'').startsWith('blob:')?'blob':(e.getAttribute('src')||'').startsWith('data:')?'data':'other'):'',width:Math.round(e.getBoundingClientRect().width),height:Math.round(e.getBoundingClientRect().height)}));
   return {status:'ok',...imageGate(scope,gateTab),composer:!!scope,composerImages:count(scope,'img'),composerButtons:count(scope,'button'),composerProgress:count(scope,'progress,[role=progressbar]'),composerBusy:count(scope,'[aria-busy=true]'),previewCandidates:summary,fileInputs:inputs.length,inputs:inputs.slice(0,12).map(e=>({visible:visible(e),disabled:e.disabled,multiple:e.multiple,accept:safeAccept(e.accept),selected:e.files?e.files.length:0,form:!!e.closest('form')})),attachControls:controls.length,controls:controls.slice(0,12).map(e=>({tag:e.tagName,disabled:!!e.disabled||e.getAttribute('aria-disabled')==='true',form:!!e.closest('form')})),progress:[...document.querySelectorAll('progress,[role=progressbar]')].filter(visible).length,busy:[...document.querySelectorAll('[aria-busy=true]')].filter(visible).length};
  """+"})()";
 }
}
