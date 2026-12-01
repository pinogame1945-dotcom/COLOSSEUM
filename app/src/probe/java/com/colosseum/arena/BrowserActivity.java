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

public class BrowserActivity extends Activity {
 // Preview: two independent, user-started Activity/WebView runtimes.
 private static final BrowserActivity[] slots=new BrowserActivity[2];
 private static final String[] requestedRooms=new String[2];
 private static BrowserActivity foregroundSlot;
 private boolean initialized=false;
 private int slot(){return this instanceof SecondaryArenaActivity?1:0;}
 private BrowserActivity peer(){BrowserActivity a=slots[1-slot()];return a!=null&&!a.isDestroyed()&&!a.isFinishing()?a:null;}
 private static BrowserActivity slotForRoom(String id){if(id==null||id.isEmpty())return null;for(BrowserActivity a:slots)if(a!=null&&!a.isFinishing()&&!a.isDestroyed()&&id.equals(a.roomId))return a;return null;}
 private static int runningCount(){int n=0;for(BrowserActivity a:slots)if(a!=null&&(a.live!=null||a.bootstrap!=null))n++;return n;}
 private boolean busySlot(){return live!=null||bootstrap!=null||relaying||inspecting||clearing||pendingDraft!=null||attachments.busy()||artifactCapture.busy();}
 private void updatePeer(){BrowserActivity a=peer();if(a!=null&&a.initialized&&a.activityForeground)a.refreshArena();}
 private void stopAllSlots(){for(BrowserActivity a:slots.clone())if(a!=null&&a.initialized&&!a.isDestroyed()){if(a.bootstrap!=null)a.finishBootstrap("全ARENA STOP");a.artifactCapture.cancel("全ARENA STOP");a.cancelAttachmentTrial();a.stopLive("全ARENA STOP");a.stopRelay("全ARENA STOP");}}
 private String slotStatus(){if(bootstrap!=null)return "作成中";if(live!=null)return live.pauseRequested?"一時停止予約/中":"稼働中 "+live.progress()+" "+live.phase;if(loadingRoom)return "復元中";return "停止中";}
 String relayRoomLabel(){JSONObject room=findRoom(roomId);return room==null?"ARENA "+(slot()+1):room.optString("name","ARENA "+(slot()+1));}
 private void rememberSelectedRoom(){if(activityForeground||foregroundSlot==null)getSharedPreferences("arena_catalog",MODE_PRIVATE).edit().putString("selected",roomId).apply();}
 private void openSlot(int index,String id){
  requestedRooms[index]=id;
  Class<?> target=index==0?BrowserActivity.class:SecondaryArenaActivity.class;
  try{startActivity(new Intent(this,target).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
  catch(RuntimeException e){requestedRooms[index]=null;tell("ARENA実行枠を開けません");}
 }
 private boolean roomAvailable(JSONObject room){
  int mask=maskOf(room);String[] urls=new String[NAMES.length];for(int ai:Participants.tabs(mask))urls[ai]=room.optString(roomField(ai));
  return arenaRuns.canClaim(room.optString("key"),runThreadKeys(mask,urls));
 }
 private void openRoom(JSONObject room){
  if(!idleRoom()||clearing)return;
  String id=room.optString("id");if(id.isEmpty())return;
  if(id.equals(roomId)){showArena(true);return;}
  BrowserActivity existing=slotForRoom(id);
  if(existing!=null&&existing!=this&&existing.live!=null){openSlot(existing.slot(),id);return;}
  if(!roomAvailable(room)){tell("別ARENAと会話スレッドが重複しています");return;}
  if(existing!=null&&existing!=this){openSlot(existing.slot(),id);return;}
  BrowserActivity other=peer();
  ArenaSlotPlan.Action action=ArenaSlotPlan.choose(live!=null,other!=null&&other.busySlot(),!roomId.isEmpty());
  if(action==ArenaSlotPlan.Action.REPLACE_CURRENT){switchRoom(room);return;}
  if(action==ArenaSlotPlan.Action.OPEN_OTHER){openSlot(1-slot(),id);return;}
  tell(action==ArenaSlotPlan.Action.REGISTER_FIRST?"稼働中のARENAを先に登録してください":"2つの実行枠が使用中です。いずれかを停止してから切替");
 }
 private void handleRequestedRoom(){
  String id=requestedRooms[slot()];requestedRooms[slot()]=null;
  if(id==null||id.equals(roomId))return;
  JSONObject room=findRoom(id);if(room==null){tell("対象ARENAが見つかりません");return;}
  if(busySlot()){tell("対象の実行枠は使用中です");return;}
  BrowserActivity other=slotForRoom(id);
  if(other!=null&&other!=this){tell("別の実行枠で開いています");return;}
  if(!roomAvailable(room)){tell("会話スレッドが別ARENAで稼働中です");return;}
  switchRoom(room);
 }
 private static final String[] NAMES={"ChatGPT","Muse","Gemini","Grok","DeepSeek","Claude"};
 private static final String[] HOMES={"https://chatgpt.com/","https://muse.ai/","https://gemini.google.com/","https://grok.com/","https://chat.deepseek.com/","https://claude.ai/"};
 private final ArrayList<ArrayList<WebView>> tabs=new ArrayList<>();
 private final String[] states=new String[NAMES.length], results=new String[NAMES.length];
 private final Button[] buttons=new Button[NAMES.length];
 private FrameLayout frame;
 private TextView status, report;
 private int selected=0;
 private boolean clearing=false, relaying=false, inspecting=false;
 private View tapInspector,executionShield;
 private boolean activityForeground=false;
 private final android.os.Handler tapHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 private Runnable tapExpiry;
 private final RelayGuard relayGuard=new RelayGuard();
 private final ArrayList<String> relayLog=new ArrayList<>();
 private android.app.AlertDialog relayDialog;
 private final android.os.Handler relayHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 private Runnable relayTimeout;
 private FlightRecorder flight;
 private Button browserStop;
 private PendingDraft pendingDraft;
 private LiveRelay live; // Selected runtime; phase 1 still admits one live UI session.
 private static final ArenaRunRegistry<LiveRelay> arenaRuns=new ArenaRunRegistry<>();
 private TextView autoStatus;
 private FrameLayout shell;
 private LinearLayout arenaPanel,arenaMessages;
 private ScrollView arenaScroll;
 private TextView arenaState;
 private EditText arenaDraft;
 private TextView attachmentLabel;
 private AttachmentProbe attachments;
 private ArtifactCapture artifactCapture;
 private int attachmentSequence=-1,attachmentVerified=0,attachmentTicket=0;
 private boolean attachmentAttemptActive=false;
 private int imageReadyMask=0, directDeliveredMask=0;
 private boolean attachmentDiagnosticOpen=false;
 private DirectImageRun directImageRun;
 private boolean directBlocked=false;
 private String attachmentStage="";
 private void attachmentStage(String stage){attachmentStage=stage;if(status!=null&&!tabs.get(selected).isEmpty())refresh();}
 private final String[] attachmentBaseline={"",""};
 private final String[] lastAttachmentBaseline={"",""};
 private Spinner arenaTarget;
 private Button arenaPause,arenaStart,arenaSend;
 private boolean arenaOpen=false;
 private String lastAutoOutcome="停止中";private String shownHumanWait="";
 private static JSONArray catalog=new JSONArray();
 private static boolean catalogLoaded=false;
 private String roomId="",switchingId="";
 private TextView roomTitle;
 private boolean autoScroll=true;
 private int rounds=3,startAI=0;
 private String exportText="";
 private static final int LOG_EXPORT_REQUEST=716;
 private String pendingLogExport="";
 private Bootstrap bootstrap;
 private LinearLayout creationPanel;
 private TextView creationTitle,creationSteps,creationElapsed,creationDetail;
 private ProgressBar creationProgress;
 private RestoreProbe restoreProbe;
 private boolean restoreBlocked=false;
 private boolean loadingRoom=false;
 private final String[] wanted={"","","","","",""};
 private int roomMask=Participants.LEGACY,targetMask=0;
 private int[] members(){return Participants.tabs(roomMask);}
 private String roomField(int i){return i==0?"gpt":i==1?"muse":i==3?"grok":i==4?"deepseek":"claude";}
 private int maskOf(JSONObject o){int m=o==null?Participants.LEGACY:o.optInt("mask",Participants.LEGACY);return Participants.valid(m)?m:Participants.LEGACY;}
 private String[] currentUrls(){String[] a={"","","","","",""};for(int i:members())a[i]=currentSafe(i);return a;}
 private boolean wantedReady(){for(int i:members())if(tabs.get(i).isEmpty()||!wanted[i].equals(currentSafe(i))||!states[i].startsWith("表示完了"))return false;return true;}
 private int effectiveStart(){return Participants.has(roomMask,startAI)?startAI:members()[0];}
 private String arenaRenderedKey="";
 private final String[] restored=new String[NAMES.length];
 private static final class PendingDraft {
  final int from,to; final WebView dest; final String url,body,key;String token="";long readyUntil;
  PendingDraft(int from,int to,WebView dest,String url,String body,String key){this.from=from;this.to=to;this.dest=dest;this.url=url;this.body=body;this.key=key;}
 }
 private final String[] lastInspection=new String[NAMES.length];
 private final ArrayList<ArrayList<String>> inspectionStates=new ArrayList<>();
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);
  BrowserActivity existing=slots[slot()];
  if(existing!=null&&existing!=this&&!existing.isDestroyed()&&!existing.isFinishing()){finish();return;}
  slots[slot()]=this;initialized=true;
  if(saved!=null)pendingLogExport=saved.getString("pending_log_export","");
  String requested=requestedRooms[slot()];requestedRooms[slot()]=null;
  if(requested==null&&saved!=null)requested=saved.getString("arena_room_id");
  flight=new FlightRecorder();
  attachments=new AttachmentProbe(this,this::attachmentScope);
  artifactCapture=new ArtifactCapture(this,this::logRelay);
  java.util.Arrays.fill(states,"未読込");java.util.Arrays.fill(results,"未判定");java.util.Arrays.fill(restored,"");java.util.Arrays.fill(lastInspection,"");
  CaptureSettings.apply(this);
  CookieManager.getInstance().setAcceptCookie(true);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.rgb(22,25,32));
  LinearLayout arenaRow=new LinearLayout(this);button(arenaRow,"ARENA / AI共同",()->showArena(true));browserStop=compactButton("STOP","全ARENAを停止",()->stopAllSlots());arenaRow.addView(browserStop,new LinearLayout.LayoutParams(dp(64),dp(44)));Button menu=compactButton("⋮","ブラウザメニュー",()->{});arenaRow.addView(menu,new LinearLayout.LayoutParams(dp(44),dp(44)));menu.setOnClickListener(v->browserMenu(menu));root.addView(arenaRow);
  LinearLayout row=new LinearLayout(this);
  for(int i=0;i<NAMES.length;i++){
   final int n=i;tabs.add(new ArrayList<>());inspectionStates.add(new ArrayList<>());
   buttons[i]=button(row,NAMES[i],()->{});buttons[i].setOnClickListener(v->{if(clearing||bootstrap!=null)return;if(directImageRun!=null){tell("ファイル添付中。STOPで中止できます");return;}if(attachmentSequence>=0&&n!=attachmentSequence){tell("添付処理中。"+displayName(attachmentSequence)+" の確認を完了するかSTOPしてください");return;}select(n);});buttons[i].setMinWidth(0);buttons[i].setMinimumWidth(0);buttons[i].setPadding(2,0,2,0);buttons[i].setTextSize(11);
   results[i]=getPreferences(MODE_PRIVATE).getString("result"+i,"未判定");
  }
  root.addView(row);status=label("",12);root.addView(status);
  LinearLayout nav=new LinearLayout(this);
  button(nav,"戻る",()->back());button(nav,"再読込",()->current().reload());button(nav,"ホーム",()->current().loadUrl(HOMES[selected]));root.addView(nav);
  autoStatus=label("AUTO: 停止中",12);autoStatus.setVisibility(View.GONE);root.addView(autoStatus);
  frame=new FrameLayout(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  report=label("",12);
  shell=new FrameLayout(this);shell.addView(root,new FrameLayout.LayoutParams(-1,-1));buildArena();setContentView(shell);
  loadCatalog();
  if(requested!=null)roomId=findRoom(requested)==null?"":requested;
  BrowserActivity other=peer();
  if(other!=null&&!roomId.isEmpty()&&roomId.equals(other.roomId)){roomId="";requested="";}
  if(requested==null)for(int i=0;i<NAMES.length;i++)restored[i]=ThreadLocation.safe(i,getPreferences(MODE_PRIVATE).getString("thread"+i,""));
  else java.util.Arrays.fill(restored,"");
  JSONObject room=findRoom(roomId);if(room!=null){roomMask=maskOf(room);loadingRoom=true;for(int i:members()){restored[i]=room.optString(roomField(i));wanted[i]=restored[i];if(restored[i].isEmpty()){loadingRoom=false;restoreBlocked=true;}}}
  for(int i=0;i<NAMES.length;i++)if(!restored[i].isEmpty())ensureTab(i);
  select(requested!=null?members()[0]:Math.max(0,Math.min(NAMES.length-1,getPreferences(MODE_PRIVATE).getInt("selected",0))));
  showArena(requested!=null||getPreferences(MODE_PRIVATE).getBoolean("arena_open",false));
 }
 private void browserMenu(View anchor){
  if(clearing||bootstrap!=null)return;
  PopupMenu m=new PopupMenu(this,anchor);
  String[] items={"DOM解析","状態記録","中継ログ","発言を承認中継","コピー中継",relayGuard.enabled()?"中継 OFF にする":"中継 ON にする","未送信を確認","AUTO START","外部ブラウザ",CaptureSettings.allowed(this)?"撮影許可 OFF":"撮影許可 ON","判定記録","全判定","初期化","添付DOM解析","添付前の状態確認","添付確認・次へ","BLACK BOX（診断ログ）","成果物取得試験"};
  for(int i=0;i<items.length;i++){android.view.MenuItem item=m.getMenu().add(0,i,0,items[i]);if(live!=null&&i!=2&&i!=16)item.setEnabled(false);}
  m.setOnMenuItemClickListener(item->{int i=item.getItemId();if(clearing||bootstrap!=null||live!=null&&i!=2&&i!=16)return true;if((relaying||inspecting)&&i!=2&&i!=16){tell("実行中の処理を終了してください");return true;}switch(i){
   case 0:inspectDom();break;case 1:quickInspection();break;case 2:showRelayLog();break;case 3:requestRelay(false);break;case 4:clipboardRelay();break;case 5:toggleRelay();break;case 6:resumePending();break;case 7:startLive();break;case 8:external();break;case 9:toggleCapture();break;case 10:mark();break;case 11:summary();break;case 12:reset();break;case 13:inspectAttachment();break;case 14:tryAttachment();break;case 15:confirmAttachmentPreview();break;case 16:showFlightLog();break;case 17:artifactMenu();break;
  }return true;});m.show();
 }
 private void artifactMenu(){
  if(live!=null||bootstrap!=null||clearing||relaying||inspecting||attachments.busy()||selected>1||tabs.get(selected).isEmpty()){tell("中継を停止しChatGPTまたはMuseの公式チャットを開いてください");return;}
  final int tab=selected;final WebView view=current();final String page=view.getUrl();
  if(!relayOrigin(tab,page)){tell("公式チャットを開いてください");return;}
  artifactCapture.menu(tab,view,page,()->!isFinishing()&&!isDestroyed()&&!clearing&&live==null&&bootstrap==null&&!relaying&&!inspecting&&!attachments.busy()&&!arenaOpen&&selected==tab&&top(tab,view)&&page.equals(view.getUrl())&&relayOrigin(tab,page));
 }
 private TextView label(String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(Color.WHITE);t.setPadding(12,5,12,5);return t;}
 private Button button(LinearLayout row,String text,Runnable fn){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(12);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{if(!clearing&&(live==null||text.equals("AUTO STOP")||text.equals("STOP")||text.equals("中継ログ")||text.equals("ARENA / AI共同"))&&bootstrap==null)fn.run();});return b;}
 private WebView current(){ArrayList<WebView> s=tabs.get(selected);return s.get(s.size()-1);}
 private boolean top(int tab,WebView w){ArrayList<WebView> s=tabs.get(tab);return !s.isEmpty()&&s.get(s.size()-1)==w;}
 private boolean https(String url){return url!=null&&"https".equalsIgnoreCase(Uri.parse(url).getScheme())&&Uri.parse(url).getHost()!=null;}
 private void note(int tab,WebView w,String text){if(top(tab,w)){states[tab]=text;if(tab==selected)refresh();}}
 private WebView create(int tab){
  WebView w=new WebView(this);WebSettings s=w.getSettings();
  s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);
  s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSafeBrowsingEnabled(true);s.setSupportMultipleWindows(true);s.setJavaScriptCanOpenWindowsAutomatically(false);
  CookieManager.getInstance().setAcceptThirdPartyCookies(w,false);
  if(android.os.Build.VERSION.SDK_INT>=29)w.setWebViewRenderProcessClient(new WebViewRenderProcessClient(){
   @Override public void onRenderProcessUnresponsive(WebView v,WebViewRenderProcess p){flight.record("RENDER UNRESPONSIVE "+NAMES[tab]);}
   @Override public void onRenderProcessResponsive(WebView v,WebViewRenderProcess p){flight.record("RENDER RESPONSIVE "+NAMES[tab]);}
  });
  w.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){if(https(req.getUrl().toString()))return false;if(req.isForMainFrame())note(tab,v,"HTTPS以外の遷移を停止");return true;}
   @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){artifactCapture.pageChanged(v);flight.record("PAGE START "+NAMES[tab]);if(tab==4)flight.navigation(v);if(tab<2&&attachments.selected()&&top(tab,v)){if(directImageRun!=null)directImageRun.fail("ページ遷移");else{attachments.clear();resetAttachmentSequence();refreshArena();tell("会話の再読込により添付試験を停止");}}if(live!=null&&live.pages[tab]==v&&!live.acceptRecoveryNavigation(tab,v,url))stopLive("ページ遷移");note(tab,v,"読込中");}
   @Override public void onPageFinished(WebView v,String url){flight.record("PAGE FINISH "+NAMES[tab]);rememberThread(tab,v,url);if(!states[tab].startsWith("エラー")&&!states[tab].startsWith("TLS"))note(tab,v,"表示完了（手動判定）");checkRoomLoaded();CookieManager.getInstance().flush();if(live!=null)live.recoveryPageFinished(tab,v,url);}
   @Override public void doUpdateVisitedHistory(WebView v,String url,boolean reload){rememberThread(tab,v,url);}
   @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError e){if(req.isForMainFrame())note(tab,v,"エラー "+e.getErrorCode());}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest req,WebResourceResponse res){if(req.isForMainFrame()){int code=res.getStatusCode();note(tab,v,"エラー HTTP "+code);if(top(tab,v)&&live!=null&&Participants.has(live.mask,tab)&&(code==429||code==503))stopLive(NAMES[tab]+" HTTP "+code+"：サービス側の制限・利用不能。自動再送なし");}}
   @Override public void onReceivedSslError(WebView v,SslErrorHandler h,SslError e){h.cancel();note(tab,v,"TLSエラー: 中止");}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){flight.record("RENDER GONE "+NAMES[tab]+" crash="+detail.didCrash()+" priority="+detail.rendererPriorityAtExit());if(live!=null&&live.pages[tab]==v)stopLive("WebView終了");if(bootstrap!=null&&Participants.has(bootstrap.mask,tab))finishBootstrap("WebView終了");detach(v);tabs.get(tab).remove(v);v.destroy();states[tab]="描画プロセス終了";if((tab==0||tab==1)&&attachments.busy()){if(directImageRun!=null)directImageRun.fail("描画プロセス終了");else{attachments.clear();resetAttachmentSequence();refreshAttachment();}}if(tab==selected&&!clearing){frame.post(()->{if(!isFinishing()&&!isDestroyed())select(tab);});}return true;}
  });
  w.setDownloadListener((url,ua,disposition,mime,length)->artifactCapture.onDownload(tab,w,url,disposition,mime,length));
  w.setWebChromeClient(new WebChromeClient(){
   @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){
    final String url=v.getUrl();return attachments.offer(tab,displayName(tab),cb,params,()->attachmentChooserGuard(tab,v,url),()->{if(attachmentSequence==tab&&attachments.image()){final int ticket=attachmentTicket;tapHandler.postDelayed(()->pollImagePreview(tab,v,url,ticket,0,0),500);}});
   }
   @Override public boolean onCreateWindow(WebView v,boolean dialog,boolean gesture,android.os.Message result){
    if(live!=null||bootstrap!=null||!gesture||!top(tab,v)||tabs.get(tab).size()>=4)return false;
    WebView popup=create(tab);tabs.get(tab).add(popup);if(tab==selected)attach();
    WebView.WebViewTransport transport=(WebView.WebViewTransport)result.obj;transport.setWebView(popup);result.sendToTarget();return true;
   }
   @Override public void onCloseWindow(WebView v){closePopup(tab,v);}
   @Override public void onPermissionRequest(PermissionRequest req){req.deny();}
   @Override public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback cb){cb.invoke(o,false,false);}
  });
  return w;
 }
 
 private boolean inspectionOrigin(int tab,String url){
  if(!https(url))return false;
  String host=Uri.parse(url).getHost();
  return tab==4?"chat.deepseek.com".equalsIgnoreCase(host):tab==5?"claude.ai".equalsIgnoreCase(host):true;
 }
 private void inspectDom(){
  if(clearing||relaying||inspecting||live!=null||bootstrap!=null||tabs.get(selected).isEmpty())return;
  final int tab=selected;final WebView w=current();final String url=w.getUrl();
  if(!inspectionOrigin(tab,url)){tell("対象の公式HTTPSチャット画面を開いてください");return;}
  new AlertDialog.Builder(this).setTitle(NAMES[tab]+" / DOM解析")
   .setItems(new String[]{"構造のみ（ナビゲーション含む）","要素をタップして解析（操作しない）","本文付き（テスト文章のみ）"},(d,i)->{
    if(i==1)armTapInspection(tab,w,url);
    else runInspection(tab,w,url,i==2,false);
   }).setNegativeButton("取消",null).show();
 }
 private void cancelTapInspection(){
  if(tapExpiry!=null){tapHandler.removeCallbacks(tapExpiry);tapExpiry=null;}
  View previous=tapInspector;
  if(previous!=null){tapInspector=null;inspecting=false;previous.setOnTouchListener(null);detach(previous);}
 }
 private void armTapInspection(int tab,WebView w,String url){
  if(clearing||relaying||inspecting||live!=null||bootstrap!=null||selected!=tab||!top(tab,w)||!url.equals(w.getUrl())||arenaOpen)return;
  inspecting=true;
  View overlay=new View(this);
  tapInspector=overlay;
  overlay.setClickable(true);overlay.setContentDescription("要素選択モード。次のタップは解析のみ");
  frame.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
  tell("解析したいボタンを1回タップ。操作は実行されません。30秒で解除。");
  tapExpiry=()->{if(tapInspector==overlay){cancelTapInspection();tell("要素選択を解除しました");}};
  tapHandler.postDelayed(tapExpiry,30000);
  final boolean[] handled={false};
  overlay.setOnTouchListener((v,event)->{
   if(handled[0]||tapInspector!=overlay)return true;
   int action=event.getActionMasked();
   if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
    handled[0]=true;
    final float x=event.getX(),y=event.getY();final int width=v.getWidth(),height=v.getHeight();
    // Never remove the current touch target from inside dispatchTouchEvent.
    // Android may synchronously deliver ACTION_CANCEL during removal.
    tapHandler.post(()->{
     if(tapInspector!=overlay)return;
     cancelTapInspection();
     if(action!=MotionEvent.ACTION_UP||isFinishing()||isDestroyed()||arenaOpen||selected!=tab||!top(tab,w)||!url.equals(w.getUrl()))return;
     if(width<=0||height<=0||x<0||y<0||x>=width||y>=height){tell("解析座標が範囲外です");return;}
     try{runInspectionScript(tab,w,url,false,false,DomInspector.tap((double)x/width,(double)y/height),true);}
     catch(RuntimeException e){inspecting=false;logRelay("DOM TAP 解析開始失敗 "+e.getClass().getSimpleName());tell("タップ解析失敗: "+e.getClass().getSimpleName());}
    });
   }
   return true;
  });
 }
 private void quickInspection(){
  if(clearing||relaying||inspecting||tabs.get(selected).isEmpty())return;
  WebView w=current();String url=w.getUrl();
  if(!inspectionOrigin(selected,url)){tell("対象の公式HTTPSチャット画面を開いてください");return;}
  runInspection(selected,w,url,false,true);
 }
 private void runInspection(int tab,WebView w,String url,boolean includeText,boolean quick){runInspectionScript(tab,w,url,includeText,quick,DomInspector.script(includeText),false);}
 private void runInspectionScript(int tab,WebView w,String url,boolean includeText,boolean quick,String script,boolean tap){
  if(clearing||relaying||inspecting||selected!=tab||!top(tab,w)||!url.equals(w.getUrl())){tell("ページが変わったため中止");return;}
  inspecting=true;
  final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
  final boolean[] finished={false};
  final Runnable timeout=()->{if(!finished[0]){finished[0]=true;inspecting=false;tell("DOM解析タイムアウト");}};
  h.postDelayed(timeout,12000);
  trackedEval(tab,w,"INSPECT",script,value->{
   if(finished[0])return;finished[0]=true;h.removeCallbacks(timeout);inspecting=false;
   if(isFinishing()||isDestroyed()||clearing||selected!=tab||!top(tab,w)||!url.equals(w.getUrl()))return;
   JSONObject r=relayResult(value);
   if(!"ok".equals(r.optString("status"))){tell("DOM解析失敗: "+r.optString("status","no_result"));return;}
   String stamp=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.JAPAN).format(new java.util.Date());
   ArrayList<String> history=inspectionStates.get(tab);
   history.add(stamp+" / "+(tap?"TAP":quick?"QUICK":includeText?"TEXT":"STRUCTURE")+" / "+r.optString("summary"));
   while(history.size()>6)history.remove(0);
   if(quick){tell(NAMES[tab]+" 状態記録 "+history.size()+"/6");return;}
   String reportText="COLOSSEUM DOM INSPECTOR v0.32 / "+NAMES[tab]+"\n"+r.optString("report");
   lastInspection[tab]=reportText;
   try{showInspection(tab);}catch(RuntimeException e){logRelay("DOM レポート表示失敗 "+e.getClass().getSimpleName());tell("解析結果の表示失敗: "+e.getClass().getSimpleName());}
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
   .setNegativeButton("全解析をコピー",(d,i)->{
    StringBuilder combined=new StringBuilder();
    for(int j=0;j<NAMES.length;j++)if(!lastInspection[j].isEmpty()||!inspectionStates.get(j).isEmpty())combined.append(inspectionReport(j)).append("\n\n");
    if(combined.length()==0)tell("解析結果がありません");else copyInspection(combined.toString());
   }).show();
 }
 private boolean relayOrigin(int tab,String url){
  if(!Participants.has(Participants.SUPPORTED,tab)||url==null)return false;
  Uri u=Uri.parse(url);String h=u.getHost();if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getPort()!=-1&&u.getPort()!=443)return false;
  h=h.toLowerCase(java.util.Locale.ROOT);return tab==0?h.equals("chatgpt.com")||h.equals("www.chatgpt.com"):tab==1?h.equals("muse.ai")||h.endsWith(".muse.ai"):tab==3?h.equals("grok.com"):tab==4?h.equals("chat.deepseek.com"):tab==5&&h.equals("claude.ai");
 }
 @Override public void onActionModeStarted(ActionMode mode){
  super.onActionModeStarted(mode);
  if(live==null&&!arenaOpen&&!clearing&&selected<2&&frame!=null&&!tabs.get(selected).isEmpty()){
   mode.getMenu().add("AIへ中継").setOnMenuItemClickListener(item->{requestRelay(true);return true;});
  }
 }
 private void toggleCapture(){
  if(CaptureSettings.allowed(this)){CaptureSettings.set(this,false);return;}
  new AlertDialog.Builder(this).setTitle("画面撮影を許可")
   .setMessage("会話やログイン画面がスクリーンショット・画面録画に含まれる可能性があります。共有前に確認してください。")
   .setNegativeButton("取消",null).setPositiveButton("許可",(d,i)->{CaptureSettings.set(this,true);}).show();
 }
 private void resumePending(){
  if(attachments.busy()){tell("添付検証を終了してから操作してください");return;}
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
  if(attachments.busy()){tell("添付検証を終了してから操作してください");return;}
  if(selected>1){tell(NAMES[selected]+((selected==3||selected==4||selected==5)?" の中継はARENAで使用してください":" は手動検証専用です"));return;}
  if(live!=null||relaying||clearing||inspecting||!relayGuard.enabled())return;
  if(pendingDraft!=null){tell("未送信の中継があります。「未送信を確認」で処理してください。");return;}
  final int from=selected,to=1-from;final WebView src=current();
  if(tabs.get(to).isEmpty()||!relayOrigin(from,src.getUrl())){tell("両方のAI画面を開いてください");return;}
  final WebView dest=tabs.get(to).get(tabs.get(to).size()-1);
  if(!relayOrigin(to,dest.getUrl())){tell("宛先の公式画面を開いてください");return;}
  android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  android.content.ClipData data=cm.getPrimaryClip();
  CharSequence c=data==null||data.getItemCount()==0?null:data.getItemAt(0).getText();
  if(c==null||c.toString().trim().isEmpty()){tell("コピー済みの文章がありません");return;}
  String body=c.toString().trim(),source=src.getUrl(),target=dest.getUrl();
  long ticket=relayGuard.start();if(ticket<0)return;relaying=true;
  String key=RelayGuard.fingerprint(source,target,"",body);
  if(relayGuard.seen(key)){stopRelay("duplicate");tell("重複中継を停止");return;}
  showRelayPreview(ticket,from,to,src,dest,source,target,body,key,"手動コピー");
 }
 private void logRelay(String msg){
  relayLog.add(new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.JAPAN).format(new java.util.Date())+" / "+msg);
  while(relayLog.size()>1000)relayLog.remove(0);
  if(flight!=null)flight.recordRelayEvent(msg);
 }
 private String relayLogSnapshot(){return relayLog.isEmpty()?"記録なし":String.join("\n",relayLog);}
 private void showRelayLog(){
  ScrollView scroll=new ScrollView(this);TextView t=label(relayLogSnapshot(),11);t.setTextColor(Color.DKGRAY);t.setTextIsSelectable(true);scroll.addView(t);
  new AlertDialog.Builder(this).setTitle("中継ログ（本文なし）").setView(scroll)
   .setNegativeButton("閉じる",null).setPositiveButton("コピー",(d,i)->copyInspection(relayLogSnapshot())).setNeutralButton("TXT・診断",(d,i)->showLogExportOptions()).show();
 }
 private void showLogExportOptions(){
  new AlertDialog.Builder(this).setTitle("ログ出力").setItems(new String[]{"中継ログをTXT保存","中継ログ＋BLACK BOXをTXT保存","BLACK BOXを表示"},(d,i)->{
   if(i==0)exportLogs("relay");else if(i==1)exportLogs("combined");else showFlightLog();
  }).setNegativeButton("取消",null).show();
 }
 private java.io.File logExportFile(String name){
  if(name==null||!name.matches("log-export-slot"+(slot()+1)+"-[a-f0-9-]{36}\\.txt"))return null;
  return new java.io.File(getCacheDir(),name);
 }
 private void exportLogs(String kind){
  if(!pendingLogExport.isEmpty()){tell("保存処理中です");return;}
  String relay="relay".equals(kind)||"combined".equals(kind)?relayLogSnapshot():"";
  String black="blackbox".equals(kind)||"combined".equals(kind)?flight.snapshot():"";
  String stamp=new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",java.util.Locale.JAPAN).format(new java.util.Date());
  String text="COLOSSEUM diagnostic export / slot "+(slot()+1)+" / "+stamp+"\n";
  if(!relay.isEmpty())text+="\n[RELAY LOG]\n"+relay+"\n";
  if(!black.isEmpty())text+="\n[BLACK BOX]\n"+black+"\n";
  String name="log-export-slot"+(slot()+1)+"-"+java.util.UUID.randomUUID()+".txt";
  java.io.File file=logExportFile(name);
  try{
   if(file==null)throw new java.io.IOException("invalid cache name");
   try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
   pendingLogExport=name;
   startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"COLOSSEUM-"+kind+"-slot"+(slot()+1)+"-"+stamp+".txt"),LOG_EXPORT_REQUEST);
  }catch(Exception e){pendingLogExport="";if(file!=null)file.delete();tell("ログ保存画面を開けません");}
 }
 private void finishLogExport(int result,Intent data){
  java.io.File file=logExportFile(pendingLogExport);pendingLogExport="";
  if(result!=RESULT_OK||data==null||data.getData()==null){if(file!=null)file.delete();return;}
  if(file==null||!file.isFile()){tell("ログ出力元が見つかりません。再度保存してください");return;}
  final Uri uri=data.getData();
  new Thread(()->{
   boolean ok=false;
   try(java.io.InputStream in=new java.io.FileInputStream(file);java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
    if(out==null)throw new java.io.IOException("no output stream");
    byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);out.flush();ok=true;
   }catch(Exception e){ok=false;}finally{file.delete();}
   final boolean saved=ok;runOnUiThread(()->tell(saved?"ログTXTを保存しました":"ログTXTの保存に失敗しました"));
  },"log-export").start();
 }
 private void toggleRelay(){
  boolean on=!relayGuard.enabled();stopRelay("中継 "+(on?"ON":"OFF"));relayGuard.setEnabled(on);
  tell(on?"中継 ON":"中継 OFF");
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
  relayHandler.postDelayed(relayTimeout,"send".equals(stage)?45000:12000);
 }
 private void disarmRelayTimeout(){if(relayTimeout!=null){relayHandler.removeCallbacks(relayTimeout);relayTimeout=null;}}
 private void requestRelay(boolean selectedOnly){
  if(attachments.busy()){tell("添付検証を終了してから操作してください");return;}
  if(selected>1){tell(NAMES[selected]+((selected==3||selected==4||selected==5)?" の中継はARENAで使用してください":" は手動検証専用です"));return;}
  if(relaying||clearing||inspecting||!relayGuard.enabled())return;
  if(pendingDraft!=null){tell("未送信の中継があります。「未送信を確認」で処理してください。");return;}
  final int from=selected,to=1-from;final WebView src=current();
  if(!relayOrigin(from,src.getUrl())){tell("公式チャット画面で使用してください");return;}
  if(tabs.get(to).isEmpty()||!relayOrigin(to,tabs.get(to).get(tabs.get(to).size()-1).getUrl())){
   tell("先に両方のAIでチャット画面を開いてください");return;
  }
  final WebView dest=tabs.get(to).get(tabs.get(to).size()-1);final String sourceUrl=src.getUrl(),targetUrl=dest.getUrl();
  final long ticket=relayGuard.start();if(ticket<0)return;relaying=true;
  logRelay(NAMES[from]+" -> "+NAMES[to]+" / 読込開始");armRelayTimeout(ticket,"read");
  trackedEval(from,src,"MANUAL_READ",RelayScripts.read(from,selectedOnly),value->{
   if(isFinishing()||isDestroyed()||!relayGuard.valid(ticket))return;
   disarmRelayTimeout();
   if(clearing||selected!=from||!top(from,src)||!sourceUrl.equals(src.getUrl())||!relayOrigin(from,src.getUrl())){stopRelay("source changed");return;}
   JSONObject result=relayResult(value);String body=result.optString("text");
   if(!"ok".equals(result.optString("status"))||body.trim().isEmpty()){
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
  final String token=to==5?java.util.UUID.randomUUID().toString():"";
  trackedEval(to,dest,"MANUAL_FILL",RelayScripts.writeOwned(to,body,false,token),value->{
   if(isFinishing()||isDestroyed()||!relayGuard.valid(ticket))return;
   disarmRelayTimeout();
   JSONObject result=relayResult(value);String state=result.optString("status","no_result");
   boolean released=relayGuard.releaseBeforeMutation(ticket,key,state);
   logRelay("fill "+state+" / "+body.length()+" chars"+relayCounts(result)+(released?" / retry_allowed":""));
   if(!sameTarget(to,dest,targetUrl)){stopRelay("target changed after fill");tell("画面が変わりました。入力状態を確認してください。");return;}
   if("filled".equals(state)||"verify_pending".equals(state)){
    final PendingDraft p=new PendingDraft(from,to,dest,targetUrl,body,key);
    p.token=token;pendingDraft=p;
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
  if(r.has("attachmentCount"))counts+=" / cards="+r.optInt("attachmentCount")+" / match="+r.optString("match");
  if(r.has("shape")&&!r.optString("shape").isEmpty())counts+=" / shape="+r.optString("shape");
  if(r.has("reason"))counts+=" / reason="+r.optString("reason");
  return counts;
 }
 private void checkPrepared(long ticket,PendingDraft p,int attempt){
  if(attempt==0)p.readyUntil=android.os.SystemClock.elapsedRealtime()+30000L;
  if(!relayGuard.valid(ticket))return;
  if(pendingDraft!=p||!sameTarget(p.to,p.dest,p.url)){stopRelay("target changed before send");return;}
  trackedEval(p.to,p.dest,"MANUAL_READY",RelayScripts.sendPreparedOwned(p.to,p.body,false,false,"",true,p.token),value->{
   if(!relayGuard.valid(ticket)||isFinishing()||isDestroyed())return;
   if(pendingDraft!=p||!sameTarget(p.to,p.dest,p.url)){stopRelay("target changed during check");return;}
   JSONObject result=relayResult(value);String state=result.optString("status","no_result");
   logRelay("send check "+(attempt+1)+" / "+state+relayCounts(result));
   if(("send_wait".equals(state)||("draft_changed".equals(state)&&attempt<2))&&android.os.SystemClock.elapsedRealtime()<p.readyUntil){
    relayHandler.postDelayed(()->checkPrepared(ticket,p,attempt+1),1000);
   }else if("send_ready".equals(state)&&android.os.SystemClock.elapsedRealtime()<=p.readyUntil){
    // Clear resumable state before dispatch: after a possible click, never retry.
    pendingDraft=null;
    trackedEval(p.to,p.dest,"MANUAL_CLICK",RelayScripts.sendPreparedOwned(p.to,p.body,true,false,"",true,p.token),clicked->{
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




 private void newRoom(){
  if(attachments.busy()){tell("添付検証を終了してから操作してください");return;}
  if(!idleRoom())return;
  BrowserActivity other=peer();if(other!=null&&other.bootstrap!=null){tell("別ARENAを作成中です");return;}
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(24,8,24,8);
  EditText name=new EditText(this);name.setHint("ARENA名");name.setSingleLine(true);box.addView(name);
  CheckBox[] checks=new CheckBox[NAMES.length];for(int ai:new int[]{0,1,3,4,5}){checks[ai]=new CheckBox(this);checks[ai].setText(displayName(ai));checks[ai].setChecked(Participants.has(roomMask,ai));box.addView(checks[ai]);}java.util.function.IntSupplier chosen=()->{int mask=0;for(int ai:new int[]{0,1,3,4,5})if(checks[ai].isChecked())mask|=1<<ai;return mask;};
  EditText seed=new EditText(this);seed.setHint("最初の発言（全参加AIへ）");seed.setMaxLines(4);box.addView(seed);ScrollView formScroll=new ScrollView(this);formScroll.addView(box);
  new AlertDialog.Builder(this).setTitle("新規ARENA").setMessage("現在の自動会話を停止。新規画面に移動し、空のチャットと確認できた場合のみ最初の発言を送ります。確認不能なら手動で新規スレッドを作成して登録してください。作成途中の復元記録は今回の試行に更新されます（AI側のスレッドは削除しません）。").setView(formScroll).setNegativeButton("取消",null).setNeutralButton("手動作成",(d,i)->{int mask=chosen.getAsInt();if(!Participants.valid(mask)){tell("2体以上を選択");return;}stopLive("新規作成");roomId="";roomMask=mask;saveCatalog();loadingRoom=false;replaceMembers(newUrls());showArena(false);tell("各AIで新規チャットを作成後、ARENA一覧から現在のスレッドを登録");}).setPositiveButton("新規作成",(d,i)->{
   int mask=chosen.getAsInt();if(!Participants.valid(mask)){tell("2体以上を選択");return;}String n=name.getText().toString().trim(),body=seed.getText().toString().trim();
   if(n.isEmpty()||n.length()>60||body.isEmpty()){tell("名前1〜60文字、発言を入力してください");return;}
   if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},711);tell("通知を許可してから新規作成してください");return;}
   stopLive("新規作成");loadingRoom=false;restoreBlocked=false;restoreProbe=null;
   roomMask=mask;String[] previous=currentUrls();
   roomId="";saveCatalog();arenaDraft.setText("");getSharedPreferences("arena_catalog",MODE_PRIVATE).edit().remove("partial_0").remove("partial_1").remove("partial_3").remove("partial_4").remove("partial_5").putInt("partial_mask",roomMask).apply();bootstrap=new Bootstrap(n,body,previous);replaceMembers(newUrls());showArena(true);bootstrap.launch();
  }).show();
 }
 private final class Bootstrap{
  final String name,seed,initialText;final int mask=roomMask;final int[] ais=Participants.tabs(mask);final String[] previous,created={"","","","","",""},answers={"","","","","",""},answerIds={"","","","","",""};final String[] sampleId={"","","","","",""},sampleText={"","","","","",""},sampleUser={"","","","","",""};final int[] answerStable=new int[NAMES.length];
  final String[] seedPost={"","","","","",""},seedThread={"","","","","",""};final int[] blankCount=new int[NAMES.length];final String[] blankUrl={"","","","","",""};String writeUrl="",seedDraftToken="";
  final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
  String status="常駐サービス起動待ち",lastCheck="未確認";long deadline;GenerationWatch seedWatch;final long began=android.os.SystemClock.elapsedRealtime();int tab=0,stage=0;boolean mutation=false,started=false;final boolean[] posted=new boolean[NAMES.length];
  int total(){return ais.length*3+1;}int index(int t){return Participants.index(mask,t);}
  Bootstrap(String n,String s,String[] old){name=n;initialText=s;seed=MentionRouting.rules(mask)+"[YOU]\n"+s;previous=old;}
  boolean active(){return bootstrap==this&&!isDestroyed()&&!isFinishing();}
  void update(String s){status=s;logRelay("NEW "+s);refreshArena();LiveRelayService.update(BrowserActivity.this,"新規ARENA "+stage+"/"+total()+" / "+s);}
  void step(int next,String message){stage=next;update(message);}
  void tick(){if(!active())return;renderCreation();later(this::tick,1000);}
  void launch(){getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);update("常駐サービス起動待ち");tick();try{LiveRelayService.launch(BrowserActivity.this);later(()->{if(!started)finishBootstrap("常駐サービス起動タイムアウト");},12000);}catch(Exception e){finishBootstrap("常駐サービス起動失敗");}}
  void later(Runnable fn,long ms){handler.postDelayed(()->{if(active())fn.run();},ms);}
  void begin(){if(started||!active())return;started=true;deadline=android.os.SystemClock.elapsedRealtime()+60000;step(0,displayName(ais[0])+" 新規画面を確認中");checkBlank(ais[0]);}
  void eval(int t,String js,java.util.function.Consumer<JSONObject> cb){
   if(!active())return;
   if(tabs.get(t).size()!=1){finishBootstrap("画面なし・別ウィンドウ");return;}
   WebView v=tabs.get(t).get(0);if(!relayOrigin(t,v.getUrl())){finishBootstrap("公式画面未確認");return;}
   boolean[] done={false};Runnable timeout=()->{if(active()&&!done[0]){done[0]=true;finishBootstrap("WebView応答なし");}};handler.postDelayed(timeout,12000);
   trackedEval(t,v,"NEW",js,value->{if(!active()||done[0])return;done[0]=true;handler.removeCallbacks(timeout);if(!top(t,v)||!relayOrigin(t,v.getUrl())){finishBootstrap("対象画面が変化");return;}cb.accept(relayResult(value));});
  }
  void checkBlank(int t){
   tab=t;
   if(android.os.SystemClock.elapsedRealtime()>deadline){finishBootstrap("空の新規チャットを確認できない "+displayName(t)+" / "+lastCheck);return;}
   select(t);
   later(()->{
    WebView v=tabs.get(t).get(0);
    if(!relayOrigin(t,v.getUrl())||!states[t].startsWith("表示完了")){lastCheck=!relayOrigin(t,v.getUrl())?"公式画面読込待ち":"ページ状態="+states[t];update(displayName(t)+" "+lastCheck);later(()->checkBlank(t),1000);return;}
    eval(t,RelayScripts.blank(t),r->{
     String current=v.getUrl();
     lastCheck=r.optString("status")+" / "+r.optString("reason")+" / scope="+r.optString("source")+" scopes="+r.optInt("scopes",-1)+" matching="+r.optInt("matching",-1)+" editors="+r.optInt("editors",-1)+" logs="+r.optInt("logs",-1)+" turns="+r.optInt("turns",-1)+" totalTurns="+r.optInt("totalTurns",-1)+" newRoute="+ThreadLocation.newRoute(t,current);
     if(knownThread(t,current))lastCheck+=" / 登録済みスレッド";
     logRelay("NEW "+displayName(t)+" 新規画面確認 "+lastCheck);
     if("draft_exists".equals(r.optString("reason"))&&ThreadLocation.newRoute(t,current)){finishBootstrap(displayName(t)+" に未送信の下書きがあります。BROWSERで確認・削除して再試行してください");return;}
     status=displayName(t)+" 新規画面確認中 ("+blankCount[t]+"/3)";renderCreation();
     if(!"blank".equals(r.optString("status"))||!ThreadLocation.newRoute(t,current)||knownThread(t,current)){blankCount[t]=0;later(()->checkBlank(t),1000);return;}
     if(!current.equals(blankUrl[t])){blankUrl[t]=current;blankCount[t]=0;}
     if(++blankCount[t]<3){later(()->checkBlank(t),1000);return;}
     int pos=index(t);if(pos+1<ais.length){int next=ais[pos+1];deadline=android.os.SystemClock.elapsedRealtime()+60000;lastCheck="未確認";step(pos+1,displayName(next)+" 新規画面を確認中");checkBlank(next);return;}
     step(ais.length,"全AIの空チャットを確認");sendSeed(ais[0]);
    });
   },600);
  }
  void sendSeed(int t){
   tab=t;select(t);update(displayName(t)+" 初回発言を入力中");
   later(()->eval(t,RelayScripts.blank(t),r->{String current=tabs.get(t).get(0).getUrl();if(!"blank".equals(r.optString("status"))||!ThreadLocation.newRoute(t,current)||!blankUrl[t].equals(current)||knownThread(t,current)){finishBootstrap("空のチャットではない、または画面が変化");return;}writeUrl=current;
    mutation=true;seedDraftToken=t==5?java.util.UUID.randomUUID().toString():"";eval(t,RelayScripts.writeOwned(t,seed,false,seedDraftToken),fill->{String state=fill.optString("status");logRelay("NEW 初回入力 "+displayName(t)+" / "+state+relayCounts(fill));if(!"filled".equals(state)&&!"verify_pending".equals(state)){finishBootstrap("初回入力失敗 "+state);return;}later(()->ready(t,0),500);});
   }),500);
  }
  void ready(int t,int attempt){if(attempt==0)deadline=android.os.SystemClock.elapsedRealtime()+30000L;if(!writeUrl.equals(tabs.get(t).get(0).getUrl())){finishBootstrap("初回送信前に画面変化");return;}eval(t,RelayScripts.sendPreparedOwned(t,seed,false,false,"",true,seedDraftToken),r->{if(!"send_ready".equals(r.optString("status"))||android.os.SystemClock.elapsedRealtime()>deadline){if(android.os.SystemClock.elapsedRealtime()<deadline&&"send_wait".equals(r.optString("status"))){later(()->ready(t,attempt+1),1000);return;}finishBootstrap("初回送信準備失敗 "+r.optString("status"));return;}
   if(!writeUrl.equals(tabs.get(t).get(0).getUrl())){finishBootstrap("初回送信前に画面変化");return;}
   eval(t,RelayScripts.sendPreparedOwned(t,seed,true,false,"",true,seedDraftToken),clicked->{if(!"sent_click".equals(clicked.optString("status"))){finishBootstrap("初回送信状態不明 "+clicked.optString("status"));return;}logRelay("NEW 初回送信 "+displayName(t));step(ais.length+2*index(t)+1,displayName(t)+" 投稿・回答確認中");seedWatch=new GenerationWatch(android.os.SystemClock.elapsedRealtime());later(()->confirm(t),1000);});
  });}
  boolean freshUrl(int t,String u){return ThreadLocation.createdRoute(t,u)&&!u.equals(previous[t])&&!knownThread(t,u);}
  boolean seedIdentity(int t,String u,String marker){return freshUrl(t,u)&&(seedThread[t].isEmpty()||seedThread[t].equals(u))&&PostReceipt.first(seedPost[t],marker);}
  void keepPartial(int t,String u,String marker){
   if(!seedIdentity(t,u,marker))return;
   seedPost[t]=marker;seedThread[t]=u;
   getSharedPreferences("arena_catalog",MODE_PRIVATE).edit().putString("partial_"+t,u).apply();
   if(!posted[t]){posted[t]=true;update(displayName(t)+" 投稿確認済み・回答生成待ち");}
  }
  void confirm(int t){
   if(!active())return;
   if(seedWatch.expired(android.os.SystemClock.elapsedRealtime())){finishBootstrap(displayName(t)+" 初回回答・固有URL確認タイムアウト");return;}
   if(!posted[t])eval(t,RelayScripts.posted(t),p->{String u=currentSafe(t);if("posted".equals(p.optString("status"))&&seedIdentity(t,u,p.optString("marker")))keepPartial(t,u,p.optString("marker"));confirmAnswer(t);});
   else confirmAnswer(t);
  }
  void confirmAnswer(int t){
   eval(t,RelayScripts.autoRead(t),r->{String u=currentSafe(t);seedWatch.observe(android.os.SystemClock.elapsedRealtime(),r.optString("status"));
    // A verified empty new Muse thread can also receive an optimistic ID.
    String observed=r.optString("userId");JSONArray users=r.optJSONArray("museUserIds");boolean oldPresent=users==null;
    if(users!=null)for(int i=0;i<users.length();i++)if(seedPost[t].equals(users.optString(i)))oldPresent=true;
    boolean changed=t==1&&posted[t]&&seedThread[t].equals(u)&&PostReceipt.museFirstReplacement(seedPost[t],observed,seed,r.optString("user"),users==null?-1:users.length(),r.optBoolean("museAdjacent"),r.optBoolean("museUnique"),oldPresent);
    if("ok".equals(r.optString("status"))&&freshUrl(t,u)&&!r.optString("id").isEmpty()&&!r.optString("text").isEmpty()&&(seedIdentity(t,u,observed)||changed)){
     String id=r.optString("id"),text=r.optString("text");if(t==1||t==3||t==4||t==5){if(id.equals(sampleId[t])&&text.equals(sampleText[t])&&observed.equals(sampleUser[t]))answerStable[t]++;else{sampleId[t]=id;sampleText[t]=text;sampleUser[t]=observed;answerStable[t]=1;}if(answerStable[t]<3){later(()->confirm(t),2000);return;}}if(changed){logRelay("NEW 投稿ID更新 Muse / "+seedPost[t]+" -> "+observed);seedPost[t]=observed;}keepPartial(t,u,observed);created[t]=u;answers[t]=r.optString("text");answerIds[t]=r.optString("id");logRelay("NEW 固有URL・初回回答確認 "+displayName(t));
     int pos=index(t);if(pos+1<ais.length){int next=ais[pos+1];step(ais.length+2*(pos+1),displayName(next)+" 初回発言を準備中");sendSeed(next);return;}
     step(total()-1,"ARENA・履歴を保存中");
     String key=Participants.key(mask,created);
     for(int ai:ais)if(!created[ai].equals(currentSafe(ai))){finishBootstrap("登録前にスレッドが変化");return;}
     registerRoom(name,created,mask);
     if(findPair(key)==null){finishBootstrap("ARENA保存失敗");return;}
     String seedKey="seed:"+java.util.UUID.randomUUID();reserveHistory(key,seedKey,"YOU",initialText,mask);for(int ai:ais)markPosted(key,seedKey,ai);getSharedPreferences("mention_rules_v3",MODE_PRIVATE).edit().putInt(key,mask).commit();
     for(int ai:ais)appendHistory(key,displayName(ai),answers[ai],"初回回答",ai+":"+answerIds[ai]);
     // Initial ALL delivery is a separate creation transaction. Record its control
     // requests for the first relay boundary, without queuing ordinary initial mentions.
     try{JSONArray initialLedger=history(key);for(int ai:ais){JSONObject event=ArenaHistory.find(initialLedger,ai+":"+answerIds[ai]);if(event!=null&&MentionRouting.control(event.optString("body"))!=MentionRouting.NONE){MentionRouting.plan(event,mask);DeliveryEngine.schedule(event,mask);}}if(!saveHistory(key,initialLedger)){finishBootstrap("初回メンション保存失敗");return;}}
     catch(JSONException ex){finishBootstrap("初回メンション保存失敗");return;}
     getSharedPreferences("arena_catalog",MODE_PRIVATE).edit().remove("partial_0").remove("partial_1").remove("partial_3").remove("partial_4").remove("partial_5").remove("partial_mask").apply();
     step(total(),"新規ARENA作成完了");bootstrap=null;clearExecutionShield();handler.removeCallbacksAndMessages(null);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);LiveRelayService.finish(BrowserActivity.this);lastAutoOutcome="新規ARENA作成完了";refreshArena();if(arenaOpen)renderArena(true);tell(lastAutoOutcome);return;
    }
    answerStable[t]=0;lastCheck=displayName(t)+" 回答待ち / "+r.optString("status")+" / "+r.optString("reason")+" / 固有URL="+freshUrl(t,u);
    logRelay("NEW "+lastCheck);
    status=displayName(t)+(posted[t]?" 投稿確認済み・回答生成待ち":" 投稿・回答確認中");renderCreation();
    later(()->confirm(t),2000);
   });
  }
 }
 private void finishBootstrap(String why){
  Bootstrap old=bootstrap;if(old==null)return;bootstrap=null;clearExecutionShield();old.handler.removeCallbacksAndMessages(null);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);LiveRelayService.finish(this);lastAutoOutcome="新規作成停止: "+why;logRelay(lastAutoOutcome);
  if(old.posted[0]||old.posted[1]||old.posted[3]||old.posted[4])lastAutoOutcome+=" / 投稿確認済みスレッドは保持";
  else if(old.mutation)lastAutoOutcome+=" / 送信状態をBROWSERで確認（自動再送なし）";
  if(!old.mutation&&arenaDraft.length()==0)arenaDraft.setText(old.seed.substring(6));
  if(!isFinishing()&&!isDestroyed()){showArena(true);refreshArena();if(activityForeground){new AlertDialog.Builder(this).setTitle("新規ARENA作成停止").setMessage(lastAutoOutcome).setNegativeButton("閉じる",null).setPositiveButton("BROWSERで確認",(d,i)->{if(bootstrap==null&&live==null){showArena(false);select(old.tab);}}).show();}else tell(lastAutoOutcome);}
 }

 private boolean knownThread(int tab,String url){
  String safe=ThreadLocation.safe(tab,url);if(safe.isEmpty())return false;
  for(int i=0;i<catalog.length();i++){JSONObject o=catalog.optJSONObject(i);if(o!=null&&safe.equals(o.optString(roomField(tab))))return true;}
  return false;
 }
 private void loadCatalog(){
  android.content.SharedPreferences p=getSharedPreferences("arena_catalog",MODE_PRIVATE);
  if(!catalogLoaded){try{catalog=new JSONArray(p.getString("rooms","[]"));}catch(JSONException e){catalog=new JSONArray();}catalogLoaded=true;}
  roomId=p.getString("selected","");
  autoScroll=getPreferences(MODE_PRIVATE).getBoolean("auto_scroll",true);
  rounds=getPreferences(MODE_PRIVATE).getInt("rounds",3);startAI=getPreferences(MODE_PRIVATE).getInt("start_ai",0);
  if(rounds<0||rounds>1000)rounds=3;if(!Participants.has(Participants.SUPPORTED,startAI))startAI=0;
 }
 private JSONObject findRoom(String id){if(id==null||id.isEmpty())return null;for(int i=0;i<catalog.length();i++){JSONObject o=catalog.optJSONObject(i);if(o!=null&&id.equals(o.optString("id")))return o;}return null;}
 private JSONObject findPair(String key){if(key.isEmpty())return null;for(int i=0;i<catalog.length();i++){JSONObject o=catalog.optJSONObject(i);if(o!=null&&key.equals(o.optString("key")))return o;}return null;}
 private void saveCatalog(){getSharedPreferences("arena_catalog",MODE_PRIVATE).edit().putString("rooms",catalog.toString()).apply();rememberSelectedRoom();}
 private boolean roomMatches(){JSONObject o=findRoom(roomId);return !restoreBlocked&&(o==null||o.optString("key").equals(pairKey()));}
 private boolean idleRoom(){if(artifactCapture.busy()){tell("成果物取得を停止してください");return false;}if(attachments.busy()){tell("添付検証を終了してください");return false;}if(bootstrap!=null||relaying||inspecting||pendingDraft!=null){tell("実行中の処理・未送信を解消してください");return false;}return true;}
 private String currentSafe(int tab){return tabs.get(tab).isEmpty()?"":ThreadLocation.safe(tab,tabs.get(tab).get(tabs.get(tab).size()-1).getUrl());}
 private void checkRoomLoaded(){
  if(clearing||isFinishing()||isDestroyed())return;
  if(loadingRoom&&arenaOpen&&restoreProbe==null){restoreProbe=new RestoreProbe();restoreProbe.next(members()[0]); }
  if(!loadingRoom&&bootstrap==null&&live==null&&roomId.isEmpty()){
   JSONObject existing=findPair(pairKey());if(existing!=null){roomId=existing.optString("id");saveCatalog();}
   else if(catalog.length()==0&&!pairKey().isEmpty()){registerRoom("既存の会話",currentUrls(),roomMask);}
  }
 }

 private final class RestoreProbe{
  final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
  final long deadline=android.os.SystemClock.elapsedRealtime()+45000L;
  final int[] stable=new int[NAMES.length];
  boolean active(){return restoreProbe==this&&loadingRoom&&arenaOpen&&!isFinishing()&&!isDestroyed();}
  void later(int t,long ms){handler.postDelayed(()->{if(active())next(t);},ms);}
  void fail(String why){if(!active())return;restoreProbe=null;loadingRoom=false;restoreBlocked=true;lastAutoOutcome="復元確認失敗: "+why+" / ARENA一覧から再切替";logRelay(lastAutoOutcome);refreshArena();}
  void next(int t){
   if(!active())return;
   if(android.os.SystemClock.elapsedRealtime()>=deadline){fail(displayName(t));return;}
   if(!wantedReady()){java.util.Arrays.fill(stable,0);later(members()[0],1000);return;}
   select(t);
   WebView v=current();String url=v.getUrl();
   handler.postDelayed(()->{
    if(!active())return;
    if(!top(t,v)||selected!=t||!java.util.Objects.equals(url,v.getUrl())){stable[t]=0;later(t,1000);return;}
    final boolean[] done={false};
    Runnable timeout=()->{if(!done[0]&&active()){done[0]=true;stable[t]=0;later(t,1000);}};
    handler.postDelayed(timeout,5000);
    trackedEval(t,v,"RESTORE",RelayScripts.restoreProbe(t),value->{
     if(done[0]||!active())return;done[0]=true;handler.removeCallbacks(timeout);
     if(!top(t,v)||!java.util.Objects.equals(url,v.getUrl())||!wanted[t].equals(currentSafe(t))){stable[t]=0;later(t,1000);return;}
     JSONObject q=relayResult(value);String state=q.optString("status");
     logRelay("RESTORE "+displayName(t)+" / "+state+" / turns="+q.optInt("turns",-1)+" / last="+q.optString("lastRole","unknown"));
     if(!"restored".equals(state)){stable[t]=0;later(t,1000);return;}
     if(++stable[t]<2){later(t,700);return;}
     int pos=Participants.index(roomMask,t);int[] ais=members();if(pos+1<ais.length){later(ais[pos+1],100);return;}
     if(!wantedReady()){java.util.Arrays.fill(stable,0);later(ais[0],1000);return;}
     restoreProbe=null;loadingRoom=false;restoreBlocked=false;lastAutoOutcome="復元完了";logRelay("RESTORE 全参加AIの会話DOM確認完了");refreshArena();
    });
   },400);
  }
 }
 private void registerRoom(String name,String[] input,int mask){
  if(!Participants.valid(mask)){tell("2体以上を選択");return;}
  String[] urls={"","","","","",""};for(int i:Participants.tabs(mask)){urls[i]=ThreadLocation.safe(i,input[i]);if(urls[i].isEmpty()){tell(displayName(i)+" の復元可能な会話が必要");return;}}
  String key=Participants.key(mask,urls);
  JSONObject existing=findPair(key);
  BrowserActivity other=existing==null?null:slotForRoom(existing.optString("id"));
  if(other!=null&&other!=this){tell("別の実行枠で開いているARENAです");return;}
  if(!arenaRuns.canClaim(key,runThreadKeys(mask,urls))){tell("別ARENAと会話スレッドが重複しています");return;}
  restoreBlocked=false;roomMask=mask;
  if(existing!=null){roomId=existing.optString("id");saveCatalog();refreshArena();return;}
  try{JSONObject o=new JSONObject().put("id",java.util.UUID.randomUUID().toString()).put("name",name).put("mask",mask).put("key",key);for(int ai:members())o.put(roomField(ai),urls[ai]);catalog.put(o);roomId=o.optString("id");saveCatalog();refreshArena();}catch(JSONException e){tell("ARENA保存失敗");}
 }
 private void registerCurrent(){
  if(loadingRoom){tell("復元完了後に登録してください");return;}
  int[] ais={0,1,3,4,5};String[] labels={"ChatGPT","モガドール","Grok","DeepSeek","Claude"};boolean[] checks={Participants.has(roomMask,0),Participants.has(roomMask,1),Participants.has(roomMask,3),Participants.has(roomMask,4),Participants.has(roomMask,5)};
  new AlertDialog.Builder(this).setTitle("登録する参加AI").setMultiChoiceItems(labels,checks,(d,i,c)->checks[i]=c).setNegativeButton("取消",null).setPositiveButton("次へ",(d,i)->{
   int mask=0;for(int j=0;j<ais.length;j++)if(checks[j])mask|=1<<ais[j];if(!Participants.valid(mask)){tell("2体以上を選択");return;}
   final int chosen=mask;String[] urls={"","","","","",""};for(int ai:Participants.tabs(chosen))urls[ai]=currentSafe(ai);nameDialog("現在のスレッドを登録","新しいARENA",name->{if(loadingRoom||live!=null||bootstrap!=null)return;for(int ai:Participants.tabs(chosen))if(!urls[ai].equals(currentSafe(ai))){tell("登録対象が変化しました");return;}registerRoom(name,urls,chosen);});
  }).show();
 }
 private void roomsMenu(){
  ArrayList<String> names=new ArrayList<>(),ids=new ArrayList<>();
  for(int i=0;i<catalog.length();i++){JSONObject o=catalog.optJSONObject(i);if(o!=null){String id=o.optString("id");BrowserActivity a=slotForRoom(id);ids.add(id);names.add((roomId.equals(id)?"● ":"○ ")+o.optString("name")+" ["+Integer.bitCount(maskOf(o))+"AI] / "+(a==null?"停止中":a.slotStatus()));}}
  names.add("＋ 現在のスレッドを登録");names.add("名前変更 / 削除");names.add("旧手動履歴");names.add("作成途中のスレッドを復元");
  new AlertDialog.Builder(this).setTitle("ARENA一覧 / 稼働 "+runningCount()).setItems(names.toArray(new String[0]),(d,i)->{
   if(i<ids.size()){JSONObject o=findRoom(ids.get(i));if(o!=null)openRoom(o);}
   else if(i==ids.size()){if(!idleRoom()||live!=null){tell("停止後に登録してください");return;}registerCurrent();}
   else if(i==ids.size()+1)manageRoom();
   else if(i==ids.size()+2&&live==null&&bootstrap==null)startActivityForResult(new Intent(this,ArenaActivity.class),101);
   else if(i==ids.size()+3&&idleRoom()){stopLive("途中スレッド復元");android.content.SharedPreferences pref=getSharedPreferences("arena_catalog",MODE_PRIVATE);int mask=pref.getInt("partial_mask",Participants.LEGACY);if(!Participants.valid(mask))mask=Participants.LEGACY;String[] urls={"","","","","",""};boolean any=false;for(int ai:Participants.tabs(mask)){urls[ai]=ThreadLocation.safe(ai,pref.getString("partial_"+ai,""));any|=!urls[ai].isEmpty();}if(!any){tell("作成途中の記録なし");return;}roomId="";roomMask=mask;saveCatalog();loadingRoom=false;replaceMembers(urls);showArena(false);tell("作成済みスレッドを開きました。残りを手動で作成・登録してください");}
  }).setNegativeButton("閉じる",null).show();
 }
 private void nameDialog(String title,String initial,java.util.function.Consumer<String> cb){
  EditText input=new EditText(this);input.setSingleLine(true);input.setText(initial);
  new AlertDialog.Builder(this).setTitle(title).setView(input).setNegativeButton("取消",null).setPositiveButton("決定",(d,i)->{String name=input.getText().toString().trim();if(name.isEmpty()||name.length()>60){tell("名前は1〜60文字");return;}cb.accept(name);}).show();
 }
 private void manageRoom(){
  if(!idleRoom()||live!=null){tell("停止後に操作してください");return;}
  BrowserActivity other=peer();if(other!=null&&other.bootstrap!=null){tell("別ARENA作成中は変更できません");return;}
  JSONObject o=findRoom(roomId);if(o==null){tell("登録済みARENAを選択してください");return;}
  new AlertDialog.Builder(this).setTitle(o.optString("name")).setItems(new String[]{"名前変更","登録・ローカル履歴を削除"},(d,i)->{
   if(i==0)nameDialog("名前変更",o.optString("name"),name->{try{o.put("name",name);saveCatalog();refreshArena();}catch(JSONException e){tell("変更失敗");}});
   else new AlertDialog.Builder(this).setMessage("AIサービス側のスレッドは削除しません。").setNegativeButton("取消",null).setPositiveButton("削除",(x,y)->{for(int j=0;j<catalog.length();j++)if(catalog.optJSONObject(j)==o){catalog.remove(j);break;}getSharedPreferences("live_arena",MODE_PRIVATE).edit().remove(o.optString("key")).apply();getSharedPreferences("relay_resume_v1",MODE_PRIVATE).edit().remove(o.optString("key")).apply();getSharedPreferences("mention_rules_v3",MODE_PRIVATE).edit().remove(o.optString("key")).apply();getSharedPreferences("owned_draft_v1",MODE_PRIVATE).edit().remove(o.optString("key")).apply();roomId="";saveCatalog();arenaRenderedKey="";renderArena(true);refreshArena();}).show();
  }).show();
 }
 private void switchRoom(JSONObject o){
  if(!idleRoom()||live!=null||bootstrap!=null)return;attachments.clear();stopRelay("ARENA切替");roomId=o.optString("id");saveCatalog();arenaDraft.setText("");
  roomMask=maskOf(o);java.util.Arrays.fill(wanted,"");for(int ai:members())wanted[ai]=o.optString(roomField(ai));loadingRoom=true;restoreBlocked=false;
  replaceMembers(wanted.clone());lastAutoOutcome="スレッド切替中";showArena(true);checkRoomLoaded();refreshArena();
 }
 private String[] newUrls(){return new String[]{"",ThreadLocation.MUSE_NEW,"","","",ThreadLocation.CLAUDE_NEW};}
 private void replaceMembers(String[] urls){
  restoreProbe=null;restoreBlocked=false;frame.removeAllViews();
  for(int i=0;i<NAMES.length;i++){ArrayList<WebView> old=new ArrayList<>(tabs.get(i));tabs.get(i).clear();for(WebView v:old){v.stopLoading();detach(v);v.destroy();}restored[i]=Participants.has(roomMask,i)&&urls[i]!=null?urls[i]:"";getPreferences(MODE_PRIVATE).edit().putString("thread"+i,ThreadLocation.safe(i,restored[i])).apply();states[i]="未読込";}
  for(int i:members())ensureTab(i);select(members()[0]);
 }
 private void arenaSettings(){
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(24,8,24,8);
  Spinner count=new Spinner(this);String unit=members().length==2?"往復":"周";String[] labels={"3"+unit,"5"+unit,"10"+unit,"20"+unit,"任意","無制限（STOPまで）"};
  count.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));count.setSelection(rounds==0?5:rounds==3?0:rounds==5?1:rounds==10?2:rounds==20?3:4);box.addView(count);
  EditText custom=new EditText(this);custom.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);custom.setHint("任意 1〜1000"+unit);custom.setText(rounds>0?Integer.toString(rounds):"3");box.addView(custom);
  Spinner start=new Spinner(this);start.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,java.util.Arrays.stream(members()).mapToObj(ai->displayName(ai)+"から開始").toArray(String[]::new)));final int[] startMembers=members();start.setSelection(Math.max(0,Participants.index(roomMask,effectiveStart())));box.addView(start);
  CheckBox scroll=new CheckBox(this);scroll.setText("自動スクロール");scroll.setChecked(autoScroll);box.addView(scroll);
  new AlertDialog.Builder(this).setTitle("次のSTARTの設定").setView(box).setNegativeButton("取消",null).setPositiveButton("保存",(d,i)->{int pos=count.getSelectedItemPosition(),n=3;try{n=pos==5?0:pos==4?Integer.parseInt(custom.getText().toString()):new int[]{3,5,10,20}[pos];}catch(Exception e){tell("回数が不正");return;}if(n<0||n>1000||pos==4&&n==0){tell("1〜1000往復");return;}rounds=n;startAI=startMembers[start.getSelectedItemPosition()];autoScroll=scroll.isChecked();getPreferences(MODE_PRIVATE).edit().putInt("rounds",rounds).putInt("start_ai",startAI).putBoolean("auto_scroll",autoScroll).apply();refreshArena();}).show();
 }
 private void exportHistory(){
  JSONArray a=history(activePair());StringBuilder sb=new StringBuilder();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)sb.append(o.optString("author")).append(" / ").append(new java.util.Date(o.optLong("time"))).append("\n").append(o.optString("body")).append("\n").append(ArenaHistory.detail(o.optInt("targets"),o.optInt("posted"))).append("\n").append(DeliveryEngine.detail(o)).append("\n\n");}
  String text=sb.toString();if(text.isEmpty()){tell("履歴なし");return;}
  new AlertDialog.Builder(this).setTitle("履歴出力").setItems(new String[]{"コピー","テキストファイルに保存"},(d,i)->{if(i==0)copyInspection(text);else{exportText=text;try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"COLOSSEUM-"+System.currentTimeMillis()+".txt"),715);}catch(Exception e){tell("保存画面を開けません");}}}).show();
 }
 private boolean saveHistory(String key,JSONArray a){return saveHistory(key,a,false);}
 private boolean saveHistory(String key,JSONArray a,boolean museProbe){
  if(key.isEmpty())return false;
  long start=android.os.SystemClock.elapsedRealtime();
  boolean saved=getSharedPreferences("live_arena",MODE_PRIVATE).edit().putString(key,a.toString()).commit();
  long stored=android.os.SystemClock.elapsedRealtime();
  boolean render=saved&&arenaOpen&&key.equals(activePair());
  if(render)renderArena(autoScroll);
  if(museProbe)logRelay("MUSE DIAG COMMIT / saved="+saved+" / saveMs="+(stored-start)+" / rendered="+render+" / renderMs="+(android.os.SystemClock.elapsedRealtime()-stored)+" / foreground="+activityForeground);
  if(!saved)tell("履歴保存失敗");return saved;
 }
 private void reserveHistory(String key,String id,String author,String body,int mask){if(key.isEmpty())return;JSONArray a=history(key);try{ArenaHistory.reserve(a,id,author,body,mask,System.currentTimeMillis());saveHistory(key,a);}catch(JSONException e){tell("履歴保存失敗");}}
 private void addTarget(String key,String id,int to){if(id.isEmpty())return;JSONArray a=history(key);try{ArenaHistory.target(a,id,to);saveHistory(key,a);}catch(JSONException e){tell("履歴保存失敗");}}
 private void markPosted(String key,String id,int to){if(id.isEmpty())return;JSONArray a=history(key);try{ArenaHistory.post(a,id,to);saveHistory(key,a);}catch(JSONException e){tell("既読保存失敗");}}
 private void stopHistory(String key,String id){if(id.isEmpty())return;JSONArray a=history(key);try{ArenaHistory.stop(a,id);saveHistory(key,a);}catch(JSONException e){tell("履歴保存失敗");}}

 private String displayName(int tab){return tab==0?"ChatGPT":tab==1?"モガドール":NAMES[tab];}
 private void rememberThread(int tab,WebView v,String url){
  if(clearing||tabs.get(tab).isEmpty()||tabs.get(tab).get(0)!=v)return;
  String safe=ThreadLocation.safe(tab,url);
  if(!safe.isEmpty()&&!safe.equals(restored[tab])){
   restored[tab]=safe;getPreferences(MODE_PRIVATE).edit().putString("thread"+tab,safe).apply();
  }
  checkRoomLoaded();refreshArena();
 }
 private String pairKey(){
  String[] key={"","","","","",""};
  for(int i:members()){
   if(tabs.get(i).isEmpty())return "";
   WebView v=tabs.get(i).get(tabs.get(i).size()-1);
   String url=v.getUrl();
   String actual=url==null?restored[i]:url;
   key[i]=ThreadLocation.safe(i,actual);
   if(key[i].isEmpty()&&ThreadLocation.liveOnly(i,actual))key[i]=actual;
   if(key[i].isEmpty())return "";
  }
  return Participants.key(roomMask,key);
 }
 private String activePair(){if(live!=null)return live.pair;if(loadingRoom){JSONObject room=findRoom(roomId);return room==null?"":room.optString("key");}return pairKey();}
 private JSONArray history(String key){
  if(key.isEmpty())return new JSONArray();
  try{return ArenaHistory.mergeLegacy(new JSONArray(getSharedPreferences("live_arena",MODE_PRIVATE).getString(key,"[]")));}catch(JSONException e){return new JSONArray();}
 }
 private void appendHistory(String key,String author,String body,String mode,String id){
  if(key.isEmpty())return;
  JSONArray a=history(key);
  for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item!=null&&id.equals(item.optString("id")))return;}
  try{
   a.put(new JSONObject().put("author",author).put("body",body).put("mode",mode).put("id",id).put("time",System.currentTimeMillis()));
   saveHistory(key,a);
  }catch(JSONException e){tell("履歴保存失敗");}
 }
 private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 private Button compactButton(String text,String description,Runnable action){
  Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setTextSize(13);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(5),0,dp(5),0);b.setContentDescription(description);b.setOnClickListener(v->{if(!clearing)action.run();});return b;
 }
 private void arenaMenu(View anchor){
  PopupMenu m=new PopupMenu(this,anchor);
  String[] names={"ARENA一覧","新規ARENA","BROWSER","設定","履歴出力","中継ログ","最新へ",autoScroll?"自動スクロール OFF":"自動スクロール ON","操作説明","全ARENA STOP","この実行枠を閉じる"};
  for(int i=0;i<names.length;i++)m.getMenu().add(0,i,0,names[i]);
  m.setOnMenuItemClickListener(item->{switch(item.getItemId()){
   case 0:roomsMenu();break;
   case 1:newRoom();break;
   case 2:if(bootstrap!=null)tell("新規作成をSTOPしてから開いてください");else showArena(false);break;
   case 3:arenaSettings();break;
   case 4:exportHistory();break;
   case 5:showRelayLog();break;
   case 6:arenaScroll.post(()->arenaScroll.fullScroll(View.FOCUS_DOWN));break;
   case 7:autoScroll=!autoScroll;getPreferences(MODE_PRIVATE).edit().putBoolean("auto_scroll",autoScroll).apply();tell(autoScroll?"自動スクロール ON":"自動スクロール OFF");break;
   case 8:new AlertDialog.Builder(this).setTitle("ARENAの操作").setMessage("上部のARENA名で一覧。稼働中でも別ARENAを開けます（試験は2枠）。STOPはこのARENAのみ、⋮の全ARENA STOPと通知のSTOP ALLは全停止。新規作成・添付は従来どおり。").setPositiveButton("閉じる",null).show();break;
    case 9:stopAllSlots();break;
    case 10:if(peer()==null){tell("別の実行枠は開いていません");}else if(busySlot()){tell("停止・未送信解消後に閉じてください");}else finish();break;
  }return true;});m.show();
 }
 private void buildArena(){
  arenaPanel=new LinearLayout(this);arenaPanel.setOrientation(1);arenaPanel.setBackgroundColor(Color.rgb(21,23,30));arenaPanel.setClickable(true);
  arenaPanel.setPadding(dp(6),dp(2),dp(6),dp(2));
  LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
  roomTitle=label("",16);roomTitle.setSingleLine(true);roomTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);roomTitle.setGravity(Gravity.CENTER_VERTICAL);roomTitle.setPadding(dp(7),0,0,0);roomTitle.setContentDescription("ARENA一覧を開く");roomTitle.setOnClickListener(v->roomsMenu());header.addView(roomTitle,new LinearLayout.LayoutParams(0,dp(44),1));
  Button add=compactButton("＋","新規ARENA",()->newRoom());header.addView(add,new LinearLayout.LayoutParams(dp(44),dp(44)));
  Button menu=compactButton("⋮","ARENAメニュー",()->{});menu.setOnClickListener(v->arenaMenu(v));header.addView(menu,new LinearLayout.LayoutParams(dp(44),dp(44)));
  arenaPanel.addView(header);
  arenaState=label("",11);arenaState.setMaxLines(2);arenaState.setEllipsize(android.text.TextUtils.TruncateAt.END);arenaState.setPadding(dp(7),0,dp(7),dp(4));arenaState.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("状態詳細").setMessage(arenaState.getText()).setPositiveButton("閉じる",null).show());arenaPanel.addView(arenaState);
  arenaScroll=new ScrollView(this);arenaScroll.setFillViewport(true);arenaMessages=new LinearLayout(this);arenaMessages.setOrientation(1);arenaScroll.addView(arenaMessages);arenaPanel.addView(arenaScroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout controls=new LinearLayout(this);
  arenaStart=compactButton("▶ START","自動会話開始",()->startLive());controls.addView(arenaStart,new LinearLayout.LayoutParams(0,dp(42),1));
  arenaPause=compactButton("PAUSE","自動会話一時停止・再開",()->{if(live==null)return;live.pauseRequested=!live.pauseRequested;live.update(live.pauseRequested?"一時停止予約":"再開");if(live.atBoundary)live.advance();});controls.addView(arenaPause,new LinearLayout.LayoutParams(0,dp(42),1));
  Button stop=compactButton("■ STOP","このARENAの会話・新規作成停止",()->{if(bootstrap!=null)finishBootstrap("手動停止");else {artifactCapture.cancel("手動停止");cancelAttachmentTrial();stopLive("手動停止");}});controls.addView(stop,new LinearLayout.LayoutParams(0,dp(42),1));arenaPanel.addView(controls);
  attachmentLabel=label("",11);attachmentLabel.setVisibility(View.GONE);attachmentLabel.setOnClickListener(v->attachmentMenu());arenaPanel.addView(attachmentLabel);
  LinearLayout compose=new LinearLayout(this);compose.setGravity(Gravity.BOTTOM);
  Button paper=compactButton("＋","添付ファイル",()->attachmentMenu());compose.addView(paper,new LinearLayout.LayoutParams(dp(40),dp(48)));
  arenaTarget=new Spinner(this);arenaTarget.setContentDescription("発言先");
  ArrayAdapter<String> targets=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"通常（添付ALL）","ChatGPT","モガドール"});targets.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);arenaTarget.setAdapter(targets);compose.addView(arenaTarget,new LinearLayout.LayoutParams(dp(102),dp(48)));
  arenaDraft=new EditText(this);arenaDraft.setTextColor(Color.WHITE);arenaDraft.setHintTextColor(0xffaab0bc);arenaDraft.setTextSize(15);arenaDraft.setHint("YOUとして発言");arenaDraft.setMinLines(1);arenaDraft.setMaxLines(4);arenaDraft.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);compose.addView(arenaDraft,new LinearLayout.LayoutParams(0,-2,1));
  arenaSend=compactButton("送信","発言・予約",()->submitHuman());compose.addView(arenaSend,new LinearLayout.LayoutParams(dp(58),dp(48)));arenaPanel.addView(compose);
  shell.addView(arenaPanel,new FrameLayout.LayoutParams(-1,-1));arenaPanel.setVisibility(View.GONE);buildCreationPanel();
 }

 private void buildCreationPanel(){
  creationPanel=new LinearLayout(this);creationPanel.setOrientation(1);creationPanel.setGravity(Gravity.TOP);creationPanel.setPadding(dp(20),dp(12),dp(20),dp(12));creationPanel.setBackgroundColor(Color.rgb(21,23,30));creationPanel.setClickable(true);
  creationTitle=label("新規ARENAを作成中",22);creationPanel.addView(creationTitle);
  ScrollView stepsScroll=new ScrollView(this);creationSteps=label("",15);creationSteps.setLineSpacing(dp(3),1f);stepsScroll.addView(creationSteps);creationPanel.addView(stepsScroll,new LinearLayout.LayoutParams(-1,0,1));
  creationProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);creationProgress.setMax(7);creationPanel.addView(creationProgress,new LinearLayout.LayoutParams(-1,dp(12)));
  creationElapsed=label("",14);creationPanel.addView(creationElapsed);
  creationDetail=label("",13);creationDetail.setTextColor(0xffb9c2d0);creationPanel.addView(creationDetail);
  Button stop=compactButton("中止","新規ARENA作成を中止",()->finishBootstrap("手動停止"));creationPanel.addView(stop,new LinearLayout.LayoutParams(-1,dp(48)));
  shell.addView(creationPanel,new FrameLayout.LayoutParams(-1,-1));creationPanel.setVisibility(View.GONE);
 }
 private void renderCreation(){
  if(creationPanel==null)return;
  Bootstrap job=bootstrap;
  if(job==null||!arenaOpen){creationPanel.setVisibility(View.GONE);return;}
  creationPanel.setVisibility(View.VISIBLE);
  creationTitle.setText("新規ARENAを作成中");
  ArrayList<String> stepsList=new ArrayList<>();for(int ai:job.ais)stepsList.add(displayName(ai)+" 新規画面確認");for(int ai:job.ais){stepsList.add(displayName(ai)+" 初回送信");stepsList.add(displayName(ai)+" 回答・URL確認");}stepsList.add("ARENA・履歴保存");String[] names=stepsList.toArray(new String[0]);creationProgress.setMax(job.total());
  StringBuilder steps=new StringBuilder();for(int i=0;i<names.length;i++){if(i>0)steps.append('\n');steps.append(i<job.stage?"✓  ":i==job.stage?"●  ":"○  ").append(names[i]);}
  creationSteps.setText(steps.toString());creationProgress.setProgress(job.stage);
  long seconds=(android.os.SystemClock.elapsedRealtime()-job.began)/1000L;
  creationElapsed.setText(job.stage+" / "+job.total()+"  ·  経過 "+seconds+" 秒");
  creationDetail.setText(job.name+"\n"+job.status+"\n画面を離れても常駐サービスで継続（アプリ終了時は停止）");
 }
 private void showArena(boolean show){cancelTapInspection();
  if(arenaPanel==null)return;if(!show&&directImageRun!=null){tell("ファイル添付中。STOPで中止できます");return;}arenaOpen=show;arenaPanel.setVisibility(show?View.VISIBLE:View.GONE);if(!show&&creationPanel!=null)creationPanel.setVisibility(View.GONE);
  getPreferences(MODE_PRIVATE).edit().putBoolean("arena_open",show).apply();
  if(show){checkRoomLoaded();refreshArena();renderArena(true);}else restoreProbe=null;
 }
 private void refreshArena(){
  if(arenaState==null)return;
  if(attachments.selected()&&!attachments.valid()){attachments.note("PICK clear reason=scope_changed");attachments.clear();if(directImageRun!=null)directImageRun.fail("添付対象の状態変更");else if(!directBlocked)resetAttachmentSequence();}refreshAttachment();
  String key=activePair();
  String msg=bootstrap!=null?bootstrap.status:loadingRoom?"スレッド切替中・会話を確認中":live==null?(lastAutoOutcome.startsWith("新規作成停止:")?lastAutoOutcome:key.isEmpty()?"BROWSERで参加AIの会話を開いてください":lastAutoOutcome+" / STARTまたは発言"):autoStatus.getText().toString();
  JSONObject room=findRoom(roomId);roomTitle.setText((room==null?"ARENA 未登録":room.optString("name"))+" · "+members().length+"AI / 稼働"+runningCount()+" ▾");
  msg=(rounds==0?"無制限":rounds+(members().length==2?"往復":"周"))+" · "+displayName(effectiveStart())+" / "+msg;
  if(live==null&&!loadingRoom&&bootstrap==null&&!roomMatches()&&!restoreBlocked)msg+=" / 別スレッドを表示中・登録または切替";
  if(live!=null&&(live.queue.pending()||live.pendingHumans.length()>0))msg+=" / YOU予約あり";
  if(live!=null&&live.pauseRequested)msg+=" / PAUSE予約";
  if(!key.isEmpty()&&live==null&&!loadingRoom){for(int i:members()){if(tabs.get(i).isEmpty())continue;String u=tabs.get(i).get(tabs.get(i).size()-1).getUrl();if(u!=null&&ThreadLocation.safe(i,u).isEmpty())msg+=" / "+displayName(i)+" 復元未対応";}}
  if(live==null&&bootstrap==null&&!loadingRoom&&!key.isEmpty()&&roomMatches()){
   JSONObject checkpoint=relayCheckpoint(key);String phase=checkpoint.optString("phase");
   if("ended".equals(phase))msg="@STOP 議論終了 / YOUの新規発言から開始";
   else if("human_wait".equals(phase)){int requester=checkpoint.optInt("humanWaitFrom",-1);msg="@YOU "+(Participants.has(roomMask,requester)?displayName(requester)+"から回答要求":"人間の回答要求")+" / 発言またはSTART";}
  }
  if(restoreBlocked)msg=lastAutoOutcome;
  if(targetMask!=roomMask){targetMask=roomMask;ArrayList<String> labels=new ArrayList<>();labels.add("通常（添付ALL）");for(int ai:members())labels.add(displayName(ai));ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);arenaTarget.setAdapter(adapter);}
  if(directImageRun!=null)msg="ファイル一括添付 / "+directImageRun.stage;else if(directBlocked)msg=lastAutoOutcome+" / 公式画面を確認して添付解除";
  if(live==null&&bootstrap==null&&!loadingRoom&&!key.isEmpty()&&roomMatches()){
   JSONObject checkpoint=relayCheckpoint(key);
   if("human_wait".equals(checkpoint.optString("phase"))){String wait=key+":"+checkpoint.optString("latestKey");int requester=checkpoint.optInt("humanWaitFrom",-1);
    if(!wait.equals(shownHumanWait)){shownHumanWait=wait;if(Participants.has(roomMask,requester)&&!attachments.busy())arenaTarget.setSelection(Participants.index(roomMask,requester)+1);}
   }else shownHumanWait="";
  }else shownHumanWait="";
  arenaDraft.setEnabled(directImageRun==null);arenaTarget.setEnabled(directImageRun==null);
  arenaState.setText(msg);renderCreation();arenaStart.setEnabled(!attachments.busy()&&live==null&&bootstrap==null&&!loadingRoom&&!key.isEmpty()&&roomMatches());arenaPause.setEnabled(live!=null);
  arenaPause.setText(live!=null&&live.pauseRequested?"RESUME":"PAUSE");
  arenaSend.setEnabled((!attachments.busy()||imageSendAllowed()||directImageAllowed())&&directImageRun==null&&bootstrap==null&&!loadingRoom&&!key.isEmpty()&&roomMatches()&&(live==null||arenaTarget.getSelectedItemPosition()==0||!live.queue.pending()));
  if(arenaOpen&&!key.equals(arenaRenderedKey))renderArena(true);
 }
 private void renderArena(boolean scrollEnd){
  if(arenaMessages==null)return;
  String key=activePair();arenaRenderedKey=key;int oldY=arenaScroll.getScrollY();arenaMessages.removeAllViews();
  JSONArray a=history(key);
  if(a.length()==0)arenaMessages.addView(label("このスレッド組の記録はまだありません。",13));
  for(int i=Math.max(0,a.length()-200);i<a.length();i++){
   JSONObject e=a.optJSONObject(i);if(e==null)continue;
   LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setBackgroundColor(0xff252936);
   boolean human="YOU".equals(e.optString("author"));card.setBackgroundColor(human?0xff30463e:"ChatGPT".equals(e.optString("author"))?0xff263345:"Grok".equals(e.optString("author"))?0xff39372b:"DeepSeek".equals(e.optString("author"))?0xff263f49:"Claude".equals(e.optString("author"))?0xff503b30:0xff382f45);
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(human?44:3,4,human?3:28,4);arenaMessages.addView(card,lp);
   String time=new java.text.SimpleDateFormat("HH:mm",java.util.Locale.JAPAN).format(new java.util.Date(e.optLong("time")));
   TextView name=label(e.optString("author")+"  /  "+time+"  /  "+e.optString("mode"),12);
   name.setTextColor("YOU".equals(e.optString("author"))?0xffb4e6ac:0xffa8bdff);card.addView(name);
   String message=e.optString("body");TextView text=label(message,16);
   if(MentionRouting.targets(message,roomMask,MentionRouting.author(e.optString("author")))!=0||!human&&MentionRouting.control(message)!=MentionRouting.NONE){
    android.text.SpannableString span=new android.text.SpannableString(message);int end=message.length();while(end>0&&Character.isWhitespace(message.charAt(end-1)))end--;int start=message.lastIndexOf('\n',Math.max(0,end-1))+1;
    if(start<end)span.setSpan(new android.text.style.ForegroundColorSpan(0xff8ed8ff),start,end,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    text.setText(span);
   }
   text.setTextIsSelectable(true);card.addView(text);
   int control=e.optInt("routeControl");
   if(!human&&control!=MentionRouting.NONE){TextView marker=label(control==MentionRouting.STOP?"@STOP 議論終了要求":"@YOU 人間への回答要求",11);marker.setTextColor(control==MentionRouting.STOP?0xffffb4a4:0xffefcf80);card.addView(marker);}
   int targets=e.optInt("targets",0),posted=e.optInt("posted",0);int shared=MentionRouting.shared(e)&roomMask;int pending=MentionRouting.pendingMask(e,roomMask),cancelled=e.optInt("routeCancelled")&~posted&roomMask;
   TextView known=label("共有済み "+Integer.bitCount(shared)+"/"+members().length+(pending!=0?" / メンション待ち "+Integer.bitCount(pending):"")+(cancelled!=0?" / 配送終了 "+Integer.bitCount(cancelled):""),11);known.setTextColor(0xffa0aabd);card.addView(known);
   String deliverySummary=DeliveryEngine.summary(e);
   if(!deliverySummary.isEmpty()){TextView tracked=label(deliverySummary,11);tracked.setTextColor(0xffb4d2c3);card.addView(tracked);}
   if(targets==0&&!human){int author= MentionRouting.author(e.optString("author"));int others=shared&~(author<0?0:1<<author);TextView waiting=label(pending!=0?"メンション配送待ち":others!=0?"文脈共有済み":MentionRouting.closed(e)||cancelled!=0?"旧配送要求終了":"未共有（発言待ち）",11);waiting.setTextColor(0xffa0aabd);card.addView(waiting);}
   if(targets!=0){TextView receipt=label("既読 "+Integer.bitCount(posted&targets)+(e.optBoolean("stopped")?" / 停止・未確認あり":""),11);receipt.setTextColor(0xffb4d2c3);card.addView(receipt);receipt.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("投稿確認").setMessage(ArenaHistory.detail(targets,posted)).setPositiveButton("閉じる",null).show());}
  }
  if(scrollEnd)arenaScroll.post(()->arenaScroll.fullScroll(View.FOCUS_DOWN));else arenaScroll.post(()->arenaScroll.scrollTo(0,oldY));
 }

 private String attachmentScope(){
  if(clearing||relaying||live!=null||bootstrap!=null||loadingRoom||pendingDraft!=null||roomMask!=Participants.LEGACY||!roomMatches())return "";
  String pair=pairKey();if(pair.isEmpty())return "";
  StringBuilder scope=new StringBuilder(pair);
  for(int tab=0;tab<2;tab++){
   if(tabs.get(tab).isEmpty())return "";String url=tabs.get(tab).get(tabs.get(tab).size()-1).getUrl();
   if(url==null||!relayOrigin(tab,url)||ThreadLocation.safe(tab,url).isEmpty())return "";scope.append('\n').append(url);
  }
  return scope.toString();
 }
 private void refreshAttachment(){
  if(attachmentLabel==null)return;
  attachmentLabel.setVisibility(attachments.selected()?View.VISIBLE:View.GONE);
  attachmentLabel.setText(attachments.selected()?"添付： "+attachments.name()+" / "+(directImageRun!=null||directDeliveredMask!=0?"受け渡し "+Integer.bitCount(directDeliveredMask):"プレビュー検出 "+Integer.bitCount(imageReadyMask))+"/2（タップで操作）":"");
 }
 private void attachmentMenu(){
  if(directImageRun!=null){tell("ファイル添付中。STOPで中止できます");return;}if(inspecting||attachmentScope().isEmpty()){tell("ChatGPT・モガドールのARENAで停止中に使用してください");return;}
  if(!attachments.selected()){resetAttachmentSequence();java.util.Arrays.fill(lastAttachmentBaseline,"");attachments.pick();return;}
  new AlertDialog.Builder(this).setTitle("添付検証 / "+attachments.name()).setItems(new String[]{"ChatGPTを開く","モガドールを開く","別ファイルを選択","添付を解除","両AIへ順次添付（試験）"},(d,i)->{
   if(i==3){attachments.clear();resetAttachmentSequence();refreshArena();return;}if(!attachments.valid()){attachments.clear();resetAttachmentSequence();refreshArena();return;}
   if(i==2){if(attachments.handed(0)||attachments.handed(1)){tell("既存添付を公式画面から削除し、添付解除してから選び直してください");return;}if(attachmentAttemptActive||attachments.chooserPending()){tell("添付要求を終了してください");return;}resetAttachmentSequence();attachments.pick();return;}if(i==4){beginAttachmentSequence();return;}select(i);showArena(false);tell("公式画面の添付ボタンを押して選択済みファイルを渡してください");
  }).setNegativeButton("閉じる",null).show();
 }

 private void resetAttachmentSequence(){DirectImageRun old=directImageRun;directImageRun=null;if(old!=null)old.cleanup();directBlocked=false;attachmentTicket++;attachmentAttemptActive=false;attachmentSequence=-1;attachmentVerified=0;imageReadyMask=0;directDeliveredMask=0;attachmentStage="";java.util.Arrays.fill(attachmentBaseline,"");}
 private void cancelAttachmentTrial(){if(!attachments.busy()&&!attachmentAttemptActive)return;if(directImageRun!=null){flight.record("DIRECT STOP manual_stop");attachments.note("DIRECT STOP manual_stop");}attachments.note("PICK clear reason=manual_stop");resetAttachmentSequence();attachments.clear();refreshArena();tell("添付試験停止。公式画面に残った添付・下書きを確認してください");}
 private boolean attachmentChooserGuard(int tab,WebView w,String url){
  String reason=tab<0||tab>1?"unsupported":arenaOpen?"arena_open":!activityForeground?"background":selected!=tab?"wrong_tab":!top(tab,w)?"wrong_view":url==null||!url.equals(w.getUrl())||!relayOrigin(tab,url)?"origin_or_url":attachmentSequence>=0&&attachmentSequence!=tab?"sequence_target_"+attachmentSequence:attachmentSequence>=0&&attachmentBaseline[tab].isEmpty()?"baseline_pending":"";
  if(!reason.isEmpty()){attachments.note("GUARD "+displayName(tab)+" "+reason);tell("添付不可: "+reason);return false;}return true;
 }
 private boolean attachmentView(int tab,WebView w,String url){
  return tab>=0&&tab<2&&!arenaOpen&&activityForeground&&!isFinishing()&&!isDestroyed()&&selected==tab&&top(tab,w)&&url!=null&&url.equals(w.getUrl())&&relayOrigin(tab,url)&&attachments.valid();
 }
 private void beginAttachmentSequence(){
  if(!attachments.valid()||attachments.chooserPending()||inspecting||attachmentSequence>=0){tell("添付試験を開始できません");return;}
  if(attachments.handed(0)||attachments.handed(1)){tell("既に受け渡し済み。重複防止のため各AIを手動確認してください");return;}
  new AlertDialog.Builder(this).setTitle("両AIへ順次添付（試験）")
   .setMessage("各AIの下書き・既存添付が空であることを確認してください。公式画面の＋から添付を承認すると、画像プレビューを自動検出して次へ進みます。画像以外は目視確認のみです。送信はARENAで別途承認します。")
   .setNegativeButton("取消",null).setPositiveButton("開始",(d,i)->{
    if(!attachments.valid()||attachments.handed(0)||attachments.handed(1)||attachmentSequence>=0)return;
    attachmentSequence=0;attachmentVerified=0;imageReadyMask=0;openAttachmentTarget(0);
   }).show();
 }
 private boolean imageSendAllowed(){return !directBlocked&&attachments.selected()&&attachments.valid()&&(imageReadyMask==3||directDeliveredMask==3)&&attachmentSequence<0&&!attachmentAttemptActive&&!attachments.chooserPending();}
 private void openAttachmentTarget(int tab){
  select(tab);showArena(false);final int ticket=attachmentTicket;
  attachmentStage("添付前確認中");attachments.note("SEQUENCE target "+displayName(tab));
  tapHandler.postDelayed(()->{if(ticket==attachmentTicket&&attachmentSequence==tab)tryAttachment();},450);
 }
 private void tryAttachment(){
  if(selected>1||arenaOpen||tabs.get(selected).isEmpty()||inspecting||attachmentAttemptActive||attachments.chooserPending()||!attachments.valid()){tell("停止中の添付先を開いてください");return;}
  final int tab=selected;final WebView w=current();final String url=w.getUrl();
  if(directImageRun!=null||!attachmentView(tab,w,url)||attachments.handed(tab)||(attachmentSequence>=0&&attachmentSequence!=tab)){attachments.note("BASELINE view blocked "+displayName(tab));tell("添付先不一致または受け渡し済み");return;}
  final int ticket=++attachmentTicket;attachmentAttemptActive=true;attachmentBaseline[tab]="";attachmentStage("添付前確認中");
  attachments.note("BASELINE begin "+displayName(tab));
  final boolean[] done={false};
  Runnable timeout=()->{if(!done[0]&&ticket==attachmentTicket){done[0]=true;attachmentAttemptActive=false;attachments.note("BASELINE timeout");tell("添付前解析タイムアウト");}};
  tapHandler.postDelayed(timeout,12000);
  try{trackedEval(tab,w,"ATTACHMENT_BASELINE",AttachmentProbe.script(tab),v->{
   if(done[0]||ticket!=attachmentTicket)return;done[0]=true;tapHandler.removeCallbacks(timeout);attachmentAttemptActive=false;
   if(!attachmentView(tab,w,url)||attachments.handed(tab)){attachments.note("BASELINE stale view "+displayName(tab));return;}
   JSONObject q=relayResult(v);
   if(!"ok".equals(q.optString("status"))||!q.optBoolean("composer")||!"empty".equals(q.optString("imageState"))){attachments.note("BASELINE blocked "+displayName(tab)+" "+q.optString("imageState"));attachmentStage("基準確認不可: "+q.optString("imageState","unknown"));tell("添付前の状態が空ではありません。既存添付等を確認してください");return;}
   attachmentBaseline[tab]=q.toString();lastAttachmentBaseline[tab]=attachmentBaseline[tab];attachmentStage("＋を押して添付");attachments.note("BASELINE ready "+displayName(tab));
   tell(displayName(tab)+" の公式画面の＋からファイルを添付してください");
  });}catch(RuntimeException e){done[0]=true;attachmentAttemptActive=false;tapHandler.removeCallbacks(timeout);attachments.note("BASELINE exception");tell("添付前解析失敗");}
 }
 private void pollImagePreview(int tab,WebView w,String url,int ticket,int attempt,int stable){
  if(ticket!=attachmentTicket||attachmentSequence!=tab||!attachments.handed(tab)||!attachments.image())return;
  if(!attachmentView(tab,w,url)){attachments.note("PREVIEW paused "+displayName(tab));return;}
  if(inspecting||attachmentDiagnosticOpen){tapHandler.postDelayed(()->pollImagePreview(tab,w,url,ticket,attempt+1,0),1000);return;}
  if(attempt>=60){attachments.note("PREVIEW timeout "+displayName(tab));attachmentStage("未確認：⋮から再確認");tell("プレビュー未確認。添付確認・次へで再確認してください");return;}
  if(attachmentBaseline[tab].isEmpty()){tell("添付前の基準がありません");return;}
  final boolean[] done={false};
  Runnable timeout=()->{if(!done[0]&&ticket==attachmentTicket){done[0]=true;attachments.note("PREVIEW eval timeout");tell("プレビュー解析タイムアウト");}};
  tapHandler.postDelayed(timeout,12000);
  try{trackedEval(tab,w,"ATTACHMENT_PREVIEW",AttachmentProbe.script(tab),v->{
   if(done[0]||ticket!=attachmentTicket)return;done[0]=true;tapHandler.removeCallbacks(timeout);
   if(!attachmentView(tab,w,url)||attachmentSequence!=tab)return;
   JSONObject q=relayResult(v);boolean ready="ok".equals(q.optString("status"))&&"preview_ready".equals(q.optString("imageState"));
   int count=ready?stable+1:0;
   if(attempt==0||attempt%5==0||ready&&stable==0)attachments.note("PREVIEW "+displayName(tab)+" "+q.optString("imageState","unknown")+" stable="+count);
   attachmentStage("画像確認 "+count+"/3 "+q.optString("imageState","unknown"));
   if(inspecting||attachmentDiagnosticOpen){tapHandler.postDelayed(()->pollImagePreview(tab,w,url,ticket,attempt+1,0),1000);return;}
   if(count>=3){
    attachmentTicket++;attachmentAttemptActive=false;imageReadyMask|=1<<tab;attachmentVerified|=1<<tab;attachments.note("PREVIEW stable "+displayName(tab));
    if(tab==0){attachmentSequence=1;openAttachmentTarget(1);return;}
    attachmentSequence=-1;attachmentStage="";showArena(true);refreshArena();tell("両AIの画像プレビューを確認。ARENAから発言を送信できます");return;
   }
   tapHandler.postDelayed(()->pollImagePreview(tab,w,url,ticket,attempt+1,count),1000);
  });}catch(RuntimeException e){done[0]=true;tapHandler.removeCallbacks(timeout);attachments.note("PREVIEW exception");tell("プレビュー解析失敗");}
 }
 private void confirmAttachmentPreview(){
  if(directImageRun!=null){tell("ファイル一括添付中");return;}if(attachmentSequence>=0&&selected!=attachmentSequence){openAttachmentTarget(attachmentSequence);return;}
  if(selected>1||tabs.get(selected).isEmpty()||attachments.chooserPending())return;
  if(attachmentSequence==selected&&!attachments.handed(selected)){tryAttachment();return;}
  final int tab=selected;final WebView w=current();final String url=w.getUrl();
  if(!attachmentView(tab,w,url)||!attachments.handed(tab)||(attachmentSequence>=0&&attachmentSequence!=tab)){tell("受け渡しを確認できません");return;}
  if(attachments.image()&&attachmentSequence==tab){attachmentStage("画像確認を再開");pollImagePreview(tab,w,url,++attachmentTicket,0,0);return;}
  new AlertDialog.Builder(this).setTitle(displayName(tab)+" の添付確認")
   .setMessage("選択したファイルのプレビューがあり、アップロード表示・エラーが消えたことを画面で確認した場合のみ続行してください。これは目視確認であり、投稿・読解の確認ではありません。")
   .setNegativeButton("取消",null).setPositiveButton("確認した",(d,i)->{
    if(!attachmentView(tab,w,url)||!attachments.handed(tab)||(attachmentSequence>=0&&attachmentSequence!=tab))return;
    attachmentTicket++;attachmentAttemptActive=false;attachmentVerified|=1<<tab;attachments.note("MANUAL preview confirmed "+displayName(tab));
    if(attachmentSequence==0&&tab==0){attachmentSequence=1;openAttachmentTarget(1);return;}
    if(attachmentSequence==1&&tab==1)attachmentSequence=-1;
    if(attachmentVerified==3){showArena(true);tell("両AIの添付を目視確認済み。投稿は各公式画面で手動実施してください");}
    refreshAttachment();
   }).show();
 }

 private void inspectAttachment(){
  if(selected>1||inspecting||attachmentScope().isEmpty()||arenaOpen||tabs.get(selected).isEmpty()){tell("対象の公式会話を停止中に開いてください");return;}
  final int tab=selected;final WebView w=current();final String url=w.getUrl();if(url==null||!relayOrigin(tab,url))return;
  inspecting=true;
  final boolean[] done={false};
  Runnable timeout=()->{if(!done[0]){done[0]=true;inspecting=false;tell("添付解析タイムアウト");}};
  tapHandler.postDelayed(timeout,12000);
  try{trackedEval(tab,w,"ATTACHMENT_PROBE",AttachmentProbe.script(tab),value->{
   if(done[0])return;done[0]=true;tapHandler.removeCallbacks(timeout);inspecting=false;
   if(isFinishing()||isDestroyed()||selected!=tab||!top(tab,w)||!url.equals(w.getUrl()))return;
   String now=relayResult(value).toString();String text="ATTACHMENT PROBE / "+displayName(tab)+"\n"+now+"\n[前回の基準構造]\n"+(lastAttachmentBaseline[tab].isEmpty()?"なし":lastAttachmentBaseline[tab])+"\n[Android chooser log]\n"+attachments.log();
   TextView t=label(text,12);t.setTextColor(Color.DKGRAY);t.setTextIsSelectable(true);ScrollView sc=new ScrollView(this);sc.addView(t);
   attachmentDiagnosticOpen=true;
   AlertDialog diagnostic=new AlertDialog.Builder(this).setTitle("添付DOM解析（本文なし）").setView(sc).setNegativeButton("閉じる",null).setPositiveButton("コピー",(d,i)->copyInspection(text)).create();
   diagnostic.setOnDismissListener(d->{attachmentDiagnosticOpen=false;});diagnostic.show();
  });}catch(RuntimeException e){done[0]=true;tapHandler.removeCallbacks(timeout);inspecting=false;tell("添付解析失敗");}
 }

 private boolean directImageAllowed(){
  return !directBlocked&&directImageRun==null&&attachmentSequence<0&&!attachmentAttemptActive&&!attachments.chooserPending()&&attachments.selected()&&attachments.valid()&&!attachments.handed(0)&&!attachments.handed(1)&&relayGuard.enabled();
 }
 private void beginDirectImage(String body){
  if(!directImageAllowed()||!arenaOpen||!activityForeground||inspecting)return;
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},711);tell("通知を許可してから再送信してください");return;}
  final String key=attachmentScope();final int approvedRounds=rounds,approvedStart=effectiveStart();
  new AlertDialog.Builder(this).setTitle("ファイルを両AIに共有して議論")
   .setMessage(attachments.name()+"\nChatGPT・モガドールの現在の会話へ原本ファイルをアップロードし、入力した発言を送信します。前回の中継再開記録は今回の新規発言で置き換えます。ファイル形式・容量は各AIの対応範囲および端末の空き容量に依存します。各AIの既存添付・下書きは空にしてください。\n"+(rounds==0?"STOPまで":"最大"+(rounds*2)+"送信")+"。会話本文を端末に記録しAI間で共有します。利用条件上の許可は未確認です。")
   .setNegativeButton("取消",null).setPositiveButton("共有して開始",(d,i)->{
    if(!directImageAllowed()||!arenaOpen||!activityForeground||!key.equals(attachmentScope())||rounds!=approvedRounds||effectiveStart()!=approvedStart||!body.equals(arenaDraft.getText().toString().trim())||arenaTarget.getSelectedItemPosition()!=0)return;
    directImageRun=new DirectImageRun(body,key,approvedRounds,approvedStart);directImageRun.begin();
   }).show();
 }
 private final class DirectImageRun{
  final String body,key;final int approvedRounds,approvedStart;
  final WebView[] pages={tabs.get(0).get(tabs.get(0).size()-1),tabs.get(1).get(tabs.get(1).size()-1)};
  final String[] urls={pages[0].getUrl(),pages[1].getUrl()};
  final String token="__colosseum_"+java.util.UUID.randomUUID().toString().replace("-","");
  final String filename=attachments.originalName(),mime=attachments.mime();final Uri approvedUri=attachments.directUri();
  volatile java.io.InputStream stream;long size=0;boolean eof=false;
  boolean attempted=false;String stage="原本読込";
  DirectImageRun(String b,String k,int r,int f){body=b;key=k;approvedRounds=r;approvedStart=f;}
  boolean active(){return directImageRun==this;}
  boolean valid(){
   if(!active())return false;
   if(isFinishing()||isDestroyed()||!arenaOpen||!activityForeground||!attachments.valid()||!key.equals(attachmentScope())||rounds!=approvedRounds||effectiveStart()!=approvedStart||!relayGuard.enabled()||!body.equals(arenaDraft.getText().toString().trim())||arenaTarget.getSelectedItemPosition()!=0){fail("状態変更");return false;}
   for(int t=0;t<2;t++)if(!top(t,pages[t])||!urls[t].equals(pages[t].getUrl())||!relayOrigin(t,urls[t])){fail("宛先変更");return false;}return true;
  }
  void update(String s){stage=s;attachments.note("DIRECT "+s);refreshArena();}
  void fail(String reason){
   if(!active())return;
   attachments.note("DIRECT STOP "+reason);flight.record("DIRECT STOP "+flight.stopCode(reason));directImageRun=null;cleanup();directBlocked=attempted;lastAutoOutcome="ファイル一括添付停止: "+reason;
   refreshArena();tell(lastAutoOutcome+(attempted?" / 公式画面の残存添付を確認してください":" / 手動添付も利用可能"));
  }
  void begin(){
   update("原本読込");
   preflight(0);
  }
  void eval(int tab,String js,java.util.function.Consumer<JSONObject> next){eval(tab,js,next,null);}
  void eval(int tab,String js,java.util.function.Consumer<JSONObject> next,Runnable onTimeout){
   if(!valid())return;
   final boolean[] done={false};
   Runnable timeout=()->{if(!done[0]&&active()){done[0]=true;if(onTimeout!=null&&valid())onTimeout.run();else if(active())fail("WebView応答なし "+displayName(tab));}};
   tapHandler.postDelayed(timeout,12000);
   try{trackedEval(tab,pages[tab],"DIRECT_IMAGE",js,v->{if(done[0])return;done[0]=true;tapHandler.removeCallbacks(timeout);try{if(valid())next.accept(relayResult(v));}catch(RuntimeException e){attachments.note("DIRECT callback exception "+e.getClass().getSimpleName());fail("WebView応答処理失敗 "+displayName(tab));}});}
   catch(RuntimeException e){done[0]=true;tapHandler.removeCallbacks(timeout);fail("WebView例外 "+displayName(tab));}
  }
  void switchTo(int tab,Runnable next){
   if(!valid())return;select(tab);tapHandler.postDelayed(()->{if(valid()&&selected==tab)next.run();else if(active())fail("タブ変更");},450);
  }
  void preflight(int tab){
   update(displayName(tab)+" 添付前確認");
   switchTo(tab,()->eval(tab,script(tab,"init",""),r->{
    lastAttachmentBaseline[tab]=r.toString();
    if(!"direct_ready".equals(r.optString("status"))){fail(displayName(tab)+" "+r.optString("status","unknown"));return;}
    if(tab==0)preflight(1);else readNext();
   }));
  }
  String script(int tab,String op,String chunk){return RelayScripts.directFile(tab,urls[tab],token,filename,mime,chunk,op,size);}
  void cleanup(){
   final java.io.InputStream old=stream;stream=null;
   if(old!=null)new Thread(()->{try{old.close();}catch(Exception ignored){}},"colosseum-file-close").start();
   for(int t=0;t<2;t++){try{if(top(t,pages[t])&&urls[t].equals(pages[t].getUrl())&&relayOrigin(t,urls[t]))pages[t].evaluateJavascript(script(t,"clear",""),null);}catch(RuntimeException ignored){}}
  }
  void readNext(){
   if(!valid())return;
   final java.io.InputStream previous=stream;
   final boolean[] done={false};
   Runnable timeout=()->{if(!done[0]&&active()){done[0]=true;fail("原本読込タイムアウト");}};
   tapHandler.postDelayed(timeout,30000);
   new Thread(()->{
    java.io.InputStream in=previous;
    try{
     if(in==null)in=attachments.openDirect(approvedUri);
     final java.io.InputStream opened=in;
     byte[] bytes=new byte[128*1024];int n=in.read(bytes);
     final int count=n;final String encoded=n>0?android.util.Base64.encodeToString(bytes,0,n,android.util.Base64.NO_WRAP):"";
     runOnUiThread(()->{
      if(done[0]||!active()){try{opened.close();}catch(Exception ignored){}return;}
      done[0]=true;tapHandler.removeCallbacks(timeout);stream=opened;if(!valid())return;
      if(count<0){eof=true;deliver(0);return;}
      if(count==0){readNext();return;}
      size+=count;stage="原本転送 "+(size/1024)+" KiB";refreshArena();sendChunk(0,encoded);
     });
    }catch(Exception e){if(in!=null)try{in.close();}catch(Exception ignored){}runOnUiThread(()->{if(!done[0]){done[0]=true;tapHandler.removeCallbacks(timeout);fail("原本読込失敗");}});}
   },"colosseum-file-chunk").start();
  }
  void sendChunk(int tab,String encoded){
   eval(tab,script(tab,"chunk",encoded),r->{
    if(!"chunk_ok".equals(r.optString("status"))||r.optLong("size",-1)!=size){fail(displayName(tab)+" chunk_failed");return;}
    if(tab==0)sendChunk(1,encoded);else readNext();
   });
  }
  void deliver(int tab){
   update(displayName(tab)+" 原本受け渡し");
   switchTo(tab,()->{
    if(!valid())return;
    attempted=true;attachments.markDirectAttempt(tab);
    eval(tab,script(tab,"deliver",""),r->{
     attachments.note("DIRECT delivery response "+displayName(tab)+" status="+flight.safe(r.optString("status")));
     if(!"direct_dispatched".equals(r.optString("status"))){fail(displayName(tab)+" 受け渡し結果不明・失敗 "+r.optString("status","unknown"));return;}
     directDeliveredMask|=1<<tab;
     flight.record("DIRECT HANDED "+NAMES[tab]);
     update(displayName(tab)+" 受け渡し済み");
     if(tab==0)deliver(1);else finish();
    },()->fail(displayName(tab)+" 受け渡し応答なし（自動再試行なし）"));
   });
  }
  void finish(){
   if(!valid())return;
   cleanup();directImageRun=null;attachmentSequence=-1;refreshArena();
   if(!imageSendAllowed()){directBlocked=true;refreshArena();tell("ファイル受け渡し状態が変化しました");return;}
   startLive(body,-1,true);
  }
 }
 private int humanTargets(String body,int target,int mask,boolean attachment){
  int explicit=attachment?0:MentionRouting.targets(body,mask,-1);return attachment?mask:explicit!=0?explicit:target<0?0:1<<target;
 }
 private void submitHuman(){
  if(directImageRun!=null)return;
  if(attachments.busy()&&!imageSendAllowed()&&!directImageAllowed()){tell("両AIへのファイル受け渡しを完了してください");return;}
  String body=arenaDraft.getText().toString().trim();if(body.isEmpty())return;
  
  int pos=arenaTarget.getSelectedItemPosition();int target=pos<=0?-1:members()[pos-1];
  if(live==null){if(directImageAllowed()){if(target>=0){tell("添付付き発言はALLを選択してください");return;}beginDirectImage(body);return;}if(imageSendAllowed()&&target>=0){tell("添付付き発言は全員を選択してください");return;}startLive(body,target);return;}
  LiveRelay run=live;
  int remaining=run.remaining()-(run.dispatching?1:0);
  int chosen=humanTargets(body,target,run.mask,false);
  if(chosen==0){if(!run.reserveNormal(body))return;arenaDraft.setText("");logRelay("AUTO YOUの発言を予約・輪番維持");refreshArena();if(run.atBoundary)run.advance();return;}
  if(!run.queue.offerTargets(body,chosen,remaining,run.flow.next,run.mask)){tell("予約済み、または残り送信回数が不足しています");return;}
  run.humanKey="you:"+java.util.UUID.randomUUID();reserveHistory(run.pair,run.humanKey,"YOU",body,chosen);arenaDraft.setText("");run.humanClickIssued=false;if(!run.persist())return;logRelay("AUTO YOUの発言を予約");refreshArena();if(run.atBoundary)run.advance();
 }

 private JSONObject relayCheckpoint(String pair){
  try{return new JSONObject(getSharedPreferences("relay_resume_v1",MODE_PRIVATE).getString(pair,"{}"));}
  catch(JSONException e){return new JSONObject();}
 }
 private String[] runThreadKeys(int mask,String[] urls){
  int[] ais=Participants.tabs(mask);String[] keys=new String[ais.length];
  for(int i=0;i<ais.length;i++){int ai=ais[i];String url=ThreadLocation.safe(ai,urls[ai]);if(url.isEmpty()&&ThreadLocation.liveOnly(ai,urls[ai]))url=urls[ai];keys[i]=ArenaRunRegistry.threadKey(ai,url);}
  return keys;
 }
 private void startLive(){startLive(null,-1);}
 private void startLive(String human,int target){startLive(human,target,false);}
 private void startLive(String human,int target,boolean approvedImage){
  if(artifactCapture.busy()){tell("成果物取得試験をSTOPしてから開始");return;}
  final boolean imageRun=human!=null&&target<0&&imageSendAllowed();
  if(attachments.busy()&&!imageRun){tell("添付検証を終了してから開始");return;}
  if(live!=null||bootstrap!=null||loadingRoom||!roomMatches()||relaying||clearing||inspecting||pendingDraft!=null||!relayGuard.enabled()){tell("中継・未送信を解消してから開始");return;}
  final int mask=roomMask;WebView[] pages=new WebView[NAMES.length];String[] urls=new String[NAMES.length];for(int ai:members()){if(tabs.get(ai).isEmpty()){tell(displayName(ai)+" の会話を開いてください");return;}pages[ai]=tabs.get(ai).get(tabs.get(ai).size()-1);urls[ai]=pages[ai].getUrl();if(!relayOrigin(ai,urls[ai])){tell(displayName(ai)+" の公式チャット画面を開いてください");return;}}
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},711);tell("通知を許可してから再度START");return;
  }
  int from=effectiveStart();
  final String pair=pairKey();if(pair.isEmpty()){tell("全参加AIのスレッドを開いてください");return;}
  final JSONObject saved=relayCheckpoint(pair);
  final boolean hasSaved=saved.has("phase"), resume=hasSaved&&(human==null||!imageRun&&"human_wait".equals(saved.optString("phase"))&&saved.optInt("engineVersion")==37);
  if(human==null&&"ended".equals(saved.optString("phase"))){tell("議論は@STOPで終了済みです。YOUの新規発言から開始してください");return;}
  final boolean[] useResume={resume};
  Runnable launch=()->{
    if(live!=null||bootstrap!=null||relaying||inspecting||clearing||mask!=roomMask||!pair.equals(pairKey())||(imageRun?!imageSendAllowed():attachments.busy()))return;for(int ai:Participants.tabs(mask))if(!top(ai,pages[ai])||!urls[ai].equals(pages[ai].getUrl()))return;
    final String[] endpoints=runThreadKeys(mask,urls);
     if(!arenaRuns.canClaim(pair,endpoints)){tell("ARENAまたは会話スレッドが実行中です");return;}
     int freshLimit=rounds==0?0:rounds*Integer.bitCount(mask);
    int savedLimit=saved.optInt("limit",freshLimit),savedSent=saved.optInt("sent",0);
    boolean finished=useResume[0]&&savedLimit>0&&savedSent>=savedLimit&&("boundary".equals(saved.optString("phase"))||"human_wait".equals(saved.optString("phase")));
    live=new LiveRelay(pages,urls,useResume[0]?saved.optInt("first",from):from,pair,useResume[0]&&!finished?savedLimit:freshLimit,mask);
    if(useResume[0]){try{live.restore(saved,finished);}catch(Exception e){live=null;tell("再開記録を復元できません。新規開始を選択してください");return;}}
    int chosen=human==null?0:humanTargets(human,target,mask,imageRun);
    if(human!=null&&chosen!=0&&!live.queue.offerTargets(human,chosen,live.remaining(),live.flow.next,mask)){live=null;tell("発言先または回数が不正");return;}
    if(!useResume[0]&&saved.optInt("engineVersion")==37){JSONArray old=saved.optJSONArray("pendingHumans");if(old!=null)live.pendingHumans=old;}
     if(!useResume[0]&&(hasSaved||human!=null)){
      // Explicit replacement: prevent a discarded click/wait checkpoint from
      // becoming resumable if the following history/checkpoint write fails.
      if(hasSaved&&!getSharedPreferences("relay_resume_v1",MODE_PRIVATE).edit().remove(pair).commit()){live=null;tell("前回の再開記録を終了できません");return;}
      try{JSONArray a=history(pair);int n=MentionRouting.abandonPrevious(a);DeliveryEngine.cancelClosed(a,mask);if(!saveHistory(pair,a)){live=null;tell("旧配送要求の終了保存に失敗");return;}logRelay("AUTO 新規開始・旧配送要求終了 "+n+" / 会話履歴保持");}
      catch(JSONException e){live=null;tell("旧配送要求の終了に失敗");return;}
     }
     if(human!=null){if(chosen==0){if(!live.addNormal(human)){live=null;tell("発言予約失敗");return;}}else{live.humanKey="you:"+java.util.UUID.randomUUID();reserveHistory(pair,live.humanKey,"YOU",human,chosen);}arenaDraft.setText("");}if(imageRun){live.imagePending=Participants.LEGACY;live.attachmentName=attachments.originalName();live.attachmentIsImage=attachments.image();live.directAttachment=directDeliveredMask==3;attachments.note("PICK clear reason=relay_started");attachments.clear();resetAttachmentSequence();}if(!live.checkpoint()){live=null;tell("再開記録の保存に失敗");return;}if(!arenaRuns.claim(pair,live,endpoints)){live=null;tell("ARENA実行権の取得に失敗");return;}autoStatus.setVisibility(View.VISIBLE);attach();live.update("常駐サービス起動中");updatePeer();
    try{LiveRelayService.launch(this);final LiveRelay run=live;if(run!=null)run.handler.postDelayed(()->{if(run.active()&&!run.started)run.stopLive("常駐サービス起動タイムアウト");},12000);}catch(Exception e){stopLive("常駐サービス起動失敗");}
   };
  if(approvedImage){if(imageRun)launch.run();return;}
  AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle((Integer.bitCount(mask)+1)+"者会話 / 自動中継試験")
   .setMessage((imageRun?"両AIの公式画面に正しいファイルが残っていることを確認してください。添付付き発言を両AIへ送信します。":"")+(resume?"前回の中継状態から再開します。送信結果が不明な場合は照合のみ行い再送しません。":human==null?NAMES[from]+"の最新回答から開始":"YOUの発言から参加")+(hasSaved&&!resume?"。前回の再開記録と未完了の配送要求を終了します。会話履歴は保持します。未確認の投稿・下書きは公式画面で確認してください":"")+"。"+(rounds==0?"STOPまで（異常時停止）":"設定上限 "+(rounds*Integer.bitCount(mask))+"送信")+"。ChatGPTへの自動テキスト中継では既存の入力欄を最新の中継文で置換します。会話本文を端末に記録し、AI間で共有します。利用条件上の許可は未確認です。")
   .setNegativeButton("取消",null).setPositiveButton(resume?"再開":"START",(d,i)->launch.run());
  if(resume)dialog.setNeutralButton("新規開始",(d,i)->new AlertDialog.Builder(this).setMessage("前回の再開記録と未完了の配送要求を終了します。会話履歴は保持します。未確認の投稿や下書きは公式画面で確認してください。").setNegativeButton("取消",null).setPositiveButton("新規開始",(x,y)->{useResume[0]=false;launch.run();}).show());
  dialog.show();
 }
 void liveServiceReady(){if(bootstrap!=null)bootstrap.begin();else if(live!=null)live.begin();}
 void liveServiceStopped(){if(bootstrap!=null)finishBootstrap("常駐サービス停止");else if(live!=null)stopLive("常駐サービス停止");}
 private void stopLive(String why){stopLive(live,why);}
 private void stopLive(LiveRelay old,String why){
  if(old==null||old!=live||!arenaRuns.owns(old.pair,old))return;
  boolean saved=old.checkpoint();
  arenaRuns.release(old.pair,old);live=null;old.handler.removeCallbacksAndMessages(null);
  autoStatus.setVisibility(View.GONE);autoStatus.setText("AUTO: "+why+" / "+old.progress());
  logRelay("AUTO STOP "+why+" / "+old.progress());
  lastAutoOutcome=why+" / "+old.progress();if(old.imagePending!=0){lastAutoOutcome+=" / 添付付き未送信または結果不明あり。公式画面の添付と下書きを確認";tell("添付付き送信が未完了です。再送前に公式画面を確認してください");}
  if(!old.humanKey.isEmpty())stopHistory(old.pair,old.humanKey);
  if(!old.receiptKey.isEmpty())stopHistory(old.pair,old.receiptKey);
  for(String key:old.requestKeys)if(!key.equals(old.receiptKey))stopHistory(old.pair,key);
  if(!old.contextKey.isEmpty())stopHistory(old.pair,old.contextKey);
  if(saved){if("ended".equals(old.phase))lastAutoOutcome+=" / YOUの新規発言から開始";else if("human_wait".equals(old.phase))lastAutoOutcome+=" / YOUの回答またはSTART";else lastAutoOutcome+=" / STARTで続きから再開";}
  // Restore untouched YOU reservations on delivery uncertainty. START
  // still reconciles the prior run; a fresh YOU submission starts a new run.
  boolean deliveryUnconfirmed=why.startsWith("Muse 配信未確認");
  if(deliveryUnconfirmed)lastAutoOutcome+=" / 新規発言で旧配送を終了";
  if(old.queue.pending()&&(!saved||deliveryUnconfirmed)){
   if(old.imagePending==0&&old.queue.untouched()&&!old.humanClickIssued&&old.pair.equals(pairKey())&&arenaDraft.length()==0){
    arenaDraft.setText(old.queue.text());arenaTarget.setSelection(old.queue.target()<0?0:Participants.index(roomMask,old.queue.target())+1);lastAutoOutcome+=" / YOU未送信を入力欄へ復元";
   }else{
    lastAutoOutcome+=" / YOU発言は履歴に保持。公式画面と送信先を確認（自動再送なし）";
    stopHistory(old.pair,old.humanKey);
   }
  }
  refreshArena();
  LiveRelayService.finish(this);updatePeer();
  if(!isFinishing()&&!isDestroyed()&&!tabs.get(selected).isEmpty())attach();
 }
 private final class LiveRelay {
  final WebView[] pages;final String[] urls;final int first,limit,mask;final String pair;
  final ConversationFlow flow;JSONArray pendingHumans=new JSONArray();String dispatchKind="",claudeDraftToken="";long sendReadyUntil=0;
  final HumanQueue queue=new HumanQueue();final java.util.ArrayList<String> deliveryKeys=new java.util.ArrayList<>(),requestKeys=new java.util.ArrayList<>();boolean teachRules=false;
  boolean pauseRequested=false,atBoundary=false,dispatching=false,humanClickIssued=false;
   int humanWaitFrom=-1;
  int imagePending=0;String attachmentName="";boolean attachmentIsImage=true,directAttachment=false;
  String latest="",latestKey="",dispatchAuthor="",humanKey="",receiptKey="",contextKey="",beforePost="",confirmedPost=""; boolean receiptDone=false;
  final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
  final String[] lastId={"","","","","",""},lastUserId={"","","","","",""};final java.util.HashSet<String> seen=new java.util.HashSet<>();
  int sent=0,who,dispatchTo=-1,initialScan=0;String body="",stableId="",stableText="",stableUser="",phase="initial";int stable=0,mismatch=0;
  boolean restoredRun=false;
  GenerationWatch replyWatch;boolean started=false;
  BackgroundStallWatch backgroundWatch=new BackgroundStallWatch();
  boolean recoveryLoading=false,recoveryStarted=false,recoveryFinished=false;long recoveryDeadline=0;
  LiveRelay(WebView[] p,String[] u,int f,String k,int max,int m){pages=p;urls=u;first=f;who=f;pair=k;limit=max;mask=m;flow=new ConversationFlow(m,f);}
  boolean addNormal(String text){try{pendingHumans.put(new JSONObject().put("id","you:"+java.util.UUID.randomUUID()).put("author","YOU").put("body",text).put("mode","発言").put("time",System.currentTimeMillis()).put("contextOnly",true).put("targets",0).put("posted",0));return true;}catch(JSONException e){return false;}}
  boolean reserveNormal(String text){return addNormal(text)&&persist();}
  boolean flushNormal(){if(pendingHumans.length()==0)return true;JSONArray a=history(pair);for(int i=0;i<pendingHumans.length();i++){JSONObject e=pendingHumans.optJSONObject(i);if(e!=null&&ArenaHistory.find(a,e.optString("id"))==null)a.put(e);}if(!saveHistory(pair,a)){stopLive("YOU発言保存失敗");return false;}pendingHumans=new JSONArray();return persist();}
  boolean checkpoint(){
   try{
    JSONObject o=new JSONObject().put("engineVersion",37).put("flow",flow.snapshot()).put("pendingHumans",pendingHumans).put("dispatchKind",dispatchKind).put("phase",phase).put("humanWaitFrom",humanWaitFrom).put("mask",mask).put("first",first).put("who",who).put("to",dispatchTo).put("limit",limit).put("sent",sent)
     .put("latest",latest).put("latestKey",latestKey).put("author",dispatchAuthor).put("humanKey",humanKey).put("receiptKey",receiptKey).put("contextKey",contextKey).put("beforePost",beforePost).put("confirmedPost",confirmedPost).put("receiptDone",receiptDone).put("backgroundRecoveryUsed",backgroundWatch.used()).put("body",body).put("claudeDraftToken",claudeDraftToken)
     .put("imagePending",imagePending).put("directAttachment",directAttachment).put("attachmentName",attachmentName).put("attachmentIsImage",attachmentIsImage)
     .put("queueText",queue.text()).put("queueTarget",queue.target()).put("queueUntouched",queue.untouched());
    JSONArray ids=new JSONArray(),users=new JSONArray(),pending=new JSONArray();
    for(int i=0;i<NAMES.length;i++){ids.put(lastId[i]);users.put(lastUserId[i]);}
    for(int t:queue.remainingOrder())pending.put(t);
    JSONArray processed=new JSONArray();for(String id:seen)processed.put(id);
    JSONArray delivery=new JSONArray();for(String key:deliveryKeys)delivery.put(key);
    JSONArray requests=new JSONArray();for(String key:requestKeys)requests.put(key);
    o.put("ids",ids).put("users",users).put("queue",pending).put("seen",processed).put("deliveryKeys",delivery).put("requestKeys",requests).put("teachRules",teachRules);
    return getSharedPreferences("relay_resume_v1",MODE_PRIVATE).edit().putString(pair,o.toString()).commit();
   }catch(Exception e){flight.record("RESUME SAVE ERROR");return false;}
  }
  void restore(JSONObject o,boolean finished)throws JSONException{
   if(o.optInt("engineVersion")!=37)throw new JSONException("旧通信仕様・新規開始が必要");flow.restore(o.optJSONObject("flow"));JSONArray pendingNormal=o.optJSONArray("pendingHumans");if(pendingNormal!=null)pendingHumans=pendingNormal;dispatchKind=o.optString("dispatchKind");
   phase=o.getString("phase");humanWaitFrom=o.optInt("humanWaitFrom",-1);who=o.getInt("who");dispatchTo=o.optInt("to",-1);sent=finished?0:o.getInt("sent");
   if(o.getInt("mask")!=mask||!Participants.has(mask,first)||!Participants.has(mask,who)||sent<0||limit<0||!java.util.Arrays.asList("initial","boundary","dispatch","click","wait","human_wait").contains(phase)||(("dispatch".equals(phase)||"click".equals(phase))&&!Participants.has(mask,dispatchTo)))throw new JSONException("resume state");
   latest=o.optString("latest");latestKey=o.optString("latestKey");dispatchAuthor=o.optString("author");humanKey=o.optString("humanKey");receiptKey=o.optString("receiptKey");contextKey=o.optString("contextKey");beforePost=o.optString("beforePost");confirmedPost=o.optString("confirmedPost");receiptDone=o.optBoolean("receiptDone");backgroundWatch.restoreUsed(o.optBoolean("backgroundRecoveryUsed"));body=o.optString("body");claudeDraftToken=o.optString("claudeDraftToken");
   imagePending=o.optInt("imagePending");directAttachment=o.optBoolean("directAttachment");attachmentName=o.optString("attachmentName");attachmentIsImage=o.optBoolean("attachmentIsImage",true);
   JSONArray ids=o.getJSONArray("ids"),users=o.getJSONArray("users"),q=o.getJSONArray("queue");
   if(ids.length()<5||users.length()<5||Participants.has(mask,5)&&(ids.length()<6||users.length()<6))throw new JSONException("resume IDs");
   for(int i=0;i<NAMES.length;i++){lastId[i]=ids.optString(i,"");lastUserId[i]=users.optString(i,"");if(!lastId[i].isEmpty())seen.add(i+":"+lastId[i]);}
   JSONArray processed=o.optJSONArray("seen");if(processed!=null)for(int i=0;i<processed.length();i++)seen.add(processed.getString(i));
   int[] pending=new int[q.length()];for(int i=0;i<pending.length;i++)pending[i]=q.getInt(i);
   queue.restore(o.optString("queueText"),o.optInt("queueTarget",-1),pending,mask,o.optBoolean("queueUntouched"));
   JSONArray delivery=o.optJSONArray("deliveryKeys");if(delivery!=null)for(int i=0;i<delivery.length();i++)deliveryKeys.add(delivery.getString(i));teachRules=o.optBoolean("teachRules")&&body.startsWith(MentionRouting.rules(mask));
   JSONArray requests=o.optJSONArray("requestKeys");if(requests!=null)for(int i=0;i<requests.length();i++)requestKeys.add(requests.getString(i));
   if(java.util.Arrays.asList("dispatch","click","wait").contains(phase)&&(o.optInt("engineVersion")!=37||requestKeys.isEmpty()))throw new JSONException("旧配送記録・新規開始が必要");
   restoredRun=true;
  }
  boolean persist(){if(checkpoint())return true;stopLive("再開記録保存失敗・送信停止");return false;}
  int remaining(){return limit==0?Integer.MAX_VALUE:Math.max(0,limit-sent);}
  String progress(){return sent+"/"+(limit==0?"∞":Integer.toString(limit));}
  boolean active(){return live==this&&arenaRuns.owns(pair,this)&&!isFinishing()&&!isDestroyed();}
   void stopLive(String why){BrowserActivity.this.stopLive(this,why);}
  boolean valid(){
   if(!active())return false;
   for(int i:Participants.tabs(mask))if(!top(i,pages[i])||!urls[i].equals(pages[i].getUrl())||!relayOrigin(i,pages[i].getUrl())){stopLive("会話変更");return false;}
   return true;
  }
  void update(String msg){if(!active())return;autoStatus.setText("AUTO: "+msg+" / "+progress());logRelay("AUTO "+msg+" / "+progress());LiveRelayService.update(BrowserActivity.this,msg+" / "+progress());refreshArena();}
  void later(Runnable fn,long delay){handler.postDelayed(()->{if(valid())fn.run();},delay);}
  boolean prioritizeHuman(){
   if(!ConversationFlow.humanPriority(phase,queue.pending()))return false;
   phase="boundary";atBoundary=true;
   logRelay("AUTO YOU 直接配送優先 / "+NAMES[queue.next()]+" / 旧回答の再取得なし");
   advance();return true;
  }
  void begin(){if(started||!valid())return;started=true; // Per-phase timeout; round count still limits sends.
   if(restoredRun){
    if(imagePending!=0){stopLive("残存添付の自動復元は未対応・公式画面を確認");return;}
    if(prioritizeHuman())return;
    if("boundary".equals(phase)||"human_wait".equals(phase)){phase="boundary";if(latest.isEmpty()){atBoundary=true;advance();return;}select(who);update(NAMES[who]+" 再開位置確認");later(()->resumeBoundary(new GenerationWatch(android.os.SystemClock.elapsedRealtime())),400);return;}
    if("dispatch".equals(phase)){dispatching=true;if(!ConversationFlow.needsSourceForDispatch(dispatchKind,latest)){fill(dispatchTo);return;}select(who);later(()->resumeSource(new GenerationWatch(android.os.SystemClock.elapsedRealtime())),400);return;}
    if("click".equals(phase)){dispatching=true;recoverClick();return;}
    if("wait".equals(phase)){replyWatch=new GenerationWatch(android.os.SystemClock.elapsedRealtime());select(who);update(NAMES[who]+" 前回の回答・配信状態を確認中（再送なし）");checkPostedThenReply();return;}
   }
   if(prioritizeHuman())return;
   if(pendingHumans.length()>0){phase="boundary";atBoundary=true;advance();return;}
   baseline(first);}
  void resumeSource(GenerationWatch watch){
   if(watch.expired(android.os.SystemClock.elapsedRealtime())){stopLive("再開元回答確認タイムアウト");return;}
   eval(who,RelayScripts.autoRead(who),r->{
    watch.observe(android.os.SystemClock.elapsedRealtime(),r.optString("status"));
    if(candidate(r)){
     if(!lastId[who].equals(r.optString("id"))||!latest.equals(r.optString("text"))){stopLive("停止中に中継元が変化・自動再送なし");return;}
     fill(dispatchTo);return;
    }
    later(()->resumeSource(watch),1500);
   });
  }
  void resumeBoundary(GenerationWatch watch){
   if(!valid()||prioritizeHuman())return;
   if(watch.expired(android.os.SystemClock.elapsedRealtime())){stopLive("再開位置確認タイムアウト");return;}
   eval(who,RelayScripts.autoRead(who),r->{
    if(prioritizeHuman())return;
    watch.observe(android.os.SystemClock.elapsedRealtime(),r.optString("status"));
    if(candidate(r)){
     if(!lastId[who].equals(r.optString("id"))||!latest.equals(r.optString("text"))){stopLive("停止中に回答が変化・新規開始で確認してください");return;}
     atBoundary=true;advance();return;
    }
    later(()->resumeBoundary(watch),1500);
   });
  }
  void baseline(int tab){
   update(NAMES[tab]+" 基準確認");select(tab);
   BaselineCheck gate=new BaselineCheck();
   GenerationWatch watch=new GenerationWatch(android.os.SystemClock.elapsedRealtime());
   later(()->readBaseline(tab,gate,watch),400);
  }
  void readBaseline(int tab,BaselineCheck gate,GenerationWatch watch){
   if(!valid()||prioritizeHuman())return;
   if(watch.expired(android.os.SystemClock.elapsedRealtime())){stopLive("基準取得タイムアウト "+NAMES[tab]);return;}
   eval(tab,RelayScripts.autoRead(tab),r->{
    if(prioritizeHuman())return;
    String state=r.optString("status");
    long now=android.os.SystemClock.elapsedRealtime();watch.observe(now,state);
    if(GenerationWatch.generationState(state)){
     gate.deferGeneration();if(watch.report(now,state))update(NAMES[tab]+" 基準・生成終了待ち");
     later(()->readBaseline(tab,gate,watch),2000);return;
    }
    BaselineCheck.Result result=gate.observe(state,candidate(r),r.optString("id"),r.optString("text"),r.optString("userId"));
    logRelay("AUTO 基準確認 "+NAMES[tab]+" / "+gate.attempts()+" / "+state+" / "+result+" / last="+r.optString("lastRole","unknown")+" turns="+r.optInt("turns",-1)+" reason="+r.optString("reason"));
    if(result==BaselineCheck.Result.BLOCKED||result==BaselineCheck.Result.EXHAUSTED){stopLive("基準取得失敗 "+NAMES[tab]+" "+state+" / "+r.optString("reason"));return;}
    if(result==BaselineCheck.Result.WAIT){String phase=NAMES[tab]+" 基準・回答待ち ("+state+(r.optString("reason").isEmpty()?"":"/"+r.optString("reason"))+")";autoStatus.setText("AUTO: "+phase+" / "+progress());LiveRelayService.update(BrowserActivity.this,phase);refreshArena();later(()->readBaseline(tab,gate,watch),2000);return;}
    lastId[tab]=r.optString("id");lastUserId[tab]=r.optString("userId");seen.add(tab+":"+lastId[tab]);
    who=tab;stableId="";stableText="";stable=0;replyWatch=new GenerationWatch(android.os.SystemClock.elapsedRealtime());waitReply(true);
   });
  }
  boolean candidate(JSONObject r){String text=r.optString("text");return "ok".equals(r.optString("status"))&&"candidate".equals(r.optString("kind"))&&!r.optString("id").isEmpty()&&!text.trim().isEmpty();}
  void eval(int tab,String js,java.util.function.Consumer<JSONObject> cb){
   if(!valid())return;
   final boolean[] done={false};
   Runnable timeout=()->{if(!done[0]&&active()){done[0]=true;stopLive("WebView応答なし");}};
   handler.postDelayed(timeout,12000);
   try{trackedEval(tab,pages[tab],"AUTO",js,v->{if(done[0]||!active())return;done[0]=true;handler.removeCallbacks(timeout);try{if(!valid())return;JSONObject result=relayResult(v);if("service_restricted".equals(result.optString("status"))){stopLive(NAMES[tab]+" 一時的なサービス制限：自動再送なし");return;}if(tab==1&&"delivery_unconfirmed".equals(result.optString("status"))){String marker=result.optString("marker");logRelay("AUTO Muse 配信未確認 / marker="+marker+" / confirmed="+confirmedPost+" / phase="+phase+" / turns="+result.optInt("turns",-1));stopLive("Muse 配信未確認・自動再送なし");return;}cb.accept(result);}catch(RuntimeException e){flight.record("AUTO CALLBACK ERROR "+e.getClass().getSimpleName());stopLive(NAMES[tab]+" 回答処理エラー");}});}catch(RuntimeException e){done[0]=true;handler.removeCallbacks(timeout);stopLive(NAMES[tab]+" WebView呼出失敗");}
  }
  boolean museIdPresent(JSONObject r,String id){
   JSONArray ids=r.optJSONArray("museUserIds");
   if(ids==null)return true; // Missing evidence must never authorize a replacement.
   for(int i=0;i<ids.length();i++)if(id.equals(ids.optString(i)))return true;
   return false;
  }
  boolean museReplacement(JSONObject r,String marker){
   JSONArray ids=r.optJSONArray("museUserIds");int priorCount=0;
   if(ids!=null)for(int i=0;i<ids.length();i++)if(beforePost.equals(ids.optString(i)))priorCount++;
   return who==1&&receiptDone&&priorCount==1&&PostReceipt.museReplacement(beforePost,confirmedPost,marker,body,r.optString("user"),
    r.optString("musePriorUserId"),r.optBoolean("museAdjacent"),r.optBoolean("museUnique"),museIdPresent(r,confirmedPost));
  }
  void logMuseProbe(JSONObject r,boolean initial){
    JSONObject d=r.optJSONObject("museDiag");
    if(d==null){logRelay("MUSE DIAG missing / status="+r.optString("status"));return;}
    JSONObject raw=d.optJSONObject("raw");
    boolean fresh=raw!=null&&!raw.optString("answerId").isEmpty()&&!raw.optString("answerId").equals(lastId[1])&&!seen.contains("1:"+raw.optString("answerId"));
    boolean receipt=raw!=null&&!confirmedPost.isEmpty()&&confirmedPost.equals(raw.optString("userId"));
    logRelay("MUSE DIAG / foreground="+activityForeground+" / arenaOpen="+arenaOpen+" / viewWindow="+pages[1].getWindowVisibility()+" / viewShown="+pages[1].isShown()+" / status="+r.optString("status")+" / initial="+initial+" / freshRaw="+fresh+" / receiptRaw="+receipt+" / stableBefore="+stable+" / expectedPost="+confirmedPost+" / "+d.toString());
   }
   boolean acceptRecoveryNavigation(int tab,WebView v,String url){
   if(!recoveryLoading||recoveryStarted||tab!=who||v!=pages[who]||!urls[who].equals(url))return false;
   recoveryStarted=true;logRelay("BG RECOVERY PAGE START "+NAMES[who]);return true;
  }
  void recoveryPageFinished(int tab,WebView v,String url){
   if(!recoveryLoading||!recoveryStarted||recoveryFinished||tab!=who||v!=pages[who]||!urls[who].equals(url))return;
   recoveryFinished=true;handler.postDelayed(()->pollRecovery(),1000);
  }
  void pollRecovery(){
   if(!active()||!recoveryLoading)return;
   if(!valid())return;
   if(android.os.SystemClock.elapsedRealtime()>=recoveryDeadline){stopLive("BG 復旧確認タイムアウト・自動再送なし");return;}
   eval(who,RelayScripts.restoreProbe(who),r->{
    if(!recoveryLoading)return;
    if(!"restored".equals(r.optString("status"))){handler.postDelayed(()->pollRecovery(),1000);return;}
    // A reload may cancel a generation. Never send again: reconcile the original receipt only.
    eval(who,RelayScripts.posted(who),p->{
     if(!recoveryLoading)return;
     String marker=p.optString("marker");
     if(!"posted".equals(p.optString("status"))||!confirmedPost.equals(marker)){
      // Muse can replace a provisional ID. Its existing candidate/adjacency/body proof is the only exception.
      if(who!=1){stopLive("BG 復旧後の投稿ID不一致・自動再送なし");return;}
      eval(who,RelayScripts.autoReadWithBackgroundProbe(who),a->{
       if(!candidate(a)||!museReplacement(a,a.optString("userId"))){stopLive("BG 復旧後のMuse投稿未確認・自動再送なし");return;}
       finishRecovery();
      });return;
     }
     finishRecovery();
    });
   });
  }
  void finishRecovery(){
   recoveryLoading=false;backgroundWatch.afterReload();replyWatch=new GenerationWatch(android.os.SystemClock.elapsedRealtime());
   logRelay("BG RECOVERY READ ONLY "+NAMES[who]+" / original receipt retained / no resend");
   waitReply(false);
  }
  boolean handleBackgroundStall(JSONObject r,boolean initial,long now){
   if(who!=0&&who!=1)return false;
   JSONObject d=r.optJSONObject(who==0?"gptDiag":"museDiag"),raw=d==null?null:d.optJSONObject("raw"),timer=r.optJSONObject("timerDiag");
   if(who==0&&d!=null)logRelay("GPT DIAG / foreground="+activityForeground+" / viewWindow="+pages[who].getWindowVisibility()+" / status="+r.optString("status")+" / "+d);
   if(timer!=null&&!activityForeground)logRelay("BG TIMER "+NAMES[who]+" / "+timer);
   boolean bound=!initial&&"wait".equals(phase)&&receiptDone&&!confirmedPost.isEmpty()&&imagePending==0&&attachmentName.isEmpty()&&!directAttachment&&
    d!=null&&raw!=null&&"ok".equals(d.optString("status"))&&"complete".equals(d.optString("ready"))&&
    confirmedPost.equals(raw.optString("userId"))&&GenerationWatch.generationState(r.optString("status"));
   boolean hidden=!activityForeground&&pages[who].getWindowVisibility()!=View.VISIBLE&&d!=null&&"hidden".equals(d.optString("visibility"));
   int chars=raw==null?-1:raw.optInt("chars",-1);
   String role=raw==null?"":raw.optString("lastRole"),fingerprint=raw==null?"":raw.optString("bodyFingerprint");
   boolean empty=bound&&"user".equals(role)&&raw.optInt("bodies",-1)==0&&chars==0;
   boolean bodyStall=bound&&"assistant".equals(role)&&raw.optInt("bodies",0)>0&&chars>0&&!fingerprint.isEmpty()&&
    d.optBoolean("composerBusy")&&(who==0||!raw.optBoolean("blocked",true)&&raw.optInt("busy",-1)==0&&raw.optInt("streaming",-1)==0&&raw.optInt("artifacts",-1)==0);
   String signature=empty?"empty:"+confirmedPost:bodyStall?"body:"+confirmedPost+":"+raw.optString("answerId")+":"+chars+":"+fingerprint+":"+raw.optString("turnState"):"";
   long timerDelay=timer==null?-1:timer.optBoolean("pending")?Math.max(0,timer.optLong("ageMs")-1000):timer.optLong("lagMs",-1);
   BackgroundStallWatch.Action action=backgroundWatch.observe(now,signature,bodyStall,hidden,timerDelay);
   if(action==BackgroundStallWatch.Action.WAIT)return false;
   if(action==BackgroundStallWatch.Action.STOP){stopLive("BG 復旧後も回答状態停滞・自動再送なし");return true;}
   // Same HTTPS thread, one refresh per delivery, no edits, clicks, or new submission.
   if(!valid()||!persist())return true;
   recoveryLoading=true;recoveryStarted=false;recoveryFinished=false;stable=0;stableId="";stableText="";stableUser="";
   recoveryDeadline=now+30000;
   logRelay("BG RECOVERY RELOAD "+NAMES[who]+" / kind="+(bodyStall?"body_stalled":"empty")+" / chars="+chars+" / timerDelayMs="+timerDelay+" / original receipt retained / no resend");
   update(NAMES[who]+" 停滞復旧・同一会話の再読込（再送なし）");
   final long deadline=recoveryDeadline;handler.postDelayed(()->{if(active()&&recoveryLoading&&recoveryDeadline==deadline)stopLive("BG 復旧確認タイムアウト・自動再送なし");},30000);
   try{pages[who].reload();}catch(RuntimeException e){stopLive("BG 再読込失敗・自動再送なし");}
   return true;
  }
  void waitReply(boolean initial){
   if(!valid()||initial&&prioritizeHuman())return;
   if(replyWatch.expired(android.os.SystemClock.elapsedRealtime())){stopLive("回答タイムアウト（状態未確認） "+NAMES[who]);return;}
   eval(who,RelayScripts.autoReadWithBackgroundProbe(who),r->{
    if(initial&&prioritizeHuman())return;
    if(who==1)logMuseProbe(r,initial);
    String id=r.optString("id"),text=r.optString("text"),state=r.optString("status");
     long now=android.os.SystemClock.elapsedRealtime();
     replyWatch.observe(now,state);
     if(handleBackgroundStall(r,initial,now))return;
     boolean reportState=replyWatch.report(now,state);
     if(GenerationWatch.generationState(state)&&reportState)update(NAMES[who]+" 回答生成待ち");
     boolean fresh=initial?id.equals(lastId[who]):!id.equals(lastId[who])&&!seen.contains(who+":"+id);
    if(reportState&&!GenerationWatch.generationState(state)&&!candidate(r)){String waiting=NAMES[who]+" 回答確認待ち ("+state+(r.optString("reason").isEmpty()?"":"/"+r.optString("reason"))+")";autoStatus.setText("AUTO: "+waiting+" / "+progress());LiveRelayService.update(BrowserActivity.this,waiting);refreshArena();}
     if((who==1||who==5)&&reportState&&!GenerationWatch.generationState(state))logRelay("AUTO "+NAMES[who]+" 回答状態 / status="+state+" / fresh="+fresh+" / turns="+r.optInt("turns",-1)+" / lastRole="+r.optString("lastRole","unknown")+" / reason="+r.optString("reason")+(who==5?" / bodies="+r.optInt("bodyCount",-1)+" / footers="+r.optInt("footerCount",-1):""));
    if(candidate(r)&&fresh){
     // For subsequent turns verify the preceding user message identity.
      String userId=r.optString("userId");
      // The preceding user message must be new and belong to this delivery.
      // Normal receipts use identity; Muse ID replacement requires exact body and DOM proof.
      boolean replaced=!initial&&museReplacement(r,userId);
      if(!initial&&!PostReceipt.matches(beforePost,confirmedPost,userId)&&!replaced){
       stable=0;stableId="";stableText="";mismatch++;
       logRelay("AUTO 投稿ID確認待ち "+NAMES[who]+" / "+mismatch+"/5 / markerPresent="+!userId.isEmpty()+" / previous="+userId.equals(beforePost)+" / receiptBound="+!confirmedPost.isEmpty()+" / expected="+confirmedPost+" / observed="+userId+(who==1?" / anchor="+beforePost.equals(r.optString("musePriorUserId"))+" / bodyMatch="+PostReceipt.sameBody(body,r.optString("user"))+" / adjacent="+r.optBoolean("museAdjacent")+" / unique="+r.optBoolean("museUnique")+" / provisionalPresent="+museIdPresent(r,confirmedPost):""));
       if(mismatch>=5){stopLive("回答に対応する新規投稿IDを確認できない "+NAMES[who]);return;}
       later(()->waitReply(initial),2000);return;
      }
     mismatch=0;
     if(id.equals(stableId)&&text.equals(stableText)&&userId.equals(stableUser))stable++;else{stableId=id;stableText=text;stableUser=userId;stable=1;}
     if(stable>=3){
      if(!initial&&!replaced){if(!bindReceipt(userId))return;}
      String replyKey=who+":"+id;
      JSONArray ledger=history(pair);JSONObject event=ArenaHistory.find(ledger,replyKey);
      try{
       if(event==null){event=new JSONObject().put("id",replyKey).put("author",displayName(who)).put("body",text).put("mode","回答確認").put("time",System.currentTimeMillis());ledger.put(event);}
       else if(!text.equals(event.optString("body"))){stopLive("同一回答IDの本文変化・自動再送なし");return;}
       if(replaced)DeliveryEngine.rebindMuse(ledger,requestKeys,confirmedPost,userId);
       if(!initial)DeliveryEngine.complete(ledger,requestKeys,who,userId,event);
       JSONObject previousFlow=flow.snapshot();
       if(!initial||!event.optBoolean("routePlanned")&&!MentionRouting.closed(event))flow.afterReply(event,who,!initial&&"human".equals(dispatchKind));
       else flow.next=Participants.next(mask,who);
       if(!saveHistory(pair,ledger,who==1)){flow.restore(previousFlow);stopLive("回答・配送状態保存失敗");return;}
      }catch(JSONException e){stopLive("回答と依頼の対応保存失敗");return;}
      if(replaced){logRelay("AUTO 投稿ID更新 Muse / "+confirmedPost+" -> "+userId);confirmedPost=userId;}
      lastId[who]=id;lastUserId[who]=userId;seen.add(replyKey);
      latestKey=replyKey;latest=text;
      logRelay("AUTO 回答確認 "+NAMES[who]+" / "+text.length()+" chars / "+(initial?"initial":r.optString("userSource")));
      if(!initial)logRelay("AUTO DELIVERY COMPLETE "+requestTrace(who)+" reply="+replyKey);
      if(initial&&!queue.pending()&&pendingHumans.length()==0&&!flow.directed()&&MentionRouting.pendingControl(ledger,mask,MentionRouting.YOU)==null&&MentionRouting.pendingControl(ledger,mask,MentionRouting.STOP)==null){
       int to=Participants.next(mask,who);
       JSONObject prior=ArenaHistory.find(history(pair),latestKey);
       if(prior!=null&&(MentionRouting.cancelled(prior,to)||(prior.optInt("posted")&(1<<to))!=0||prior.optInt("route")!=0&&MentionRouting.pendingMask(prior,mask)==0)){
        initialScan|=1<<who;
        if((initialScan&(1<<to))!=0){stopLive("全AIの最新回答は中継済み・新規発言待ち");return;}
        baseline(to);return;
       }
       if(prior!=null&&(prior.optInt("targets")&(1<<to))!=0&&prior.optBoolean("stopped")){stopLive("以前の中継結果未確認・自動再送なし");return;}
      }
      phase="boundary";atBoundary=true;if(persist())advance();return;
     }
    }else{
     stable=0;stableId="";stableText="";
     if(!java.util.Arrays.asList("ok","generating","no_reply","turn_missing","turn_not_complete","response_ambiguous","response_missing").contains(state)){stopLive("回答取得停止 "+state);return;}
    }
    later(()->{if(initial)waitReply(true);else checkPostedThenReply();},2000);
   });
  }
  boolean bindReceipt(String marker){
   if(!PostReceipt.matches(beforePost,confirmedPost,marker))return false;
   boolean newBinding=confirmedPost.isEmpty();confirmedPost=marker;
   if(newBinding&&replyWatch!=null)replyWatch=new GenerationWatch(android.os.SystemClock.elapsedRealtime());
   if(receiptDone)return !newBinding||persist();
   confirmReceipt();return active();
  }
  String requestTrace(int to){java.util.ArrayList<String> ids=new java.util.ArrayList<>();for(String key:requestKeys)ids.add(DeliveryEngine.id(key,to));return String.join(",",ids);}
  void confirmReceipt(){if(receiptDone)return;
   try{JSONArray a=history(pair);DeliveryEngine.posted(a,requestKeys,who,confirmedPost);MentionRouting.confirm(a,deliveryKeys,receiptKey,who);
    if(!saveHistory(pair,a)){stopLive("共有履歴保存失敗");return;}}
   catch(JSONException e){stopLive("共有履歴・投稿ID保存失敗");return;}
   if(teachRules){android.content.SharedPreferences prefs=getSharedPreferences("mention_rules_v3",MODE_PRIVATE);if(!prefs.edit().putInt(pair,prefs.getInt(pair,0)|(1<<who)).commit()){stopLive("通信規約保存失敗");return;}}
   receiptDone=true;logRelay("AUTO "+(who==1?"投稿表示確認（配信未確定） ":"投稿確認 ")+NAMES[who]);logRelay("AUTO DELIVERY POSTED "+requestTrace(who)+" post="+confirmedPost);persist();
  }
  void checkPostedThenReply(){
   if(receiptDone&&!confirmedPost.isEmpty()){waitReply(false);return;}
   eval(who,RelayScripts.posted(who),p->{
    String marker=p.optString("marker");
    if("posted".equals(p.optString("status"))&&PostReceipt.matches(beforePost,confirmedPost,marker)){
     if(!bindReceipt(marker))return;update(NAMES[who]+" 回答生成中");
    }
    waitReply(false);
   });
  }
  boolean prepareDelivery(JSONArray a,DeliveryEngine.Job job){
   if(job==null){stopLive("配送要求なし・自動再送なし");return false;}
   int to=job.to;String request=job.primary();JSONObject event=ArenaHistory.find(a,request);
   if(event==null){stopLive("発言履歴なし");return false;}
   dispatchAuthor=event.optString("author");dispatchKind=job.kind;claudeDraftToken="";
   teachRules=(getSharedPreferences("mention_rules_v3",MODE_PRIVATE).getInt(pair,0)&(1<<to))==0;
   MentionRouting.Delivery d=DeliveryEngine.conversationEnvelope(a,job,teachRules,mask);
   
   try{DeliveryEngine.begin(a,job);if(!saveHistory(pair,a)){stopLive("配送要求保存失敗");return false;}}
   catch(JSONException e){stopLive("配送要求の重複または状態不正・自動再送なし");return false;}
   body=d.body;deliveryKeys.clear();deliveryKeys.addAll(d.keys);requestKeys.clear();requestKeys.addAll(job.keys);receiptKey=request;contextKey="";receiptDone=false;confirmedPost="";
   logRelay("AUTO DELIVERY DISPATCH "+requestTrace(to)+" batch="+request+" / requests="+requestKeys.size());
   return true;
  }
  void advance(){
   if(!valid()||!atBoundary)return;
   if(!flushNormal())return;
   JSONArray controls=history(pair);
   JSONObject end=MentionRouting.pendingControl(controls,mask,MentionRouting.STOP);
   if(end!=null){
    phase="ended";humanWaitFrom=-1;if(!persist())return;
    try{MentionRouting.consumeControl(end);int retired=MentionRouting.abandonPrevious(controls);DeliveryEngine.cancelClosed(controls,mask);if(!saveHistory(pair,controls)){stopLive("@STOP 履歴保存失敗");return;}logRelay("AUTO CONTROL @STOP "+end.optString("author")+" / 旧配送終了 "+retired);}
    catch(JSONException e){stopLive("@STOP 履歴保存失敗");return;}
    stopLive("@STOP "+end.optString("author")+" 議論終了");return;
   }
   JSONObject ask=MentionRouting.pendingControl(controls,mask,MentionRouting.YOU);
   if(ask!=null&&!queue.pending()&&(!flow.collecting()||remaining()==0)){
    phase="human_wait";humanWaitFrom=MentionRouting.author(ask.optString("author"));if(!persist())return;
    try{MentionRouting.consumeControl(ask);if(!saveHistory(pair,controls)){stopLive("@YOU 状態保存失敗");return;}}
    catch(JSONException e){stopLive("@YOU 状態保存失敗");return;}
    logRelay("AUTO CONTROL @YOU "+ask.optString("author")+" / 人間の回答待ち");
    if(Participants.has(roomMask,humanWaitFrom)&&!attachments.busy())arenaTarget.setSelection(Participants.index(roomMask,humanWaitFrom)+1);
    stopLive("@YOU "+ask.optString("author")+" 人間の回答待ち");return;
   }
   if(remaining()==0){stopLive("完了・最終応答確認");return;}
   boolean humanPending=queue.pending();
   if(!humanPending&&pauseRequested){update("一時停止中・発言可能");return;}
   if(!humanPending)humanKey="";
   beforePost="";restoredRun=false;
   JSONArray a=history(pair);
   DeliveryEngine.Job job;
   try{
    // Historical ledger entries are receipts, not a source of new speaking rights.
    job=flow.nextJob(a,latestKey,humanKey,humanPending?queue.next():-1);
   }catch(JSONException e){stopLive("配送順序確認失敗・自動再送なし");return;}
   if(job==null){stopLive("配送要求終了・新規発言待ち");return;}
   int next=job.to;
   if(ArenaHistory.find(a,job.primary()).optInt("route")!=0)logRelay("AUTO MENTION "+ArenaHistory.find(a,job.primary()).optString("author")+" → "+displayName(next));
   if(!prepareDelivery(a,job))return;
   atBoundary=false;dispatching=true;fill(next);
  }
  void fill(int to){
   phase="dispatch";dispatchTo=to;if(!persist())return;
   update(dispatchAuthor+" → "+NAMES[to]+" 入力");select(to);
   // GPT and Muse can send without extracting the recipient's old answer.
   // Require a stable actual user-post marker instead. Other providers retain their existing gate.
   later(()->{
    if(to==0||to==1||to==5){checkPostDestination(to,"",0,new GenerationWatch(android.os.SystemClock.elapsedRealtime()));return;}
    if(lastId[to].isEmpty())recipientBaseline(to,new BaselineCheck(),new GenerationWatch(android.os.SystemClock.elapsedRealtime()));
    else checkDestination(to,new DestinationCheck(lastId[to],lastUserId[to]),new GenerationWatch(android.os.SystemClock.elapsedRealtime()));
   },400);
  }
  void checkPostDestination(int to,String previous,int stableCount,GenerationWatch watch){
   if(watch.expired(android.os.SystemClock.elapsedRealtime())){stopLive("宛先確認タイムアウト（状態未確認・未送信） "+NAMES[to]);return;}
   eval(to,RelayScripts.destination(to),r->{
    String state=r.optString("status"),marker=r.optString("marker");
     long now=android.os.SystemClock.elapsedRealtime();
     watch.observe(now,state);
     if(!"ready".equals(state)||marker.isEmpty()){
      if(watch.report(now,state))update(NAMES[to]+(GenerationWatch.generationState(state)?" 宛先AIの生成終了待ち（未送信）":" 宛先投稿ID確認中 ("+state+")"));
      later(()->checkPostDestination(to,"",0,watch),1000);return;
     }
    String expected=restoredRun&&!beforePost.isEmpty()?beforePost:lastUserId[to];
    int count=marker.equals(previous)?stableCount+1:1;
    if(count<2){later(()->checkPostDestination(to,marker,count,watch),400);return;}
    if(!expected.isEmpty()&&!expected.equals(marker)){
     JSONArray ledger=history(pair);
     if(!"dispatch".equals(phase)||dispatchTo!=to||receiptDone||!confirmedPost.isEmpty()||!DeliveryEngine.unsent(ledger,requestKeys,to)){
      stopLive("宛先投稿が変化 "+NAMES[to]+"・送信状態未確認・自動再送なし");return;
     }
     logRelay("AUTO 宛先投稿ID更新 "+NAMES[to]+" / "+expected+" -> "+marker+" / 未送信");
    }
    beforePost=marker;lastUserId[to]=marker;
    logRelay("AUTO 宛先投稿ID確認 "+NAMES[to]+" / ready");
    prepareDestinationDraft(to);
   });
  }
  void recipientBaseline(int to,BaselineCheck gate,GenerationWatch watch){
   if(watch.expired(android.os.SystemClock.elapsedRealtime())){stopLive("宛先基準タイムアウト "+NAMES[to]);return;}
   eval(to,RelayScripts.autoRead(to),r->{
    String state=r.optString("status");
    long now=android.os.SystemClock.elapsedRealtime();watch.observe(now,state);
    if(GenerationWatch.generationState(state)){
     gate.deferGeneration();if(watch.report(now,state))update(NAMES[to]+" 宛先AIの生成終了待ち（未送信）");
     later(()->recipientBaseline(to,gate,watch),1000);return;
    }
    BaselineCheck.Result result=gate.observe(state,candidate(r),r.optString("id"),r.optString("text"),r.optString("userId"));
    if(result==BaselineCheck.Result.WAIT){update(NAMES[to]+" 宛先確認中 ("+state+")");later(()->recipientBaseline(to,gate,watch),1000);return;}
    if(result!=BaselineCheck.Result.READY){stopLive("宛先基準取得失敗 "+NAMES[to]+" / "+state);return;}
    lastId[to]=r.optString("id");lastUserId[to]=r.optString("userId");seen.add(to+":"+lastId[to]);
    checkDestination(to,new DestinationCheck(lastId[to],lastUserId[to]),new GenerationWatch(android.os.SystemClock.elapsedRealtime()));
   });
  }
  void checkDestination(int to,DestinationCheck check,GenerationWatch watch){
   if(watch.expired(android.os.SystemClock.elapsedRealtime())){stopLive("宛先確認タイムアウト（状態未確認・未送信） "+NAMES[to]);return;}
   eval(to,RelayScripts.autoRead(to),before->{
    String state=before.optString("status");
    long now=android.os.SystemClock.elapsedRealtime();watch.observe(now,state);
    if(GenerationWatch.generationState(state)){
     check.deferGeneration();if(watch.report(now,state))update(NAMES[to]+" 宛先AIの生成終了待ち（未送信）");
     later(()->checkDestination(to,check,watch),1000);return;
    }
    DestinationCheck.Result result=check.observe(state,candidate(before),before.optString("id"),before.optString("userId"));
    logRelay("AUTO 宛先確認 "+NAMES[to]+" / "+check.attempts()+"/"+DestinationCheck.MAX+" / "+state+" / "+result+" / sameId="+lastId[to].equals(before.optString("id")));
    if(result==DestinationCheck.Result.CHANGED){stopLive("宛先の発言が変化 "+NAMES[to]);return;}
    if(result==DestinationCheck.Result.BLOCKED){stopLive("宛先確認停止 "+NAMES[to]+" / "+state);return;}
    if(result==DestinationCheck.Result.EXHAUSTED){stopLive("宛先確認タイムアウト "+NAMES[to]+" / "+state);return;}
    if(result==DestinationCheck.Result.WAIT){later(()->checkDestination(to,check,watch),1000);return;}
    eval(to,RelayScripts.posted(to),posted->{
     String marker=posted.optString("marker");
     if(!"posted".equals(posted.optString("status"))||marker.isEmpty()||!marker.equals(lastUserId[to])||restoredRun&&!beforePost.isEmpty()&&!beforePost.equals(marker)){stopLive("宛先投稿ID未確認・自動再送なし");return;}
     beforePost=marker;prepareDestinationDraft(to);
    });
   });
  }
  void prepareDestinationDraft(int to){
   if(!persist())return;
   if(to==0&&imagePending==0){
    restoredRun=false;
    // Legacy ownership records no longer participate in text relay.
    getSharedPreferences("owned_draft_v1",MODE_PRIVATE).edit().remove(pair).apply();
    sendGptText(0);return;
   }
   if(restoredRun){
    eval(to,RelayScripts.sendPreparedOwned(to,body,false,false,"",true,to==5?claudeDraftToken:""),prepared->{
     String state=prepared.optString("status");
     if("send_ready".equals(state)||"send_wait".equals(state)){restoredRun=false;readyToSend(to,0);return;}
     if(!"draft_changed".equals(state)){stopLive("再開下書き確認失敗 "+state);return;}
     if(to==5&&prepared.optString("reason").startsWith("unowned_attachment")){stopLive("Claude 既存カードの所有未確認・公式画面で削除後START");return;}
     if(to==5&&prepared.optString("reason").startsWith("attachment_")){stopLive("Claude 添付カード変化・公式画面で確認");return;}
     restoredRun=false;writeFreshDraft(to);
    });return;
   }
   writeFreshDraft(to);
  }
  // An acknowledged no-click may retry; an unknown result remains in click
  // phase and uses the existing post-receipt recovery, never an automatic resend.
  void sendGptText(int attempt){
   if(!valid())return;
   if(attempt==0)sendReadyUntil=android.os.SystemClock.elapsedRealtime()+30000L;
   if(android.os.SystemClock.elapsedRealtime()>=sendReadyUntil){stopLive("未送信 GPT 送信準備タイムアウト");return;}
   if("human".equals(dispatchKind))humanClickIssued=true;
   phase="click";dispatchTo=0;if(!persist())return;
   eval(0,RelayScripts.replaceAndSendGpt(body),r->{
    String state=r.optString("status");
    logRelay("AUTO GPT 置換送信 / "+state+" / previous="+r.optInt("previous",-1)+" / expected="+body.length()+" / actual="+r.optInt("actual",-1)+" / reason="+r.optString("reason"));
    if("sent_click".equals(state)){acceptedClick(0);return;}
    if(java.util.Arrays.asList("send_wait","send_ambiguous","composer_missing","composer_ambiguous","generating","input_failed","attachment_present","origin").contains(state)){
     phase="dispatch";if("human".equals(dispatchKind))humanClickIssued=false;if(!persist())return;
     if(java.util.Arrays.asList("send_wait","composer_missing","generating","input_failed").contains(state)&&android.os.SystemClock.elapsedRealtime()<sendReadyUntil){
      later(()->sendGptText(attempt+1),1000);return;
     }
     stopLive("未送信 GPT "+state+" / "+r.optString("reason"));return;
    }
    stopLive("送信結果不明 GPT "+state);
   });
  }
  void writeFreshDraft(int to){
   if(to==5&&claudeDraftToken.isEmpty()){claudeDraftToken=java.util.UUID.randomUUID().toString();if(!persist())return;}
   final String token=to==5?claudeDraftToken:"";
   eval(to,RelayScripts.writeOwned(to,body,false,token),r->{
    String state=r.optString("status");
    logRelay("AUTO fill "+NAMES[to]+" / "+state+relayCounts(r));
    if(!"filled".equals(state)&&!"verify_pending".equals(state)){stopLive("入力失敗 "+state);return;}
    later(()->readyToSend(to,0),350);
   });
  }
  void readyToSend(int to,int attempt){
   if(attempt==0)sendReadyUntil=android.os.SystemClock.elapsedRealtime()+(((imagePending&(1<<to))!=0&&directAttachment)?180000L:30000L);
   checkReadyToSend(to,attempt);
  }
  void checkReadyToSend(int to,int attempt){
   final boolean requireImage=(imagePending&(1<<to))!=0;
    if(requireImage&&!"YOU".equals(dispatchAuthor)){stopLive("添付付き発言の送信順序不一致");return;}
    final boolean checkPreview=requireImage&&!directAttachment;
    eval(to,RelayScripts.sendPreparedOwned(to,body,false,checkPreview,attachmentName,attachmentIsImage,to==5?claudeDraftToken:""),r->{
    String state=r.optString("status");
    if(requireImage&&directAttachment&&"send_wait".equals(state)&&android.os.SystemClock.elapsedRealtime()<sendReadyUntil){if(attempt==0||attempt%10==0)update(NAMES[to]+" 送信ボタン待ち");later(()->readyToSend(to,attempt+1),1000);return;}
    if(("send_wait".equals(state)||checkPreview&&"attachment_not_ready".equals(state))&&android.os.SystemClock.elapsedRealtime()<sendReadyUntil){if(attempt%5==0)update(NAMES[to]+" 送信ボタン待ち");later(()->readyToSend(to,attempt+1),1000);return;}
    if(to==0&&"draft_changed".equals(state)&&android.os.SystemClock.elapsedRealtime()<sendReadyUntil){later(()->readyToSend(to,attempt+1),1000);return;}
    if(!"send_ready".equals(state)||android.os.SystemClock.elapsedRealtime()>sendReadyUntil){stopLive("未送信 "+("send_ready".equals(state)?"send_wait timeout":state)+relayCounts(r));return;}
    logRelay("AUTO send ready "+NAMES[to]+relayCounts(r));
    if("human".equals(dispatchKind))humanClickIssued=true;
    phase="click";dispatchTo=to;if(!persist())return;
    eval(to,RelayScripts.sendPreparedOwned(to,body,true,checkPreview,attachmentName,attachmentIsImage,to==5?claudeDraftToken:""),clicked->{
     if(!"sent_click".equals(clicked.optString("status"))){
      String stateAfter=clicked.optString("status");
      if(java.util.Arrays.asList("send_wait","send_ambiguous","draft_changed","composer_missing","composer_ambiguous","generating","attachment_not_ready","origin").contains(stateAfter)){phase="dispatch";stopLive("送信未実行 "+stateAfter+relayCounts(clicked));return;}
      stopLive("送信結果不明 "+stateAfter);return;
     }
     acceptedClick(to);
    });
   });
  }
  void acceptedClick(int to){
   try{JSONArray a=history(pair);DeliveryEngine.waiting(a,requestKeys,to);if(!saveHistory(pair,a)){stopLive("配送待ち状態保存失敗");return;}}
   catch(JSONException e){stopLive("配送待ち状態不正・自動再送なし");return;}
   logRelay("AUTO DELIVERY WAIT "+requestTrace(to));
   if((imagePending&(1<<to))!=0){imagePending&=~(1<<to);logRelay("AUTO attachment send clicked "+NAMES[to]);}
   if("human".equals(dispatchKind)){queue.sent();if(!queue.pending()){humanKey="";humanClickIssued=false;}}
   dispatching=false;sent++;who=to;stable=0;mismatch=0;stableId="";stableText="";phase="wait";backgroundWatch=new BackgroundStallWatch();replyWatch=new GenerationWatch(android.os.SystemClock.elapsedRealtime());
   if(!persist())return;
   update(NAMES[to]+" 回答生成待ち（投稿確認中）");later(()->checkPostedThenReply(),500);
  }
  void recoverClick(){
   if(beforePost.isEmpty()){stopLive("送信結果不明・比較用投稿IDなし（再送しません）");return;}
   int to=dispatchTo;select(to);update(NAMES[to]+" 前回の投稿を照合中（再送なし）");
   long until=android.os.SystemClock.elapsedRealtime()+180000L;
   later(()->readRecoveredClick(to,until),400);
  }
  void readRecoveredClick(int to,long until){
   if(android.os.SystemClock.elapsedRealtime()>=until){stopLive("前回の送信結果不明・自動再送なし");return;}
   eval(to,RelayScripts.posted(to),p->{
    String marker=p.optString("marker");
    if("posted".equals(p.optString("status"))&&PostReceipt.matches(beforePost,confirmedPost,marker)){
     if(to==1&&!PostReceipt.sameBody(body,p.optString("user"))){stopLive("前回の送信本文不一致・自動再送なし");return;}
     confirmedPost=marker;logRelay("AUTO 再開・新規投稿ID確認 "+NAMES[to]+" / 再送なし");
     acceptedClick(to);if(to==1&&active()&&!receiptDone)confirmReceipt();return;
    }
    later(()->readRecoveredClick(to,until),1500);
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

 // Diagnostic only: never change send, receipt, retry or stop decisions.
 private void trackedEval(int tab,WebView view,String phase,String script,ValueCallback<String> callback){
  final long id=flight.begin(NAMES[tab],phase);
  try{view.evaluateJavascript(script,value->{flight.end(id,phase,value);callback.onReceiveValue(value);});}
  catch(RuntimeException e){flight.failed(id,e);throw e;}
 }
 private void showFlightLog(){
  final String text=flight.snapshot();
  ScrollView scroll=new ScrollView(this);TextView t=label(text,11);t.setTextColor(Color.DKGRAY);t.setTextIsSelectable(true);scroll.addView(t);
  new AlertDialog.Builder(this).setTitle("BLACK BOX / 本文なし").setView(scroll)
   .setNegativeButton("閉じる",null).setPositiveButton("コピー",(d,i)->copyInspection(flight.snapshot())).setNeutralButton("TXT保存",(d,i)->exportLogs("blackbox")).show();
 }
 private final class FlightRecorder {
  final java.util.concurrent.ScheduledExecutorService worker=java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
  final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
  final java.util.ArrayDeque<String> lines=new java.util.ArrayDeque<>();
  final java.util.HashMap<Long,Long> pending=new java.util.HashMap<>();
  final java.util.HashSet<Long> warned=new java.util.HashSet<>();
  final java.util.concurrent.atomic.AtomicLong uiPending=new java.util.concurrent.atomic.AtomicLong();
  final java.io.File file=new java.io.File(getFilesDir(),slot()==0?"flight-recorder.txt":"flight-recorder-slot2.txt");
  final android.util.AtomicFile disk=new android.util.AtomicFile(file);
  long sequence=0,revision=0,saved=-1,lastMemory=0;boolean uiWarn=false;
  volatile boolean closed=false;
  WebView probeView;long probeId=0,lastProbe=0;
  FlightRecorder(){
   worker.execute(()->{try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(disk.openRead(),java.nio.charset.StandardCharsets.UTF_8))){
    java.util.ArrayDeque<String> old=new java.util.ArrayDeque<>();String line;while((line=reader.readLine())!=null){old.add(line.length()>420?line.substring(0,420):line);while(old.size()>400)old.removeFirst();}
    synchronized(this){while(!old.isEmpty())lines.addFirst(old.removeLast());while(lines.size()>400)lines.removeFirst();revision++;}
   }catch(java.io.IOException ignored){}});
   record("SESSION START sdk="+android.os.Build.VERSION.SDK_INT);
   worker.scheduleWithFixedDelay(()->{try{tick();}catch(RuntimeException e){record("WATCH ERROR "+e.getClass().getSimpleName());}},0,1,java.util.concurrent.TimeUnit.SECONDS);
  }
  long now(){return android.os.SystemClock.elapsedRealtime();}
  synchronized void record(String msg){
   String line=new java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS",java.util.Locale.JAPAN).format(new java.util.Date())+" / "+msg;
   lines.add(line.length()>420?line.substring(0,420):line);while(lines.size()>400)lines.removeFirst();revision++;
  }
  // Existing logs can contain user-provided labels; keep only an allowlisted event family.
  void recordRelayEvent(String msg){
   if(msg.startsWith("AUTO STOP"))record("RELAY AUTO STOP "+stopCode(msg));
   else if(msg.startsWith("AUTO send ready"))record("RELAY AUTO SEND READY");
   else if(msg.startsWith("AUTO 投稿確認"))record("RELAY AUTO POST CONFIRMED");
   else if(msg.startsWith("AUTO 投稿ID更新"))record("RELAY AUTO POST ID REBOUND");
   else if(msg.startsWith("AUTO 投稿ID確認待ち"))record("RELAY AUTO POST ID MISMATCH");
   else if(msg.startsWith("AUTO 回答確認"))record("RELAY AUTO ANSWER CONFIRMED");
   else if(msg.startsWith("NEW 初回送信"))record("RELAY NEW SEND");
   else if(msg.startsWith("NEW 固有URL・初回回答確認"))record("RELAY NEW ANSWER CONFIRMED");
  }
  // Fixed reason codes only: never persist chat text, labels, URLs or filenames.
  String stopCode(String reason){
   if(reason.contains("手動停止"))return "manual_stop";
   if(reason.contains("戻る操作"))return "back";
   if(reason.contains("HTTP 429"))return "http_429";
   if(reason.contains("HTTP 503"))return "http_503";
   if(reason.contains("一時的なサービス制限"))return "service_restricted";
   if(reason.contains("ページ遷移"))return "navigation";
   if(reason.contains("WebView終了")||reason.contains("描画プロセス終了"))return "renderer_gone";
   if(reason.contains("WebView応答なし"))return "js_timeout";
   if(reason.contains("WebView呼出失敗")||reason.contains("WebView例外"))return "js_exception";
   if(reason.contains("回答処理エラー"))return "callback_exception";
   if(reason.contains("基準取得タイムアウト"))return "baseline_timeout";
   if(reason.contains("基準取得失敗"))return "baseline_failed";
   if(reason.contains("回答タイムアウト"))return "answer_timeout";
   if(reason.contains("全体タイムアウト"))return "session_timeout";
   if(reason.contains("宛先確認タイムアウト"))return "destination_timeout";
   if(reason.contains("宛先確認停止"))return "destination_blocked";
   if(reason.contains("宛先の発言が変化")||reason.contains("宛先変更"))return "destination_changed";
   if(reason.contains("回答に対応する新規投稿IDを確認できない"))return "post_id_mismatch";
   if(reason.contains("回答取得停止"))return "answer_blocked";
   if(reason.contains("送信結果不明"))return "send_uncertain";
   if(reason.contains("入力失敗"))return "fill_failed";
   if(reason.contains("添付付き発言の送信順序不一致"))return "attachment_order";
   if(reason.contains("未送信"))return "send_blocked";
   if(reason.contains("完了・最終応答確認"))return "complete";
   if(reason.contains("常駐サービス起動タイムアウト"))return "service_start_timeout";
   if(reason.contains("常駐サービス起動失敗"))return "service_start_failed";
   if(reason.contains("常駐サービス停止"))return "service_stopped";
   if(reason.contains("Activity終了"))return "activity_destroyed";
   if(reason.contains("会話変更")||reason.contains("ウィンドウ変更")||reason.contains("ARENA切替")||reason.contains("新規作成")||reason.contains("途中スレッド復元"))return "session_changed";
   if(reason.contains("画面離脱"))return "background";
   if(reason.contains("初期化"))return "reset";
   if(reason.contains("予約IDなし"))return "queue_id_missing";
   if(reason.contains("長すぎます"))return "message_too_long";
   if(reason.contains("プレビュー未確認"))return "preview_timeout";
   if(reason.contains("原本読込タイムアウト"))return "file_read_timeout";
   if(reason.contains("原本読込失敗"))return "file_read_failed";
   if(reason.contains("chunk_failed"))return "chunk_failed";
   if(reason.contains("attachment_not_empty"))return "attachment_not_empty";
   if(reason.contains("composer_unavailable"))return "composer_unavailable";
   if(reason.contains("draft_exists"))return "draft_exists";
   if(reason.contains("existing_selection"))return "existing_selection";
   if(reason.contains("input_ambiguous")||reason.contains("form_ambiguous")||reason.contains("editor_ambiguous"))return "input_ambiguous";
   if(reason.contains("direct_rejected")||reason.contains("assignment_failed"))return "dispatch_failed";
   if(reason.contains("状態変更")||reason.contains("タブ変更"))return "state_changed";
   if(reason.contains("action_unknown"))return "action_unknown";
   if(reason.contains("log_ambiguous"))return "log_ambiguous";
   return "other";
  }
  synchronized long begin(String name,String phase){
   long id=++sequence;pending.put(id,now());record("JS BEGIN #"+id+" "+name+" "+phase);return id;
  }
  synchronized void end(long id,String phase,String value){
   Long start=pending.remove(id);warned.remove(id);if(start==null)return;
   String detail="status=unavailable";
   try{
    JSONObject j=relayResult(value);
    if("HEARTBEAT".equals(phase)){
     detail="ready="+safe(j.optString("ready"))+" route="+safe(j.optString("route"))+" visible="+safe(j.optString("visible"))+
      " editors="+j.optInt("editors",-1)+" actions="+j.optInt("actions",-1)+" icon="+safe(j.optString("icon"))+
      " logs="+j.optInt("logs",-1)+" scroller="+j.optBoolean("scroller")+" tailGap="+j.optInt("gap",-1)+
      " rows="+j.optInt("rows",-1)+" users="+j.optInt("users",-1)+" answers="+j.optInt("answers",-1)+" footer="+j.optInt("footer",-1);
    }else {detail="status="+safe(j.optString("status"))+" reason="+safe(j.optString("reason"))+" turns="+j.optInt("turns",-1);if(j.has("diagThread"))detail+=" thread="+j.optBoolean("diagThread")+" tail="+j.optBoolean("diagTail")+" logs="+j.optInt("diagLogs",-1)+" gap="+j.optInt("diagGap",-1)+" actions="+j.optInt("diagActions",-1)+" icon="+safe(j.optString("diagIcon"))+" rows="+j.optInt("diagRows",-1)+" reverse="+j.optBoolean("diagReverse");}
    if(j.has("imageState"))detail+=" imageState="+safe(j.optString("imageState"));
    for(String k:new String[]{"imageCount","rootBlocked","rootAlerts","pageBlocked","previewWidth","previewHeight"})if(j.has(k))detail+=" "+k+"="+j.optInt(k,-1);
    for(String k:new String[]{"filenameMatched","previewLoaded","composerPresent","composerBusy"})if(j.has(k))detail+=" "+k+"="+j.optBoolean(k);
    if(j.has("previewKind"))detail+=" previewKind="+safe(j.optString("previewKind"));
    if(j.has("fileMatch"))detail+=" fileMatch="+safe(j.optString("fileMatch"));
   }catch(RuntimeException ignored){}
   record("JS END #"+id+" "+(now()-start)+"ms "+detail);
  }
  String safe(String s){return s.matches("[a-z_]{1,40}")?s:"-";}
  synchronized void failed(long id,RuntimeException e){pending.remove(id);warned.remove(id);record("JS ERROR #"+id+" "+e.getClass().getSimpleName());}
  synchronized void abandon(long id){pending.remove(id);warned.remove(id);record("JS ABANDON #"+id);}
  synchronized String snapshot(){return lines.isEmpty()?"記録なし":String.join("\n",lines);}
  void persist(){
   final String text;final long rev;synchronized(this){if(saved==revision)return;text=snapshot();rev=revision;}
   java.io.FileOutputStream out=null;try{out=disk.startWrite();out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));disk.finishWrite(out);saved=rev;}
   catch(java.io.IOException e){if(out!=null)disk.failWrite(out);android.util.Log.w("COLOSSEUM","flight recorder write failed");}
  }
  void tick(){
   if(closed)return;long t=now();
   synchronized(this){for(java.util.Map.Entry<Long,Long> e:pending.entrySet())if(t-e.getValue()>=3000&&warned.add(e.getKey()))record("JS NO CALLBACK #"+e.getKey()+" elapsed="+(t-e.getValue())+"ms");pending.entrySet().removeIf(e->{if(t-e.getValue()<120000)return false;warned.remove(e.getKey());return true;});}
   long waiting=uiPending.get();
   if(waiting==0&&uiPending.compareAndSet(0,t)){
    main.post(()->{long sent=uiPending.getAndSet(0);if(closed)return;if(sent!=0&&now()-sent>=3000)record("UI RECOVERED "+(now()-sent)+"ms");probe();});
    uiWarn=false;
   }else if(waiting!=0&&t-waiting>=3000&&!uiWarn){uiWarn=true;record("UI NO CALLBACK elapsed="+(t-waiting)+"ms");}
   if(t-lastMemory>=10000){lastMemory=t;Runtime rt=Runtime.getRuntime();record("MEM appJavaUsedKiB="+(rt.totalMemory()-rt.freeMemory())/1024+" appNativeAllocKiB="+android.os.Debug.getNativeHeapAllocatedSize()/1024);}
   persist();
  }
  void navigation(WebView w){if(w==probeView&&probeId!=0){abandon(probeId);probeId=0;}}
  void probe(){
   if(closed||clearing||isFinishing()||isDestroyed()||tabs.size()<=4)return;
   boolean monitorDeep=live!=null?Participants.has(live.mask,4):bootstrap!=null?Participants.has(bootstrap.mask,4):directImageRun==null&&!attachments.busy()&&activityForeground&&!arenaOpen&&selected==4;
   WebView w=monitorDeep&&tabs.get(4).size()==1?tabs.get(4).get(0):null;
   if(w!=probeView){if(probeId!=0)abandon(probeId);probeId=0;probeView=w;}
   if(w==null||probeId!=0||now()-lastProbe<2000||!relayOrigin(4,w.getUrl())||(!activityForeground&&live==null&&bootstrap==null))return;
   lastProbe=now();final long id=begin("DeepSeek","HEARTBEAT");probeId=id;
   try{w.evaluateJavascript(FLIGHT_PROBE,value->{end(id,"HEARTBEAT",value);if(probeId==id)probeId=0;});}
   catch(RuntimeException e){failed(id,e);if(probeId==id)probeId=0;}
  }
  void close(){closed=true;record("SESSION END");worker.execute(this::persist);worker.shutdown();}
 }
 private static final String FLIGHT_PROBE="""
 (()=>{if(location.protocol!=='https:'||location.hostname!=='chat.deepseek.com'||location.port&&location.port!=='443')return {route:'origin'};
 const q=(r,s)=>r?Array.from(r.querySelectorAll(s)):[],fields=q(document,'textarea'),scope=fields.length===1?fields[0].closest('._020ab5b'):null;
 const actions=q(scope,'[role="button"].ds-button--primary.ds-button--filled.ds-button--circle'),a=actions.length===1?actions[0]:null;
 const svg=q(a,'svg'),shapes=svg.length===1?q(svg[0],'path,rect,circle,line,polyline,polygon,ellipse,use,image,foreignObject'):[],d=shapes.length===1?shapes[0].getAttribute('d')||'':'';
 const logs=q(document,'.ds-virtual-list-visible-items'),log=logs.length===1?logs[0]:null,sc=log?.closest('.ds-virtual-list'),rows=q(log,'[data-virtual-list-item-key]'),last=rows[rows.length-1];
 const route=location.pathname==='/'&&!location.search&&!location.hash?'home':/^\\/a\\/chat\\/s\\/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\/?$/.test(location.pathname)&&!location.search&&!location.hash?'thread':'other';
 return {ready:document.readyState,route,visible:document.visibilityState,editors:fields.length,actions:actions.length,icon:d.startsWith('M8.3125 0.980206')?'send_shape':d.startsWith('M2 4.88')?'stop_shape':'unknown',logs:logs.length,scroller:!!sc,gap:sc?Math.round(sc.scrollHeight-sc.clientHeight-sc.scrollTop):-1,rows:rows.length,users:q(log,'.ds-collapsible-text').length,answers:q(log,'.ds-assistant-message-main-content').length,footer:q(last,'[role="button"].ds-button--iconLabelTertiary').length};
 })()
 """;

 private void tell(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}

 private void detach(View v){if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);}
 private void closePopup(int tab,WebView v){if(live!=null&&live.pages[tab]==v)stopLive("ウィンドウ変更");ArrayList<WebView> s=tabs.get(tab);if(s.size()<=1||s.get(0)==v||!s.remove(v))return;detach(v);v.destroy();if(tab==selected)attach();}
 private void ensureTab(int n){if(tabs.get(n).isEmpty()){WebView w=create(n);tabs.get(n).add(w);w.loadUrl(restored[n].isEmpty()?HOMES[n]:restored[n]);}}
 private void select(int n){if(clearing)return;cancelTapInspection();selected=n;ensureTab(n);if(live==null)getPreferences(MODE_PRIVATE).edit().putInt("selected",n).apply();attach();refreshArena();}
 private void clearExecutionShield(){if(executionShield!=null){View old=executionShield;executionShield=null;detach(old);}}
 private void attach(){frame.removeAllViews();executionShield=null;WebView w=current();detach(w);frame.addView(w,new FrameLayout.LayoutParams(-1,-1));if(live!=null||bootstrap!=null){executionShield=new View(this);executionShield.setClickable(true);executionShield.setContentDescription("実行中・操作停止");frame.addView(executionShield,new FrameLayout.LayoutParams(-1,-1));}refresh();}
 private void refresh(){if(tabs.get(selected).isEmpty())return;for(int i=0;i<NAMES.length;i++)buttons[i].setEnabled(i!=selected);String url=current().getUrl();String host=url==null?"未読込":Uri.parse(url).getHost();status.setSingleLine(true);status.setEllipsize(android.text.TextUtils.TruncateAt.END);status.setText(NAMES[selected]+" | "+(attachmentSequence==selected&&!attachmentStage.isEmpty()?attachmentStage:states[selected]+(selected==2?" / 手動検証":"")));report.setText("手動判定: "+results[selected]);}
 private void back(){WebView w=current();if(w.canGoBack())w.goBack();else if(tabs.get(selected).size()>1)closePopup(selected,w);}
 @Override public void onBackPressed(){if(tapInspector!=null){cancelTapInspection();tell("要素選択を解除しました");return;}if(bootstrap!=null){finishBootstrap("戻る操作");return;}if(arenaOpen){showArena(false);return;}if(live!=null){stopLive("戻る操作");return;}if(clearing)return;if(current().canGoBack()||tabs.get(selected).size()>1)back();else super.onBackPressed();}
 private void external(){new AlertDialog.Builder(this).setMessage("外部ブラウザのログイン状態はWebViewと共有されません。比較用に公式入口を開きます。").setNegativeButton("取消",null).setPositiveButton("開く",(d,i)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(HOMES[selected])));}catch(Exception e){Toast.makeText(this,"外部ブラウザを起動できません",Toast.LENGTH_SHORT).show();}}).show();}
 private void mark(){String[] choices={"未判定","表示のみ成功","ログイン成功","再起動後も維持","ログイン失敗"};final int n=selected;new AlertDialog.Builder(this).setTitle(NAMES[n]+" 手動判定").setItems(choices,(d,i)->{results[n]=choices[i];getPreferences(MODE_PRIVATE).edit().putString("result"+n,choices[i]).apply();refresh();}).show();}
 private void summary(){StringBuilder b=new StringBuilder();for(int i=0;i<NAMES.length;i++)b.append(NAMES[i]).append(": ").append(results[i]).append("\n");new AlertDialog.Builder(this).setTitle("手動試験結果").setMessage(b.toString()).setPositiveButton("閉じる",null).show();}
 private void reset(){if(peer()!=null){tell("別ARENAの実行枠を閉じてから初期化してください");return;}new AlertDialog.Builder(this).setMessage("全タブのCookie、Webストレージ、判定、復元先とARENA履歴を削除します。").setNegativeButton("取消",null).setPositiveButton("初期化",(d,i)->{stopRelay("初期化");pendingDraft=null;clearing=true;for(int j=0;j<NAMES.length;j++){lastInspection[j]="";inspectionStates.get(j).clear();}destroyViews(true);WebStorage.getInstance().deleteAllData();CookieManager.getInstance().removeAllCookies(removed->{CookieManager.getInstance().flush();getSharedPreferences("BrowserActivity",MODE_PRIVATE).edit().clear().apply();getSharedPreferences("SecondaryArenaActivity",MODE_PRIVATE).edit().clear().apply();java.util.Arrays.fill(restored,"");getSharedPreferences("live_arena",MODE_PRIVATE).edit().clear().apply();getSharedPreferences("mention_rules_v3",MODE_PRIVATE).edit().clear().apply();getSharedPreferences("owned_draft_v1",MODE_PRIVATE).edit().clear().apply();getSharedPreferences("relay_resume_v1",MODE_PRIVATE).edit().clear().apply();catalog=new JSONArray();roomId="";roomMask=Participants.LEGACY;loadingRoom=false;restoreProbe=null;restoreBlocked=false;getSharedPreferences("arena_catalog",MODE_PRIVATE).edit().clear().apply();arenaRenderedKey="";arenaMessages.removeAllViews();arenaDraft.setText("");for(int j=0;j<NAMES.length;j++){states[j]="未読込";results[j]="未判定";}clearing=false;if(!isFinishing()&&!isDestroyed())select(0);});}).show();}
 private void destroyViews(boolean clear){resetAttachmentSequence();attachments.clear();frame.removeAllViews();for(ArrayList<WebView> s:tabs){for(WebView w:s){w.stopLoading();if(clear){w.clearCache(true);w.clearHistory();w.clearFormData();}w.destroy();}s.clear();}}
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==LOG_EXPORT_REQUEST){finishLogExport(result,data);return;}
  if(request==AttachmentProbe.REQUEST){attachments.result(result,data);refreshArena();return;}
  if(request==715&&result==RESULT_OK&&data!=null&&data.getData()!=null){try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new java.io.IOException();out.write(exportText.getBytes(java.nio.charset.StandardCharsets.UTF_8));tell("履歴を保存しました");}catch(Exception e){tell("履歴出力失敗");}exportText="";return;}
  if(request==101&&result==RESULT_OK&&data!=null){int tab=data.getIntExtra("tab",-1);if(tab>=0&&tab<2)select(tab);}
 }
 private void logBackgroundEnvironment(String event){
  android.os.PowerManager pm=getSystemService(android.os.PowerManager.class);
  for(int ai:Participants.tabs(live.mask)){WebView v=live.pages[ai];logRelay("BG ENV "+event+" "+NAMES[ai]+" / interactive="+(pm!=null&&pm.isInteractive())+" / idle="+(pm!=null&&pm.isDeviceIdleMode())+" / powerSave="+(pm!=null&&pm.isPowerSaveMode())+" / rendererPriority="+v.getRendererRequestedPriority()+" / waived="+v.getRendererPriorityWaivedWhenNotVisible()+" / attached="+v.isAttachedToWindow()+" / viewWindow="+v.getWindowVisibility());}
 }
 @Override protected void onResume(){super.onResume();if(!initialized)return;activityForeground=true;foregroundSlot=this;if(live!=null){logRelay("MUSE DIAG LIFECYCLE / RESUME");logBackgroundEnvironment("RESUME");}handleRequestedRoom();rememberSelectedRoom();if(arenaOpen){checkRoomLoaded();refreshArena();}else if(attachmentSequence==selected&&attachments.valid()&&attachments.handed(selected)&&attachments.image()&&!attachments.chooserPending()){final int tab=selected;final WebView w=current();final String url=w.getUrl();final int ticket=++attachmentTicket;tapHandler.postDelayed(()->pollImagePreview(tab,w,url,ticket,0,0),500);}}
 @Override protected void onPause(){if(!initialized){super.onPause();return;}if(foregroundSlot==this)foregroundSlot=null;artifactCapture.cancel("画面離脱");if(directImageRun!=null)directImageRun.fail("画面離脱");activityForeground=false;if(live!=null){logRelay("MUSE DIAG LIFECYCLE / PAUSE");logBackgroundEnvironment("PAUSE");}super.onPause();cancelTapInspection();if(relaying)stopRelay("画面離脱");if(!clearing)for(int i=0;i<NAMES.length;i++)if(!tabs.get(i).isEmpty()){WebView v=tabs.get(i).get(0);rememberThread(i,v,v.getUrl());}CookieManager.getInstance().flush();}
 @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(initialized){out.putString("arena_room_id",roomId);out.putString("pending_log_export",pendingLogExport);}}
 @Override protected void onDestroy(){if(!initialized){super.onDestroy();return;}if(foregroundSlot==this)foregroundSlot=null;artifactCapture.cancel("Activity終了");resetAttachmentSequence();attachments.clear();activityForeground=false;cancelTapInspection();if(bootstrap!=null)finishBootstrap("Activity終了");restoreProbe=null;stopLive("Activity終了");stopRelay("終了");destroyViews(false);if(flight!=null)flight.close();if(slots[slot()]==this)slots[slot()]=null;updatePeer();super.onDestroy();}
}
