package com.colosseum.arena;

import android.app.*;
import android.os.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final String[] channels={"general","debate","research"};
    private final Map<String,ArrayList<Message>> rooms=new LinkedHashMap<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private List<Agent> agents;
    private String room="general", mention=null;
    private boolean running=false, busy=false, live=false, destroyed=false;
    private int generation=0, remaining=0, next=0;
    private Future<?> pending;
    private LinearLayout messages;
    private ScrollView scroll;
    private TextView status, title, memberLabel;
    private EditText input;
    private Button start, stop;
    private final int BG=Color.rgb(21,23,30), PANEL=Color.rgb(34,38,49), FG=Color.rgb(232,234,240), MUTED=Color.rgb(160,170,187), ACCENT=Color.rgb(130,161,255);
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        for(String c:channels)rooms.put(c,new ArrayList<>());
        load(); demo();
        LinearLayout root=new LinearLayout(this); root.setOrientation(1);root.setBackgroundColor(BG);root.setPadding(dp(12),dp(10),dp(12),dp(8));
        TextView brand=label("COLOSSEUM",25,FG);brand.setTypeface(null,Typeface.BOLD);root.addView(brand);
        memberLabel=label("",12,MUTED);root.addView(memberLabel);
        LinearLayout tabs=new LinearLayout(this);
        for(String c:channels){Button b=button("# "+c); b.setTextSize(12);tabs.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{if(!room.equals(c)){halt("チャンネル変更");room=c;render();refresh();}});}
        root.addView(tabs);
        title=label("",18,ACCENT);root.addView(title);
        status=label("",12,MUTED);root.addView(status);
        scroll=new ScrollView(this);messages=new LinearLayout(this);messages.setOrientation(1);scroll.addView(messages);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout compose=new LinearLayout(this);input=new EditText(this);input.setTextColor(FG);input.setHintTextColor(MUTED);input.setHint("メッセージ / @AI名");input.setMaxLines(4);
        compose.addView(input,new LinearLayout.LayoutParams(0,-2,1));Button send=button("送信");compose.addView(send);send.setOnClickListener(v->send());root.addView(compose);
        LinearLayout controls=new LinearLayout(this);start=button("AUTO");stop=button("STOP");Button settings=button("接続");Button clear=button("消去");
        for(Button b:new Button[]{start,stop,settings,clear})controls.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        start.setOnClickListener(v->startDialog());stop.setOnClickListener(v->halt("停止"));settings.setOnClickListener(v->settings());clear.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("このチャンネルの履歴を消去しますか？").setNegativeButton("取消",null).setPositiveButton("消去",(d,w)->{halt("履歴消去");rooms.get(room).clear();save();render();}).show());
        root.addView(controls);setContentView(root);render();refresh();
    }
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(dp(4),dp(4),dp(4),dp(4));return t;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(12);return b;}
    private void demo(){live=false;agents=Arrays.asList(
        new DemoAgent("DEMO-A","まず論点を整理しよう。前提は共有できているか。","その見方には例外がありそうだ。","別の視点から考える余地がある。"),
        new DemoAgent("DEMO-B","同意する前に、反証可能な条件を置こう。","結論を急ぐ必要はない。","では話題を少し広げてみよう。"),
        new DemoAgent("DEMO-C","両者の意見を区別すると、検証すべき点が見える。","具体例で考えるとどうだろう。","いったん整理して次の論点へ進もう。"));
    }
    private void refresh(){
        StringBuilder names=new StringBuilder(live?"API (課金可能性あり) | ":"DEMO (固定文・通信なし) | ");
        for(Agent a:agents)names.append(a.name()).append("  ");
        memberLabel.setText(names);title.setText("# "+room);
        status.setText(running?(busy?"応答待ち":"次の発言待ち")+" / 残り "+remaining+" 発言":"待機中");start.setEnabled(!running);stop.setEnabled(running);
    }
    private void render(){
        messages.removeAllViews();
        for(Message m:rooms.get(room))draw(m);
        scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));title.setText("# "+room);
    }
    private void draw(Message m){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setBackgroundColor(PANEL);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(4),0,dp(4));
        TextView author=label(m.author,13,"YOU".equals(m.author)?FG:ACCENT);author.setTypeface(null,Typeface.BOLD);card.addView(author);
        TextView text=label(m.text,16,FG);text.setTextIsSelectable(true);card.addView(text);messages.addView(card,p);
    }
    private void add(String author,String text){
        ArrayList<Message> list=rooms.get(room);list.add(new Message(author,text));
        if(list.size()>300){list.remove(0);render();}else{draw(list.get(list.size()-1));scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}save();
    }
    private void send(){
        String s=input.getText().toString().trim();if(s.isEmpty())return;
        if(s.length()>4000){Toast.makeText(this,"4000文字以内",Toast.LENGTH_SHORT).show();return;}
        add("YOU",s);input.setText("");
        for(Agent a:agents)if(s.contains("@"+a.name())){mention=a.name();break;}
        if(!running&&mention!=null){
            if(live)new AlertDialog.Builder(this).setMessage("APIへチャンネル履歴を送信し、1回呼び出します。料金が発生する場合があります。").setNegativeButton("取消",(d,w)->mention=null).setPositiveButton("実行",(d,w)->begin(1)).show();
            else begin(1);
        }
    }
    private void startDialog(){
        String[] options={"2発言","10発言","20発言"};
        new AlertDialog.Builder(this).setTitle(live?"APIへ履歴送信・課金の可能性あり":"デモ自動会話（固定文）").setItems(options,(d,w)->begin(new int[]{2,10,20}[w])).setNegativeButton("取消",null).show();
    }
    private void begin(int count){
        if(running||destroyed)return;
        running=true;remaining=count;generation++;refresh();dispatch();
    }
    private void dispatch(){
        if(!running||busy||destroyed)return;
        if(remaining<=0){halt("上限到達");return;}
        int selected=next%agents.size();
        if(mention!=null){for(int i=0;i<agents.size();i++)if(agents.get(i).name().equals(mention)){selected=i;break;}mention=null;}
        final Agent agent=agents.get(selected);next=(selected+1)%agents.size();
        final int token=generation;final String channel=room;final List<Message> history=new ArrayList<>(rooms.get(room));
        busy=true;refresh();status.setText(agent.name()+" 応答待ち / 残り "+remaining);
        pending=worker.submit(()->{
            try{String answer=agent.reply(channel,history);handler.post(()->{
                if(destroyed||token!=generation||!running)return;
                busy=false;remaining--;add(agent.name(),answer);refresh();handler.postDelayed(()->{if(token==generation)dispatch();},650);
            });}catch(Exception e){handler.post(()->{
                if(destroyed||token!=generation||!running)return;
                String msg=e.getMessage();halt("エラー");status.setText(agent.name()+" 接続エラー: "+(msg!=null&&msg.matches("API HTTP [0-9]+|回答本文なし|応答上限超過")?msg:"通信または応答形式を確認"));
            });}
        });
    }
    private void halt(String reason){
        generation++;running=false;busy=false;remaining=0;mention=null;handler.removeCallbacksAndMessages(null);
        if(pending!=null){pending.cancel(true);pending=null;}
        if(status!=null){refresh();status.setText(reason);}
    }
    private EditText field(LinearLayout box,String hint,boolean secret){
        EditText e=new EditText(this);e.setHint(hint);e.setSingleLine(true);if(secret)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);box.addView(e);return e;
    }
    private void settings(){
        halt("設定");
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(16),dp(8),dp(16),dp(8));
        box.addView(label("個人端末の試験用。キーはメモリのみ。チャット履歴を選択したAPIへ送信します。既存のChatGPT契約とは別です。",13,MUTED));
        EditText om=field(box,"OpenAI model ID",false),ok=field(box,"OpenAI API key",true),gm=field(box,"Gemini model ID",false),gk=field(box,"Gemini API key",true);
        ScrollView form=new ScrollView(this);form.addView(box);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("AI接続設定").setView(form).setNegativeButton("取消",null).setNeutralButton("DEMOに戻す",(d,w)->{demo();refresh();}).setPositiveButton("APIを有効化",null).create();
        dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
            try{
                String a=ok.getText().toString().trim(),b=gk.getText().toString().trim();
                if(a.isEmpty()||b.isEmpty())throw new IllegalArgumentException();
                Agent open=new ApiAgent("OpenAI",om.getText().toString().trim(),a,false),google=new ApiAgent("Gemini",gm.getText().toString().trim(),b,true);
                agents=Arrays.asList(open,google);live=true;next=0;ok.setText("");gk.setText("");refresh();dialog.dismiss();
            }catch(Exception e){Toast.makeText(this,"両方のキーと有効なモデルIDが必要",Toast.LENGTH_LONG).show();}
        }));dialog.show();
    }
    private void save(){
        JSONObject all=new JSONObject();try{for(String c:channels){JSONArray a=new JSONArray();for(Message m:rooms.get(c))a.put(new JSONObject().put("author",m.author).put("text",m.text));all.put(c,a);}
        getSharedPreferences("rooms",MODE_PRIVATE).edit().putString("history",all.toString()).apply();}catch(JSONException ignored){}
    }
    private void load(){
        try{JSONObject all=new JSONObject(getSharedPreferences("rooms",MODE_PRIVATE).getString("history","{}"));for(String c:channels){JSONArray a=all.optJSONArray(c);if(a==null)continue;for(int i=Math.max(0,a.length()-300);i<a.length();i++){JSONObject m=a.getJSONObject(i);rooms.get(c).add(new Message(m.getString("author"),m.getString("text")));}}}catch(Exception ignored){}
    }
    @Override protected void onStop(){super.onStop();if(running)halt("画面を離れたため停止");}
    @Override protected void onDestroy(){destroyed=true;halt("終了");worker.shutdownNow();super.onDestroy();}
}
