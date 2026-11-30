package com.colosseum.arena;
import android.app.*;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.ArrayList;
import org.json.*;

public final class BrowserActivity extends Activity {
 private static final String[] NAMES={"ChatGPT","Muse","Gemini"};
 private static final String[] HOMES={"https://chatgpt.com/","https://muse.ai/","https://gemini.google.com/"};
 private final ArrayList<ArrayList<WebView>> tabs=new ArrayList<>();
 private final String[] states={"未読込","未読込","未読込"}, results={"未判定","未判定","未判定"};
 private final Button[] buttons=new Button[3];
 private FrameLayout frame;
 private TextView status, report;
 private int selected=0;
 private boolean clearing=false, relaying=false, inspecting=false;
 private final RelayGuard relayGuard=new RelayGuard();
 private final ArrayList<String> relayLog=new ArrayList<>();
 private android.app.AlertDialog relayDialog;
 private final android.os.Handler relayHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 private Runnable relayTimeout;
 private Button relayToggle, captureToggle;
 private PendingDraft pendingDraft;
 private LiveRelay live;
 private Button autoStart;
 private TextView autoStatus;
 private FrameLayout shell;
 private LinearLayout arenaPanel,arenaMessages;
 private ScrollView arenaScroll;
 private TextView arenaState;
 private EditText arenaDraft;
 private Spinner arenaTarget;
 private Button arenaPause,arenaStart,arenaSend;
 private boolean arenaOpen=false;
 private String lastAutoOutcome="停止中";
 private String arenaRenderedKey="";
 private final String[] restored={"","",""};
 private static final class PendingDraft {
  final int from,to; final WebView dest; final String url,body,key;
  PendingDraft(int from,int to,WebView dest,String url,String body,String key){this.from=from;this.to=to;this.dest=dest;this.url=url;this.body=body;this.key=key;}
 }
 private final String[] lastInspection={"","",""};
 private final ArrayList<ArrayList<String>> inspectionStates=new ArrayList<>();
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);
  CaptureSettings.apply(this);
  CookieManager.getInstance().setAcceptCookie(true);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.rgb(22,25,32));
  root.addView(label("COLOSSEUM / BROWSER",20));
  LinearLayout arenaRow=new LinearLayout(this);button(arenaRow,"ARENA / 三者チャット",()->showArena(true));root.addView(arenaRow);
  LinearLayout row=new LinearLayout(this);
  for(int i=0;i<3;i++){
   final int n=i;tabs.add(new ArrayList<>());inspectionStates.add(new ArrayList<>());
   buttons[i]=button(row,NAMES[i],()->select(n));
   results[i]=getPreferences(MODE_PRIVATE).getString("result"+i,"未判定");
  }
  root.addView(row);status=label("",12);root.addView(status);
  LinearLayout nav=new LinearLayout(this);
  button(nav,"戻る",()->back());button(nav,"再読込",()->current().reload());
  button(nav,"ホーム",()->current().loadUrl(HOMES[selected]));button(nav,"外部",()->external());
  root.addView(nav);
  LinearLayout relayRow=new LinearLayout(this);button(relayRow,"発言を承認中継",()->requestRelay(false));button(relayRow,"DOM解析",()->inspectDom());button(relayRow,"状態記録",()->quickInspection());root.addView(relayRow);
  LinearLayout controlRow=new LinearLayout(this);relayToggle=button(controlRow,"中継 ON",()->toggleRelay());button(controlRow,"STOP",()->{stopLive("手動停止");stopRelay("手動停止");});button(controlRow,"中継ログ",()->showRelayLog());button(controlRow,"コピー中継",()->clipboardRelay());root.addView(controlRow);
  LinearLayout options=new LinearLayout(this);captureToggle=button(options,CaptureSettings.allowed(this)?"撮影許可 ON":"撮影許可 OFF",()->toggleCapture());button(options,"未送信を確認",()->resumePending());root.addView(options);
  LinearLayout autoRow=new LinearLayout(this);autoStart=button(autoRow,"AUTO START / 3往復",()->startLive());button(autoRow,"AUTO STOP",()->stopLive("手動停止"));root.addView(autoRow);
  autoStatus=label("AUTO: 停止中",12);root.addView(autoStatus);
  frame=new FrameLayout(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  report=label("",12);root.addView(report);
  LinearLayout bottom=new LinearLayout(this);
  button(bottom,"判定記録",()->mark());button(bottom,"全判定",()->summary());button(bottom,"初期化",()->reset());
  root.addView(bottom);
  shell=new FrameLayout(this);shell.addView(root,new FrameLayout.LayoutParams(-1,-1));buildArena();setContentView(shell);
  for(int i=0;i<3;i++){restored[i]=ThreadLocation.safe(i,getPreferences(MODE_PRIVATE).getString("thread"+i,""));if(!restored[i].isEmpty())ensureTab(i);}
  select(Math.max(0,Math.min(2,getPreferences(MODE_PRIVATE).getInt("selected",0))));
  showArena(getPreferences(MODE_PRIVATE).getBoolean("arena_open",false));
 }
 private TextView label(String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(12,5,12,5);return t;}
 private Button button(LinearLayout row,String text,Runnable fn){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(12);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{if(!clearing&&(live==null||text.equals("AUTO STOP")||text.equals("STOP")||text.equals("中継ログ")||text.equals("ARENA / 三者チャット")))fn.run();});return b;}
 private WebView current(){ArrayList<WebView> s=tabs.get(selected);return s.get(s.size()-1);}
 private boolean top(int tab,WebView w){ArrayList<WebView> s=tabs.get(tab);return !s.isEmpty()&&s.get(s.size()-1)==w;}
 private boolean https(String url){return url!=null&&"https".equalsIgnoreCase(Uri.parse(url).getScheme())&&Uri.parse(url).getHost()!=null;}
 private void note(int tab,WebView w,String text){if(top(tab,w)){states[tab]=text;if(tab==selected)refresh();}}
 private WebView create(int tab){
  WebView w=new WebView(this);WebSettings s=w.getSettings();
  s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSafeBrowsingEnabled(true);s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);
  CookieManager.getInstance().setAcceptThirdPartyCookies(w,false);
  w.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){if(https(req.getUrl().toString()))return false;if(req.isForMainFrame())note(tab,v,"HTTPS以外の遷移を停止");return true;}
   @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){if(live!=null&&tab<2)stopLive("ページ遷移");note(tab,v,"読込中");}
   @Override public void onPageFinished(WebView v,String url){rememberThread(tab,v,url);if(!states[tab].startsWith("エラー")&&!states[tab].startsWith("TLS"))note(tab,v,"表示完了（手動判定）");CookieManager.getInstance().flush();}
   @Override public void doUpdateVisitedHistory(WebView v,String url,boolean reload){rememberThread(tab,v,url);}
   @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError e){if(req.isForMainFrame())note(tab,v,"エラー "+e.getErrorCode());}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest req,WebResourceResponse res){if(req.isForMainFrame())note(tab,v,"エラー HTTP "+res.getStatusCode());}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();note(tab,v,"TLSエラー: 中止");}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(live!=null&&tab<2)stopLive("WebView終了");detach(v);tabs.get(tab).remove(v);v.destroy();states[tab]="描画プロセス終了";if(tab==selected&&!clearing){frame.post(()->{if(!isFinishing()&&!isDestroyed())select(tab);});}return true;}
  });
  w.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,android.os.Message result){
    if(live!=null||!gesture||!top(tab,v)||tabs.get(tab).size()>=4)return false;
    WebView popup=create(tab);tabs.get(tab).add(popup);if(tab==selected)attach();
    WebView.WebViewTransport transport=(WebView.WebViewTransport)result.obj;transport.setWebView(popup);result.sendToTarget();return true;
   }
   @Override public void onCloseWindow(WebView v){closePopup(tab,v);}
   @Override public void onPermissionRequest(PermissionRequest req){req.deny();}
   @Override public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback cb){cb.invoke(o,false,false);}
  });
  return w;
 }
 
 private void inspectDom(){
  if(clearing||relaying||inspecting||tabs.get(selected).isEmpty())return;
  final int tab=selected;final WebView w=current();final String url=w.getUrl();
  if(!https(url)){tell("HTTPSページを開いてください");return;}
  new AlertDialog.Builder(this).setTitle(NAMES[tab]+" / DOM解析")
   .setMessage("本文付きは画面内のテスト文章を含みます。状態記録は構造のみを保存し、後から比較できます。保存はアプリ実行中のメモリのみです。")
   .setNegativeButton("取消",null)
   .setNeutralButton("構造のみ",(d,i)->runInspection(tab,w,url,false,false))
   .setPositiveButton("本文付き",(d,i)->runInspection(tab,w,url,true,false)).show();
 }
 private void quickInspection(){
  if(clearing||relaying||inspecting||tabs.get(selected).isEmpty())return;
  WebView w=current();String url=w.getUrl();
  if(!https(url)){tell("HTTPSページを開いてください");return;}
  runInspection(selected,w,url,false,true);
 }
 private void runInspection(int tab,WebView w,String url,boolean includeText,boolean quick){
  if(clearing||relaying||inspecting||selected!=tab||!top(tab,w)||!url.equals(w.getUrl())){tell("ページが変わったため中止");return;}
  inspecting=true;
  final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
  final boolean[] finished={false};
  final Runnable timeout=()->{if(!finished[0]){finished[0]=true;inspecting=false;tell("DOM解析タイムアウト");}};
  h.postDelayed(timeout,12000);
  w.evaluateJavascript(DomInspector.script(includeText),value->{
   if(finished[0])return;finished[0]=true;h.removeCallbacks(timeout);inspecting=false;
   if(isFinishing()||isDestroyed()||clearing||selected!=tab||!top(tab,w)||!url.equals(w.getUrl()))return;
   JSONObject r=relayResult(value);
   if(!"ok".equals(r.optString("status"))){tell("DOM解析失敗: "+r.optString("status","no_result"));return;}
   String stamp=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.JAPAN).format(new java.util.Date());
   ArrayList<String> history=inspectionStates.get(tab);
   history.add(stamp+" / "+(quick?"QUICK":includeText?"TEXT":"STRUCTURE")+" / "+r.optString("summary"));
   while(history.size()>6)history.remove(0);
   if(quick){tell(NAMES[tab]+" 状態記録 "+history.size()+"/6");return;}
   String reportText="COLOSSEUM DOM INSPECTOR v0.7 / "+NAMES[tab]+"\n"+r.optString("report");
   lastInspection[tab]=reportText;
   showInspection(tab);
  });
 }
 private String inspectionReport(int tab){
  StringBuilder b=new StringBuilder(lastInspection[tab]);
  b.append("\n\n[manual state snapshots / ").append(NAMES[tab]).append("]\n");
  for(String s:inspectionStates.get(tab))b.append(s).append("\n");
  return b.toString();
 }
 private void copyInspection(String s){
  android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  cm.setPrimaryClip(android.content.ClipData.newPlainText("COLOSSEUM DOM report",s));
  tell("コピーしました。共有前に内容を確認してください。");
 }
 private void showInspection(int tab){
  final String reportText=inspectionReport(tab);
  ScrollView sc=new ScrollView(this);TextView tx=new TextView(this);tx.setText(reportText);tx.setTextSize(12);
  tx.setTypeface(android.graphics.Typeface.MONOSPACE);tx.setTextIsSelectable(true);tx.setPadding(14,12,14,12);sc.addView(tx);
  new AlertDialog.Builder(this).setTitle(NAMES[tab]+" / DOM構造")
   .setView(sc).setPositiveButton("閉じる",null)
   .setNeutralButton("今回をコピー",(d,i)->copyInspection(reportText))
   .setNegativeButton("両AIをコピー",(d,i)->{
    StringBuilder combined=new StringBuilder();
    for(int j=0;j<2;j++)if(!lastInspection[j].isEmpty()||!inspectionStates.get(j).isEmpty())combined.append(inspectionReport(j)).append("\n\n");
    if(combined.length()==0)tell("解析結果がありません");else copyInspection(combined.toString());
   }).show();
 }
 private boolean relayOrigin(int tab,String url){
  if(tab<0||tab>1||url==null)return false;
  Uri u=Uri.parse(url);String h=u.getHost();if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getPort()!=-1&&u.getPort()!=443)return false;
  h=h.toLowerCase(java.util.Locale.ROOT);return tab==0?h.equals("chatgpt.com")||h.equals("www.chatgpt.com"):h.equals("muse.ai")||h.endsWith(".muse.ai");
 }
 @Override public void onActionModeStarted(ActionMode mode){
  super.onActionModeStarted(mode);
  if(live==null&&!arenaOpen&&!clearing&&selected<2&&frame!=null&&!tabs.get(selected).isEmpty()){
   mode.getMenu().add("AIへ中継").setOnMenuItemClickListener(item->{requestRelay(true);return true;});
  }
 }
 private void toggleCapture(){
  if(CaptureSettings.allowed(this)){CaptureSettings.set(this,false);captureToggle.setText("撮影許可 OFF");return;}
  new AlertDialog.Builder(this).setTitle("画面撮影を許可")
   .setMessage("会話やログイン画面がスクリーンショット・画面録画に含まれる可能性があります。共有前に確認してください。")
   .setNegativeButton("取消",null).setPositiveButton("許可",(d,i)->{CaptureSettings.set(this,true);captureToggle.setText("撮影許可 ON");}).show();
 }
 private void resumePending(){
  if(relaying||clearing||inspecting||!relayGuard.enabled())return;
  final PendingDraft p=pendingDraft;
  if(p==null){tell("確認できる未送信の中継はありません");return;}
  if(!top(p.to,p.dest)||!p.url.equals(p.dest.getUrl())){pendingDraft=null;tell("宛先が変わったため未送信情報を破棄");return;}
  new AlertDialog.Builder(this).setTitle("未送信の文章を確認")
   .setMessage("宛先: "+NAMES[p.to]+"\n"+p.body+"\n\n入力欄の内容が一致するときだけ、改めて1件の送信を試みます。既に手動送信した場合は破棄してください。")
   .setNeutralButton("破棄",(d,i)->{if(pendingDraft==p)pendingDraft=null;logRelay("pending discarded");})
   .setNegativeButton("取消",null)
   .setPositiveButton("送信を承認",(d,i)->{
    if(pendingDraft!=p||!top(p.to,p.dest)||!p.url.equals(p.dest.getUrl()))return;
    long ticket=relayGuard.start();if(ticket<0)return;relaying=true;select(p.to);armRelayTimeout(ticket,"send");
    relayHandler.postDelayed(()->checkPrepared(ticket,p,0),250);
   }).show();
 }
 private void clipboardRelay(){
  if(live!=null||relaying||clearing||inspecting||selected>1||!relayGuard.enabled())return;
  if(pendingDraft!=null){tell("未送信の中継があります。「未送信を確認」で処理してください。");return;}
  final int from=selected,to=1-from;final WebView src=current();
  if(tabs.get(to).isEmpty()||!relayOrigin(from,src.getUrl())){tell("両方のAI画面を開いてください");return;}
  final WebView dest=tabs.get(to).get(tabs.get(to).size()-1);
  if(!relayOrigin(to,dest.getUrl())){tell("宛先の公式画面を開いてください");return;}
  android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  android.content.ClipData data=cm.getPrimaryClip();
  CharSequence c=data==null||data.getItemCount()==0?null:data.getItemAt(0).getText();
  if(c==null||c.toString().trim().isEmpty()||c.length()>16000){tell("コピー済みの文章がありません（16000文字以内）");return;}
  String body=c.toString().trim(),source=src.getUrl(),target=dest.getUrl();
  long ticket=relayGuard.start();if(ticket<0)return;relaying=true;
  String key=RelayGuard.fingerprint(source,target,"",body);
  if(relayGuard.seen(key)){stopRelay("duplicate");tell("重複中継を停止");return;}
  showRelayPreview(ticket,from,to,src,dest,source,target,body,key,"手動コピー");
 }
 private void logRelay(String msg){
  relayLog.add(new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.JAPAN).format(new java.util.Date())+" / "+msg);
  while(relayLog.size()>80)relayLog.remove(0);
 }
 private void showRelayLog(){
  String text=relayLog.isEmpty()?"記録なし":String.join("\n",relayLog);
  new AlertDialog.Builder(this).setTitle("中継ログ（本文なし）").setMessage(text)
   .setNegativeButton("閉じる",null).setPositiveButton("コピー",(d,i)->copyInspection(text)).show();
 }
 private void toggleRelay(){
  boolean on=!relayGuard.enabled();stopRelay("中継 "+(on?"ON":"OFF"));relayGuard.setEnabled(on);
  relayToggle.setText(on?"中継 ON":"中継 OFF");
 }
 private void stopRelay(String why){
  relayGuard.stop();relaying=false;
  if(relayTimeout!=null){relayHandler.removeCallbacks(relayTimeout);relayTimeout=null;}
  if(relayDialog!=null){relayDialog.dismiss();relayDialog=null;}
  logRelay(why);
 }
 private void armRelayTimeout(long ticket,String stage){
  if(relayTimeout!=null)relayHandler.removeCallbacks(relayTimeout);
  relayTimeout=()->{if(relayGuard.valid(ticket)){stopRelay(stage+" timeout");tell("中継タイムアウト。送信結果は画面で確認。自動再試行なし。");}};
  relayHandler.postDelayed(relayTimeout,12000);
 }
 private void disarmRelayTimeout(){if(relayTimeout!=null){relayHandler.removeCallbacks(relayTimeout);relayTimeout=null;}}
 private void requestRelay(boolean selectedOnly){
  if(relaying||clearing||inspecting||selected>1||!relayGuard.enabled())return;
  if(pendingDraft!=null){tell("未送信の中継があります。「未送信を確認」で処理してください。");return;}
  final int from=selected,to=1-from;final WebView src=current();
  if(!relayOrigin(from,src.getUrl())){tell("公式チャット画面で使用してください");return;}
  if(tabs.get(to).isEmpty()||!relayOrigin(to,tabs.get(to).get(tabs.get(to).size()-1).getUrl())){
   tell("先に両方のAIでチャット画面を開いてください");return;
  }
  final WebView dest=tabs.get(to).get(tabs.get(to).size()-1);final String sourceUrl=src.getUrl(),targetUrl=dest.getUrl();
  final long ticket=relayGuard.start();if(ticket<0)return;relaying=true;
  logRelay(NAMES[from]+" -> "+NAMES[to]+" / 読込開始");armRelayTimeout(ticket,"read");
  src.evaluateJavascript(RelayScripts.read(from,selectedOnly),value->{
   if(isFinishing()||isDestroyed()||!relayGuard.valid(ticket))return;
   disarmRelayTimeout();
   if(clearing||selected!=from||!top(from,src)||!sourceUrl.equals(src.getUrl())||!relayOrigin(from,src.getUrl())){stopRelay("source changed");return;}
   JSONObject result=relayResult(value);String body=result.optString("text");
   if(!"ok".equals(result.optString("status"))||body.trim().isEmpty()||body.length()>16000){
    stopRelay("read "+result.optString("status","no_result"));tell("取得失敗: "+result.optString("status","no_result")+" / 手動コピーから中継できます。");return;
   }
   String key=RelayGuard.fingerprint(sourceUrl,targetUrl,result.optString("id"),body);
   if(relayGuard.seen(key)){stopRelay("duplicate");tell("今回の発言はすでに中継操作済みです。");return;}
   showRelayPreview(ticket,from,to,src,dest,sourceUrl,targetUrl,body,key,result.optString("kind"));
  });
 }
 private void showRelayPreview(long ticket,int from,int to,WebView src,WebView dest,String sourceUrl,String targetUrl,String body,String key,String kind){
   ScrollView preview=new ScrollView(this);TextView content=new TextView(this);content.setText(body);content.setTextSize(16);content.setPadding(12,12,12,12);content.setTextIsSelectable(true);preview.addView(content);
   relayDialog=new AlertDialog.Builder(this).setTitle(NAMES[from]+" → "+NAMES[to]+" / 最新か内容を確認")
    .setMessage("候補の種類: "+kind+" / "+body.length()+"文字。生成完了・宛先を確認してから1件だけ承認してください。")
    .setView(preview).setNegativeButton("取消",(d,i)->stopRelay("取消"))
    .setPositiveButton("承認して送信",(d,i)->deliverIfSame(ticket,from,to,src,dest,sourceUrl,targetUrl,body,key,true))
    .setNeutralButton("入力のみ",(d,i)->deliverIfSame(ticket,from,to,src,dest,sourceUrl,targetUrl,body,key,false))
    .setOnCancelListener(d->stopRelay("取消")).create();relayDialog.show();
 }
 private JSONObject relayResult(String value){
  try {Object o=new JSONTokener(value==null?"null":value).nextValue();if(o instanceof JSONObject)return (JSONObject)o;if(o instanceof String)return new JSONObject((String)o);}catch(Exception ignored){}
  return new JSONObject();
 }
 private void deliverIfSame(long ticket,int from,int to,WebView src,WebView dest,String sourceUrl,String targetUrl,String body,String key,boolean send){
  relayDialog=null;
  if(!relayGuard.valid(ticket)||clearing||!top(from,src)||!top(to,dest)||!sourceUrl.equals(src.getUrl())||!targetUrl.equals(dest.getUrl())||!relayOrigin(from,src.getUrl())||!relayOrigin(to,dest.getUrl())){stopRelay("target/source changed");tell("会話が変わったため中止");return;}
  if(!relayGuard.reserve(key)){stopRelay("duplicate");tell("重複中継を停止");return;}
  select(to);armRelayTimeout(ticket,"write");
  relayHandler.postDelayed(()->{
  if(!relayGuard.valid(ticket))return;
  if(clearing||selected!=to||!top(to,dest)||!targetUrl.equals(dest.getUrl())){relayGuard.releaseBeforeMutation(ticket,key,"origin");stopRelay("target changed before write");return;}
  dest.evaluateJavascript(RelayScripts.write(to,body,false),value->{
   if(isFinishing()||isDestroyed()||!relayGuard.valid(ticket))return;
   disarmRelayTimeout();
   JSONObject result=relayResult(value);String state=result.optString("status","no_result");
   boolean released=relayGuard.releaseBeforeMutation(ticket,key,state);
   logRelay("fill "+state+" / "+body.length()+" chars"+relayCounts(result)+(released?" / retry_allowed":""));
   if(!sameTarget(to,dest,targetUrl)){stopRelay("target changed after fill");tell("画面が変わりました。入力状態を確認してください。");return;}
   if("filled".equals(state)||"verify_pending".equals(state)){
    final PendingDraft p=new PendingDraft(from,to,dest,targetUrl,body,key);
    pendingDraft=p;
    if(send){armRelayTimeout(ticket,"send");relayHandler.postDelayed(()->checkPrepared(ticket,p,0),350);}
    else finishPending(p,"入力のみ");
   }else{
    stopRelay("fill ended "+state);
    tell("中継失敗: "+state+(released?" / 手動再試行可能":" / 画面を確認"));
   }
  });
  },250);
 }
 private boolean sameTarget(int tab,WebView dest,String url){
  return !clearing&&!isFinishing()&&!isDestroyed()&&selected==tab&&top(tab,dest)&&url.equals(dest.getUrl())&&relayOrigin(tab,dest.getUrl());
 }
 private String relayCounts(JSONObject r){
  String counts=r.has("count")?" / candidates="+r.optInt("count")+" enabled="+r.optInt("enabled",-1)+" scopes="+r.optInt("scopes",-1)+" matching="+r.optInt("matching",-1):"";
  if(r.has("expected"))counts+=" / match="+r.optString("match")+" chars="+r.optInt("expected")+":"+r.optInt("actual")+":"+r.optInt("structural")+" lines="+r.optInt("expectedLines")+":"+r.optInt("actualLines")+":"+r.optInt("structuralLines")+" diffAt="+r.optInt("diffAt");
  if(r.has("reason"))counts+=" / reason="+r.optString("reason");
  return counts;
 }
 private void checkPrepared(long ticket,PendingDraft p,int attempt){
  if(!relayGuard.valid(ticket))return;
  if(pendingDraft!=p||!sameTarget(p.to,p.dest,p.url)){stopRelay("target changed before send");return;}
  p.dest.evaluateJavascript(RelayScripts.sendPrepared(p.to,p.body,false),value->{
   if(!relayGuard.valid(ticket)||isFinishing()||isDestroyed())return;
   if(pendingDraft!=p||!sameTarget(p.to,p.dest,p.url)){stopRelay("target changed during check");return;}
   JSONObject result=relayResult(value);String state=result.optString("status","no_result");
   logRelay("send check "+(attempt+1)+" / "+state+relayCounts(result));
   if(("send_wait".equals(state)||("draft_changed".equals(state)&&attempt<2))&&attempt<7){
    relayHandler.postDelayed(()->checkPrepared(ticket,p,attempt+1),300);
   }else if("send_ready".equals(state)){
    // Clear resumable state before dispatch: after a possible click, never retry.
    pendingDraft=null;
    p.dest.evaluateJavascript(RelayScripts.sendPrepared(p.to,p.body,true),clicked->{
     if(!relayGuard.valid(ticket)||isFinishing()||isDestroyed())return;
     JSONObject sent=relayResult(clicked);String status=sent.optString("status","no_result");
     logRelay("send "+status+relayCounts(sent));
     if("sent_click".equals(status)){
      stopRelay("送信操作完了（未確認）");
      if(sameTarget(p.to,p.dest,p.url))showRelayOutcome(p,true);
      else tell("送信操作実行。宛先画面で結果を確認してください。");
     }else if("send_wait".equals(status)||"send_ambiguous".equals(status)||"draft_changed".equals(status)||"composer_missing".equals(status)||"composer_ambiguous".equals(status)||"generating".equals(status)||"origin".equals(status)){
      pendingDraft=p;finishPending(p,status);
     }else{stopRelay("送信状態不明");tell("送信結果不明。手動確認してください。再送しません。");}
    });
   }else{
    finishPending(p,state);
   }
  });
 }
 private void finishPending(PendingDraft p,String reason){
  stopRelay("未送信 / "+reason);
  if(sameTarget(p.to,p.dest,p.url))showRelayOutcome(p,false);
  else tell("未送信。宛先を確認してください。");
 }
 private void showRelayOutcome(PendingDraft p,boolean clicked){
  new AlertDialog.Builder(this).setTitle(clicked?"送信操作を実行（未確認）":"入力済み・未送信")
   .setMessage(clicked?"宛先で送信結果を確認してください。":"画面で手動送信するか、「未送信を確認」から再承認できます。手動送信後は未送信情報を破棄してください。")
   .setNegativeButton("閉じる",null)
   .setPositiveButton("履歴を記録",(d,i)->recordRelay(p.from,p.body,clicked?"送信操作・配送未確認":"入力済み・未送信")).show();
 }


 private String displayName(int tab){return tab==0?"ChatGPT":"モガドール";}
 private void rememberThread(int tab,WebView v,String url){
  if(clearing||tabs.get(tab).isEmpty()||tabs.get(tab).get(0)!=v)return;
  String safe=ThreadLocation.safe(tab,url);
  if(!safe.isEmpty()&&!safe.equals(restored[tab])){
   restored[tab]=safe;getPreferences(MODE_PRIVATE).edit().putString("thread"+tab,safe).apply();
  }
  refreshArena();
 }
 private String pairKey(){
  String[] key={"",""};
  for(int i=0;i<2;i++){
   if(tabs.get(i).isEmpty())return "";
   WebView v=tabs.get(i).get(tabs.get(i).size()-1);
   String url=v.getUrl();
   String actual=url==null?restored[i]:url;
   key[i]=ThreadLocation.safe(i,actual);
   if(key[i].isEmpty()&&ThreadLocation.liveOnly(i,actual))key[i]=actual;
   if(key[i].isEmpty())return "";
  }
  return RelayGuard.fingerprint(key[0],key[1],"arena","pair");
 }
 private String activePair(){return live==null?pairKey():live.pair;}
 private JSONArray history(String key){
  if(key.isEmpty())return new JSONArray();
  try{return new JSONArray(getSharedPreferences("live_arena",MODE_PRIVATE).getString(key,"[]"));}catch(JSONException e){return new JSONArray();}
 }
 private void appendHistory(String key,String author,String body,String mode,String id){
  if(key.isEmpty())return;
  JSONArray a=history(key);
  for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item!=null&&id.equals(item.optString("id")))return;}
  try{
   a.put(new JSONObject().put("author",author).put("body",body).put("mode",mode).put("id",id).put("time",System.currentTimeMillis()));
   while(a.length()>200)a.remove(0);
   getSharedPreferences("live_arena",MODE_PRIVATE).edit().putString(key,a.toString()).apply();
   if(arenaOpen&&key.equals(activePair()))renderArena(true);
  }catch(JSONException e){tell("履歴保存失敗");}
 }
 private void buildArena(){
  arenaPanel=new LinearLayout(this);arenaPanel.setOrientation(1);arenaPanel.setBackgroundColor(Color.rgb(21,23,30));arenaPanel.setClickable(true);
  arenaPanel.setPadding(10,8,10,8);
  arenaPanel.addView(label("COLOSSEUM / ARENA",20));
  LinearLayout top=new LinearLayout(this);
  arenaButton(top,"BROWSER",()->showArena(false));
  arenaButton(top,"旧履歴",()->{if(live==null)startActivityForResult(new Intent(this,ArenaActivity.class),101);else tell("停止後に開けます");});
  arenaButton(top,"ログ",()->showRelayLog());arenaPanel.addView(top);
  arenaState=label("",12);arenaPanel.addView(arenaState);
  arenaScroll=new ScrollView(this);arenaMessages=new LinearLayout(this);arenaMessages.setOrientation(1);arenaScroll.addView(arenaMessages);arenaPanel.addView(arenaScroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout controls=new LinearLayout(this);arenaStart=arenaButton(controls,"START",()->startLive());
  arenaPause=arenaButton(controls,"PAUSE",()->{if(live==null)return;live.pauseRequested=!live.pauseRequested;live.update(live.pauseRequested?"一時停止予約":"再開");if(live.atBoundary)live.advance();});
  arenaButton(controls,"STOP",()->stopLive("手動停止"));arenaPanel.addView(controls);
  arenaDraft=new EditText(this);arenaDraft.setTextColor(Color.WHITE);arenaDraft.setHintTextColor(0xffaab0bc);arenaDraft.setHint("YOUとして発言");arenaDraft.setMaxLines(4);arenaPanel.addView(arenaDraft);
  LinearLayout compose=new LinearLayout(this);arenaTarget=new Spinner(this);
  ArrayAdapter<String> targets=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"ALL","ChatGPT","モガドール"});targets.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);arenaTarget.setAdapter(targets);compose.addView(arenaTarget,new LinearLayout.LayoutParams(0,-2,1));
  arenaSend=arenaButton(compose,"発言 / 予約",()->submitHuman());arenaPanel.addView(compose);
  arenaPanel.addView(label("ALLは順番に両AIへ送信。回答の区切りで参加。最大6送信／履歴は端末内。",11));
  shell.addView(arenaPanel,new FrameLayout.LayoutParams(-1,-1));arenaPanel.setVisibility(View.GONE);
 }
 private Button arenaButton(LinearLayout row,String name,Runnable action){
  Button b=new Button(this);b.setAllCaps(false);b.setText(name);b.setTextSize(12);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{if(!clearing)action.run();});return b;
 }
 private void showArena(boolean show){
  if(arenaPanel==null)return;arenaOpen=show;arenaPanel.setVisibility(show?View.VISIBLE:View.GONE);
  getPreferences(MODE_PRIVATE).edit().putBoolean("arena_open",show).apply();
  if(show){refreshArena();renderArena(true);}
 }
 private void refreshArena(){
  if(arenaState==null)return;
  String key=activePair();
  String msg=live==null?(key.isEmpty()?"BROWSERで両AIの会話を開いてください":lastAutoOutcome+" / STARTまたは発言"):autoStatus.getText().toString();
  if(live!=null&&live.queue.pending())msg+=" / YOU予約あり";
  if(live!=null&&live.pauseRequested)msg+=" / PAUSE予約";
  if(!key.isEmpty()&&live==null){for(int i=0;i<2;i++){String u=tabs.get(i).get(tabs.get(i).size()-1).getUrl();if(u!=null&&ThreadLocation.safe(i,u).isEmpty())msg+=" / "+displayName(i)+" 復元未対応";}}
  arenaState.setText(msg);arenaStart.setEnabled(live==null&&!key.isEmpty());arenaPause.setEnabled(live!=null);
  arenaPause.setText(live!=null&&live.pauseRequested?"RESUME":"PAUSE");
  arenaSend.setEnabled(!key.isEmpty()&&(live==null||!live.queue.pending()));
  if(arenaOpen&&!key.equals(arenaRenderedKey))renderArena(true);
 }
 private void renderArena(boolean scrollEnd){
  if(arenaMessages==null)return;
  String key=activePair();arenaRenderedKey=key;arenaMessages.removeAllViews();
  JSONArray a=history(key);
  if(a.length()==0)arenaMessages.addView(label("このスレッド組の記録はまだありません。",13));
  for(int i=0;i<a.length();i++){
   JSONObject e=a.optJSONObject(i);if(e==null)continue;
   LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setBackgroundColor(0xff252936);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(3,4,3,4);arenaMessages.addView(card,lp);
   String time=new java.text.SimpleDateFormat("HH:mm",java.util.Locale.JAPAN).format(new java.util.Date(e.optLong("time")));
   TextView name=label(e.optString("author")+"  /  "+time+"  /  "+e.optString("mode"),12);
   name.setTextColor("YOU".equals(e.optString("author"))?0xffb4e6ac:0xffa8bdff);card.addView(name);
   TextView text=label(e.optString("body"),16);text.setTextIsSelectable(true);card.addView(text);
  }
  if(scrollEnd)arenaScroll.post(()->arenaScroll.fullScroll(View.FOCUS_DOWN));
 }
 private void submitHuman(){
  String body=arenaDraft.getText().toString().trim();if(body.isEmpty())return;
  if(body.length()>8000){tell("参加発言は8000文字以内");return;}
  int target=arenaTarget.getSelectedItemPosition()-1;
  if(live==null){startLive(body,target);return;}
  LiveRelay run=live;
  int remaining=6-run.sent-(run.dispatching?1:0);
  if(!run.queue.offer(body,target,remaining,1-run.who)){tell("予約済み、または残り送信回数が不足しています");return;}
  arenaDraft.setText("");run.humanClickIssued=false;run.update("YOUの発言を予約");if(run.atBoundary)run.advance();
 }

 private void startLive(){startLive(null,-1);}
 private void startLive(String human,int target){
  if(live!=null||relaying||clearing||inspecting||pendingDraft!=null||!relayGuard.enabled()){tell("中継・未送信を解消してから開始");return;}
  if(tabs.get(0).isEmpty()||tabs.get(1).isEmpty()){tell("両方の会話を開いてください");return;}
  WebView[] pages={tabs.get(0).get(tabs.get(0).size()-1),tabs.get(1).get(tabs.get(1).size()-1)};
  String[] urls={pages[0].getUrl(),pages[1].getUrl()};
  if(!relayOrigin(0,urls[0])||!relayOrigin(1,urls[1])){tell("両方の公式チャット画面を開いてください");return;}
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},711);tell("通知を許可してから再度START");return;
  }
  int from=selected<2?selected:0;
  final String pair=pairKey();if(pair.isEmpty()){tell("両方のスレッドを開いてください");return;}
  new AlertDialog.Builder(this).setTitle("三者会話 / 自動中継試験")
   .setMessage((human==null?NAMES[from]+"の最新回答から開始":"YOUの発言から参加")+"。最大6送信（人間の発言も含む）。会話本文を端末に記録し、AI間で共有します。両方の会話に回答済みの発言が必要です。利用条件上の許可は未確認です。")
   .setNegativeButton("取消",null).setPositiveButton("START",(d,i)->{
    if(live!=null||relaying||inspecting||clearing||!pair.equals(pairKey())||!top(0,pages[0])||!top(1,pages[1])||!urls[0].equals(pages[0].getUrl())||!urls[1].equals(pages[1].getUrl()))return;
    live=new LiveRelay(pages,urls,from,pair);if(human!=null){live.queue.offer(human,target,6,1-from);arenaDraft.setText("");}autoStart.setEnabled(false);attach();live.update("常駐サービス起動中");
    try{LiveRelayService.launch(this);final LiveRelay run=live;if(run!=null)run.handler.postDelayed(()->{if(run.active()&&!run.started)stopLive("常駐サービス起動タイムアウト");},12000);}catch(Exception e){stopLive("常駐サービス起動失敗");}
   }).show();
 }
 void liveServiceReady(){if(live!=null)live.begin();}
 void liveServiceStopped(){if(live!=null)stopLive("常駐サービス停止");}
 private void stopLive(String why){
  LiveRelay old=live;if(old==null)return;
  live=null;old.handler.removeCallbacksAndMessages(null);
  autoStart.setEnabled(true);autoStatus.setText("AUTO: "+why+" / "+old.sent+"/6");
  logRelay("AUTO STOP "+why+" / "+old.sent+"/6");
  lastAutoOutcome=why+" / "+old.sent+"/6";
  if(old.queue.pending()){
   if(!old.humanClickIssued&&old.pair.equals(pairKey())&&arenaDraft.length()==0){
    arenaDraft.setText(old.queue.text());arenaTarget.setSelection(old.queue.target()+1);
   }else{
    appendHistory(old.pair,"YOU",old.queue.text(),"予約終了・未送信または送信状態不明（再送前に確認）","cancel:"+System.currentTimeMillis());
   }
  }
  refreshArena();
  LiveRelayService.finish(this);
  if(!isFinishing()&&!isDestroyed()&&!tabs.get(selected).isEmpty())attach();
 }
 private final class LiveRelay {
  final WebView[] pages;final String[] urls;final int first;final String pair;
  final HumanQueue queue=new HumanQueue();
  boolean pauseRequested=false,atBoundary=false,dispatching=false,humanClickIssued=false;
  String latest="",dispatchAuthor="",humanKey=""; int humanSerial=0;
  final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
  final String[] lastId={"",""},lastUserId={"",""};final java.util.HashSet<String> seen=new java.util.HashSet<>();
  int sent=0,who;String body="",stableId="",stableText="";int stable=0,mismatch=0;
  long deadline=0;boolean started=false;
  LiveRelay(WebView[] p,String[] u,int f,String k){pages=p;urls=u;first=f;who=f;pair=k;}
  boolean active(){return live==this&&!isFinishing()&&!isDestroyed();}
  boolean valid(){
   if(!active())return false;
   for(int i=0;i<2;i++)if(!top(i,pages[i])||!urls[i].equals(pages[i].getUrl())||!relayOrigin(i,pages[i].getUrl())){stopLive("会話変更");return false;}
   return true;
  }
  void update(String msg){if(!active())return;autoStatus.setText("AUTO: "+msg+" / "+sent+"/6");logRelay("AUTO "+msg+" / "+sent+"/6");LiveRelayService.update(msg+" / "+sent+"/6");refreshArena();}
  void later(Runnable fn,long delay){handler.postDelayed(()->{if(valid())fn.run();},delay);}
  void begin(){if(started||!valid())return;started=true;handler.postDelayed(()->{if(active())stopLive("全体タイムアウト");},18*60*1000L);baseline(1-first);}
  void baseline(int tab){
   update(NAMES[tab]+" 基準確認");select(tab);
   later(()->eval(tab,RelayScripts.autoRead(tab),r->{
    if(!candidate(r)){stopLive("基準取得失敗 "+NAMES[tab]+" "+r.optString("status"));return;}
    lastId[tab]=r.optString("id");lastUserId[tab]=r.optString("userId");seen.add(tab+":"+lastId[tab]);
    if(tab!=first){baseline(first);return;}
    who=first;stableId="";stableText="";stable=0;deadline=android.os.SystemClock.elapsedRealtime()+180000L;waitReply(true);
   }),400);
  }
  boolean candidate(JSONObject r){String text=r.optString("text");return "ok".equals(r.optString("status"))&&"candidate".equals(r.optString("kind"))&&!r.optString("id").isEmpty()&&!text.trim().isEmpty()&&text.length()<=16000;}
  void eval(int tab,String js,java.util.function.Consumer<JSONObject> cb){
   if(!valid())return;
   final boolean[] done={false};
   Runnable timeout=()->{if(!done[0]&&active()){done[0]=true;stopLive("WebView応答なし");}};
   handler.postDelayed(timeout,12000);
   pages[tab].evaluateJavascript(js,v->{if(done[0]||!valid())return;done[0]=true;handler.removeCallbacks(timeout);cb.accept(relayResult(v));});
  }
  void waitReply(boolean initial){
   if(!valid())return;
   if(android.os.SystemClock.elapsedRealtime()>=deadline){stopLive("回答タイムアウト "+NAMES[who]);return;}
   eval(who,RelayScripts.autoRead(who),r->{
    String id=r.optString("id"),text=r.optString("text"),state=r.optString("status");
    boolean fresh=initial?id.equals(lastId[who]):!id.equals(lastId[who])&&!seen.contains(who+":"+id);
    if(candidate(r)&&fresh){
     // For subsequent turns require the visible preceding user text to match the sent draft.
     String prompt=r.optString("user"),userId=r.optString("userId");
     boolean samePrompt=canonical(prompt).equals(canonical(body))&&!prompt.trim().isEmpty();
     boolean staleUser=who==1&&(userId.isEmpty()||userId.equals(lastUserId[who]));
     if(!initial&&(!samePrompt||staleUser)){
      stable=0;stableId="";stableText="";mismatch++;
      logRelay("AUTO 照合待ち "+NAMES[who]+" / "+mismatch+"/5 / expected="+body.length()+" actual="+prompt.length()+" normalized="+canonical(body).length()+":"+canonical(prompt).length()+" source="+r.optString("userSource")+" bubbles="+r.optInt("userCount",-1)+" parts="+r.optInt("userParts",-1)+" staleUser="+staleUser);
      if(mismatch>=5){stopLive("直前の送信内容を確認できない "+NAMES[who]);return;}
      later(()->waitReply(initial),2000);return;
     }
     mismatch=0;
     if(id.equals(stableId)&&text.equals(stableText))stable++;else{stableId=id;stableText=text;stable=1;}
     if(stable>=3){
      lastId[who]=id;lastUserId[who]=r.optString("userId");seen.add(who+":"+id);logRelay("AUTO 回答確認 "+NAMES[who]+" / "+text.length()+" chars / "+(initial?"initial":r.optString("userSource")));
      appendHistory(pair,NAMES[who].equals("Muse")?"モガドール":NAMES[who],text,"回答確認",who+":"+id);
      latest=text;atBoundary=true;advance();return;
     }
    }else{
     stable=0;stableId="";stableText="";
     if(!java.util.Arrays.asList("ok","generating","no_reply","turn_missing","turn_not_complete","response_ambiguous","response_missing").contains(state)){stopLive("回答取得停止 "+state);return;}
    }
    later(()->waitReply(initial),2000);
   });
  }
  String canonical(String s){return s.replaceAll("[\\p{Z}\\s]+"," ").trim();}
  void advance(){
   if(!valid()||!atBoundary)return;
   if(sent>=6){stopLive("完了・6送信と最終応答確認");return;}
   if(queue.pending()){
    int to=queue.next();
    String human=queue.text();
    if(humanKey.isEmpty()){humanKey="you:"+System.currentTimeMillis()+":"+(++humanSerial);humanClickIssued=false;}
    dispatchAuthor="YOU";
    // Deliver the human prompt to each selected AI sequentially. Carry the latest other-AI answer as context.
    String context=to!=who&&!latest.isEmpty()?"["+displayName(who)+"]\n"+latest+"\n\n":"";
    body=context+"[YOU]\n"+human;
    if(body.length()>16000){stopLive("参加発言が長すぎます");return;}
    atBoundary=false;dispatching=true;fill(to);return;
   }
   if(pauseRequested){update("一時停止中・発言可能");return;}
   humanKey="";
   dispatchAuthor=displayName(who);body="["+dispatchAuthor+"]\n"+latest;
   if(body.length()>16000){stopLive("回答が長すぎます");return;}
   atBoundary=false;dispatching=true;fill(1-who);
  }
  void fill(int to){
   update(dispatchAuthor+" → "+NAMES[to]+" 入力");select(to);
   later(()->eval(to,RelayScripts.autoRead(to),before->{
    if(!candidate(before)||!lastId[to].equals(before.optString("id"))){stopLive("宛先の発言が変化 "+NAMES[to]);return;}
    eval(to,RelayScripts.write(to,body,false),r->{
     logRelay("AUTO fill "+NAMES[to]+" / "+r.optString("status")+relayCounts(r));
     if(!"filled".equals(r.optString("status"))&&!"verify_pending".equals(r.optString("status"))){stopLive("入力失敗 "+r.optString("status"));return;}
     later(()->readyToSend(to,0),350);
    });
   }),400);
  }
  void readyToSend(int to,int attempt){
   eval(to,RelayScripts.sendPrepared(to,body,false),r->{
    String state=r.optString("status");
    if("send_wait".equals(state)&&attempt<7){later(()->readyToSend(to,attempt+1),300);return;}
    if(!"send_ready".equals(state)){stopLive("未送信 "+state+relayCounts(r));return;}
    logRelay("AUTO send ready "+NAMES[to]+relayCounts(r));
    if("YOU".equals(dispatchAuthor))humanClickIssued=true;
    eval(to,RelayScripts.sendPrepared(to,body,true),clicked->{
     if(!"sent_click".equals(clicked.optString("status"))){stopLive("送信結果不明 "+clicked.optString("status"));return;}
     if("YOU".equals(dispatchAuthor)){appendHistory(pair,"YOU",queue.text(),"送信操作・"+displayName(to),humanKey+":"+to);queue.sent();if(!queue.pending()){humanKey="";humanClickIssued=false;}}
     dispatching=false;sent++;who=to;stable=0;mismatch=0;stableId="";stableText="";deadline=android.os.SystemClock.elapsedRealtime()+180000L;
     update(NAMES[to]+" 回答待ち（送信操作済み）");later(()->waitReply(false),2000);
    });
   });
  }
 }

 private void recordRelay(int from,String body,String mode){
  try{
   android.content.SharedPreferences p=getSharedPreferences("arena_v3",MODE_PRIVATE);JSONObject rooms=new JSONObject(p.getString("rooms","{}"));JSONArray a=rooms.optJSONArray("debate");if(a==null)a=new JSONArray();
   a.put(new JSONObject().put("author",from==0?"ChatGPT":"モガドール").put("body",body).put("mode",mode).put("time",System.currentTimeMillis()));
   while(a.length()>200)a.remove(0);rooms.put("debate",a);p.edit().putString("rooms",rooms.toString()).apply();
  }catch(JSONException e){tell("ARENA履歴への保存に失敗");}
 }
 private void tell(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}

 private void detach(WebView v){if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);}
 private void closePopup(int tab,WebView v){if(live!=null&&tab<2)stopLive("ウィンドウ変更");ArrayList<WebView> s=tabs.get(tab);if(s.size()<=1||s.get(0)==v||!s.remove(v))return;detach(v);v.destroy();if(tab==selected)attach();}
 private void ensureTab(int n){if(tabs.get(n).isEmpty()){WebView w=create(n);tabs.get(n).add(w);w.loadUrl(restored[n].isEmpty()?HOMES[n]:restored[n]);}}
 private void select(int n){if(clearing)return;selected=n;ensureTab(n);if(live==null)getPreferences(MODE_PRIVATE).edit().putInt("selected",n).apply();attach();refreshArena();}
 private void attach(){frame.removeAllViews();WebView w=current();detach(w);frame.addView(w,new FrameLayout.LayoutParams(-1,-1));if(live!=null){View shield=new View(this);shield.setClickable(true);shield.setContentDescription("AUTO実行中・操作停止");frame.addView(shield,new FrameLayout.LayoutParams(-1,-1));}refresh();}
 private void refresh(){if(tabs.get(selected).isEmpty())return;for(int i=0;i<3;i++)buttons[i].setEnabled(i!=selected);String url=current().getUrl();String host=url==null?"未読込":Uri.parse(url).getHost();status.setText(NAMES[selected]+" | "+host+" | "+states[selected]);report.setText("手動判定: "+results[selected]);}
 private void back(){WebView w=current();if(w.canGoBack())w.goBack();else if(tabs.get(selected).size()>1)closePopup(selected,w);}
 @Override public void onBackPressed(){if(arenaOpen){showArena(false);return;}if(live!=null){stopLive("戻る操作");return;}if(clearing)return;if(current().canGoBack()||tabs.get(selected).size()>1)back();else super.onBackPressed();}
 private void external(){new AlertDialog.Builder(this).setMessage("外部ブラウザのログイン状態はWebViewと共有されません。比較用に公式入口を開きます。").setNegativeButton("取消",null).setPositiveButton("開く",(d,i)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(HOMES[selected])));}catch(Exception e){Toast.makeText(this,"外部ブラウザを起動できません",Toast.LENGTH_SHORT).show();}}).show();}
 private void mark(){String[] choices={"未判定","表示のみ成功","ログイン成功","再起動後も維持","ログイン失敗"};final int n=selected;new AlertDialog.Builder(this).setTitle(NAMES[n]+" 手動判定").setItems(choices,(d,i)->{results[n]=choices[i];getPreferences(MODE_PRIVATE).edit().putString("result"+n,choices[i]).apply();refresh();}).show();}
 private void summary(){StringBuilder b=new StringBuilder();for(int i=0;i<3;i++)b.append(NAMES[i]).append(": ").append(results[i]).append("\n");new AlertDialog.Builder(this).setTitle("手動試験結果").setMessage(b.toString()).setPositiveButton("閉じる",null).show();}
 private void reset(){new AlertDialog.Builder(this).setMessage("全タブのCookie、Webストレージ、判定、復元先と三者チャット履歴を削除します。").setNegativeButton("取消",null).setPositiveButton("初期化",(d,i)->{stopRelay("初期化");pendingDraft=null;clearing=true;for(int j=0;j<3;j++){lastInspection[j]="";inspectionStates.get(j).clear();}destroyViews(true);WebStorage.getInstance().deleteAllData();CookieManager.getInstance().removeAllCookies(removed->{CookieManager.getInstance().flush();getPreferences(MODE_PRIVATE).edit().clear().apply();java.util.Arrays.fill(restored,"");getSharedPreferences("live_arena",MODE_PRIVATE).edit().clear().apply();arenaRenderedKey="";arenaMessages.removeAllViews();arenaDraft.setText("");for(int j=0;j<3;j++){states[j]="未読込";results[j]="未判定";}clearing=false;if(!isFinishing()&&!isDestroyed())select(0);});}).show();}
 private void destroyViews(boolean clear){frame.removeAllViews();for(ArrayList<WebView> s:tabs){for(WebView w:s){w.stopLoading();if(clear){w.clearCache(true);w.clearHistory();w.clearFormData();}w.destroy();}s.clear();}}
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==101&&result==RESULT_OK&&data!=null){int tab=data.getIntExtra("tab",-1);if(tab>=0&&tab<2)select(tab);}
 }
 @Override protected void onPause(){super.onPause();if(relaying)stopRelay("画面離脱");if(!clearing)for(int i=0;i<3;i++)if(!tabs.get(i).isEmpty()){WebView v=tabs.get(i).get(0);rememberThread(i,v,v.getUrl());}CookieManager.getInstance().flush();}
 @Override protected void onDestroy(){stopLive("Activity終了");stopRelay("終了");destroyViews(false);super.onDestroy();}
}
