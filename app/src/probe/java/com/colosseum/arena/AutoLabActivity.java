package com.colosseum.arena;
import android.app.Activity;
import android.os.*;
import android.graphics.Color;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.JSONObject;

public final class AutoLabActivity extends Activity {
 private final Handler main=new Handler(Looper.getMainLooper());
 private final RoundGate gate=new RoundGate();
 private final WebView[] pages=new WebView[2];
 private final boolean[] ready=new boolean[2];
 private final String[] names={"TEST A","TEST B"};
 private TextView status,log;
 private EditText seed;
 private Button start,stop;
 private ScrollView scroll;
 private String previous="";
 private Runnable timeout;
 private boolean dead;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(12,12,12,12);root.setBackgroundColor(0xff15171e);
  root.addView(label("COLOSSEUM / AUTO LAB",22));
  root.addView(label("端末内模擬ページ×2。実AIへの通信なし。最大10往復。",13));
  status=label("初期化中",14);root.addView(status);
  seed=new EditText(this);seed.setTextColor(Color.WHITE);seed.setHint("試験用の最初の発言");seed.setText("AI同士の対話試験");seed.setMaxLines(2);root.addView(seed);
  LinearLayout row=new LinearLayout(this);start=new Button(this);start.setText("10往復 START");start.setEnabled(false);row.addView(start,new LinearLayout.LayoutParams(0,-2,1));start.setOnClickListener(v->begin());
  stop=new Button(this);stop.setText("STOP");stop.setEnabled(false);row.addView(stop,new LinearLayout.LayoutParams(0,-2,1));stop.setOnClickListener(v->halt("手動停止"));root.addView(row);
  scroll=new ScrollView(this);log=label("",14);scroll.addView(log);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout fixtures=new LinearLayout(this);for(int i=0;i<2;i++){pages[i]=create(i);fixtures.addView(pages[i],new LinearLayout.LayoutParams(0,100,1));}root.addView(fixtures);
  setContentView(root);
  for(int i=0;i<2;i++)pages[i].loadDataWithBaseURL("https://colosseum.invalid/",html(i),"text/html","UTF-8",null);
 }
 private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(size);t.setPadding(5,6,5,6);return t;}
 private WebView create(final int who){
  WebView w=new WebView(this);WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setBlockNetworkLoads(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setDomStorageEnabled(false);
  w.addJavascriptInterface(new Object(){
   @JavascriptInterface public void complete(int token,String text){main.post(()->received(who,token,text));}
  },"LabBridge");
  w.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}
   @Override public void onPageFinished(WebView v,String url){if(!dead&&"https://colosseum.invalid/".equals(url)){ready[who]=true;update();}}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){ready[who]=false;halt("WebViewプロセス終了");if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);v.destroy();pages[who]=null;return true;}
  });
  return w;
 }
 private String html(int who){return "<!doctype html><html><head><meta charset='utf-8'></head><body><div id='state'>"+names[who]+" READY</div><script>function turn(token,n,input){const el=document.getElementById('state');el.textContent='生成中';setTimeout(()=>{const reply='模擬応答 '+(n+1)+' / 受信 '+input.substring(0,60);el.textContent=reply;LabBridge.complete(token,reply);},400);}</script></body></html>";}
 private void begin(){String text=seed.getText().toString().trim();if(text.isEmpty()||!ready[0]||!ready[1]||gate.active())return;previous=text.substring(0,Math.min(1000,text.length()));log.setText("YOU: "+previous+"\n");gate.start(20);update();send();}
 private void send(){if(dead||!gate.issue())return;final int token=gate.ticket(),epoch=gate.epoch(),who=gate.next();status.setText(names[who]+" 応答待ち "+gate.count()+"/20");
  timeout=()->{if(gate.active()&&gate.epoch()==epoch)halt("タイムアウト");};main.postDelayed(timeout,10000);
  pages[who].evaluateJavascript("turn("+token+","+gate.count()+","+JSONObject.quote(previous)+")",null);
 }
 private void received(int who,int token,String text){if(dead||text==null||text.length()>4000||!gate.accept(token,who))return;if(timeout!=null)main.removeCallbacks(timeout);final int epoch=gate.epoch();previous=text;log.append(names[who]+" [模擬] "+text+"\n");scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));update();if(gate.active())main.postDelayed(()->{if(!dead&&epoch==gate.epoch())send();},200);else status.setText("PASS: 20/20 発言（10往復）");
 }
 private void update(){if(dead)return;start.setEnabled(ready[0]&&ready[1]&&!gate.active());stop.setEnabled(gate.active());if(!gate.active()&&gate.count()==0)status.setText(ready[0]&&ready[1]?"READY":"初期化中");}
 private void halt(String why){gate.stop();main.removeCallbacksAndMessages(null);update();status.setText(why+" / "+gate.count()+"/20");}
 @Override protected void onStop(){super.onStop();if(gate.active())halt("画面離脱で停止");}
 @Override protected void onDestroy(){dead=true;gate.stop();main.removeCallbacksAndMessages(null);for(WebView w:pages)if(w!=null){if(w.getParent() instanceof ViewGroup)((ViewGroup)w.getParent()).removeView(w);w.removeJavascriptInterface("LabBridge");w.destroy();}super.onDestroy();}
}
