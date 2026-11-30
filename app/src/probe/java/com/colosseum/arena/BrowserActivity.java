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
 private Button relayToggle;
 private final String[] lastInspection={"","",""};
 private final ArrayList<ArrayList<String>> inspectionStates=new ArrayList<>();
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);
  getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
  CookieManager.getInstance().setAcceptCookie(true);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.rgb(22,25,32));
  root.addView(label("COLOSSEUM / BROWSER",20));
  LinearLayout arenaRow=new LinearLayout(this);button(arenaRow,"ARENA / 統合チャット",()->{CookieManager.getInstance().flush();startActivityForResult(new Intent(this,ArenaActivity.class),101);});root.addView(arenaRow);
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
  LinearLayout controlRow=new LinearLayout(this);relayToggle=button(controlRow,"中継 ON",()->toggleRelay());button(controlRow,"STOP",()->stopRelay("手動停止"));button(controlRow,"中継ログ",()->showRelayLog());button(controlRow,"コピー中継",()->clipboardRelay());root.addView(controlRow);
  frame=new FrameLayout(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  report=label("",12);root.addView(report);
  LinearLayout bottom=new LinearLayout(this);
  button(bottom,"判定記録",()->mark());button(bottom,"全判定",()->summary());button(bottom,"初期化",()->reset());
  root.addView(bottom);setContentView(root);select(0);
 }
 private TextView label(String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(12,5,12,5);return t;}
 private Button button(LinearLayout row,String text,Runnable fn){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(12);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{if(!clearing)fn.run();});return b;}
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
   @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){note(tab,v,"読込中");}
   @Override public void onPageFinished(WebView v,String url){if(!states[tab].startsWith("エラー")&&!states[tab].startsWith("TLS"))note(tab,v,"表示完了（手動判定）");CookieManager.getInstance().flush();}
   @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError e){if(req.isForMainFrame())note(tab,v,"エラー "+e.getErrorCode());}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest req,WebResourceResponse res){if(req.isForMainFrame())note(tab,v,"エラー HTTP "+res.getStatusCode());}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();note(tab,v,"TLSエラー: 中止");}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){detach(v);tabs.get(tab).remove(v);v.destroy();states[tab]="描画プロセス終了";if(tab==selected&&!clearing){frame.post(()->{if(!isFinishing()&&!isDestroyed())select(tab);});}return true;}
  });
  w.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,android.os.Message result){
    if(!gesture||!top(tab,v)||tabs.get(tab).size()>=4)return false;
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
  if(!clearing&&selected<2&&frame!=null&&!tabs.get(selected).isEmpty()){
   mode.getMenu().add("AIへ中継").setOnMenuItemClickListener(item->{requestRelay(true);return true;});
  }
 }
 private void clipboardRelay(){
  if(relaying||clearing||inspecting||selected>1||!relayGuard.enabled())return;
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
  dest.evaluateJavascript(RelayScripts.write(to,body,send),value->{
   if(isFinishing()||isDestroyed()||!relayGuard.valid(ticket))return;
   disarmRelayTimeout();
   JSONObject result=relayResult(value);String state=result.optString("status","no_result");
   boolean released=relayGuard.releaseBeforeMutation(ticket,key,state);
   String counts=result.has("count")?" / candidates="+result.optInt("count")+" scopes="+result.optInt("scopes",-1)+" matching="+result.optInt("matching",-1):"";
   stopRelay("write "+state+" / "+body.length()+" chars"+counts+(released?" / retry_allowed":""));
   if(!top(to,dest)||!targetUrl.equals(dest.getUrl())){tell("画面が変わりました。送信状態は手動確認してください。");return;}
   if("sent_click".equals(state)||"filled".equals(state)||"manual_send".equals(state)){
    final boolean clicked="sent_click".equals(state);
    new AlertDialog.Builder(this).setTitle(clicked?"送信操作を実行（未確認）":"入力済み（未送信）")
     .setMessage(clicked?"相手画面で送信を確認してください。":"内容を確認して画面から手動送信してください。")
     .setNegativeButton("閉じる",null)
     .setPositiveButton("操作履歴を記録",(d,i)->recordRelay(from,body,clicked?"送信操作・配送未確認":"入力済み・未送信")).show();
   }else if("draft_exists".equals(state))tell("入力途中の文章を保護しました。");
   else tell("中継失敗: "+state+(released?" / 手動再試行可能":" / 自動再試行なし。"));
  });
  },250);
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
 private void closePopup(int tab,WebView v){ArrayList<WebView> s=tabs.get(tab);if(s.size()<=1||s.get(0)==v||!s.remove(v))return;detach(v);v.destroy();if(tab==selected)attach();}
 private void select(int n){if(clearing)return;selected=n;if(tabs.get(n).isEmpty()){WebView w=create(n);tabs.get(n).add(w);w.loadUrl(HOMES[n]);}attach();}
 private void attach(){frame.removeAllViews();WebView w=current();detach(w);frame.addView(w,new FrameLayout.LayoutParams(-1,-1));refresh();}
 private void refresh(){if(tabs.get(selected).isEmpty())return;for(int i=0;i<3;i++)buttons[i].setEnabled(i!=selected);String url=current().getUrl();String host=url==null?"未読込":Uri.parse(url).getHost();status.setText(NAMES[selected]+" | "+host+" | "+states[selected]);report.setText("手動判定: "+results[selected]);}
 private void back(){WebView w=current();if(w.canGoBack())w.goBack();else if(tabs.get(selected).size()>1)closePopup(selected,w);}
 @Override public void onBackPressed(){if(clearing)return;if(current().canGoBack()||tabs.get(selected).size()>1)back();else super.onBackPressed();}
 private void external(){new AlertDialog.Builder(this).setMessage("外部ブラウザのログイン状態はWebViewと共有されません。比較用に公式入口を開きます。").setNegativeButton("取消",null).setPositiveButton("開く",(d,i)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(HOMES[selected])));}catch(Exception e){Toast.makeText(this,"外部ブラウザを起動できません",Toast.LENGTH_SHORT).show();}}).show();}
 private void mark(){String[] choices={"未判定","表示のみ成功","ログイン成功","再起動後も維持","ログイン失敗"};final int n=selected;new AlertDialog.Builder(this).setTitle(NAMES[n]+" 手動判定").setItems(choices,(d,i)->{results[n]=choices[i];getPreferences(MODE_PRIVATE).edit().putString("result"+n,choices[i]).apply();refresh();}).show();}
 private void summary(){StringBuilder b=new StringBuilder();for(int i=0;i<3;i++)b.append(NAMES[i]).append(": ").append(results[i]).append("\n");new AlertDialog.Builder(this).setTitle("手動試験結果").setMessage(b.toString()).setPositiveButton("閉じる",null).show();}
 private void reset(){new AlertDialog.Builder(this).setMessage("全タブのCookie、Webストレージ、判定を削除します。").setNegativeButton("取消",null).setPositiveButton("初期化",(d,i)->{stopRelay("初期化");clearing=true;for(int j=0;j<3;j++){lastInspection[j]="";inspectionStates.get(j).clear();}destroyViews(true);WebStorage.getInstance().deleteAllData();CookieManager.getInstance().removeAllCookies(removed->{CookieManager.getInstance().flush();getPreferences(MODE_PRIVATE).edit().clear().apply();for(int j=0;j<3;j++){states[j]="未読込";results[j]="未判定";}clearing=false;if(!isFinishing()&&!isDestroyed())select(0);});}).show();}
 private void destroyViews(boolean clear){frame.removeAllViews();for(ArrayList<WebView> s:tabs){for(WebView w:s){w.stopLoading();if(clear){w.clearCache(true);w.clearHistory();w.clearFormData();}w.destroy();}s.clear();}}
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==101&&result==RESULT_OK&&data!=null){int tab=data.getIntExtra("tab",-1);if(tab>=0&&tab<2)select(tab);}
 }
 @Override protected void onPause(){super.onPause();if(relaying)stopRelay("画面離脱");CookieManager.getInstance().flush();}
 @Override protected void onDestroy(){stopRelay("終了");destroyViews(false);super.onDestroy();}
}
