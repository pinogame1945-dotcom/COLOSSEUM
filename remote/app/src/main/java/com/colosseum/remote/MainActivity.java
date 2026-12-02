package com.colosseum.remote;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

public final class MainActivity extends Activity {
    private final int BG=0xff17191d, CARD=0xff292e36, FG=0xfff1f3f6, MUTED=0xffb2bac5, BLUE=0xff365b80;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Map<String,String> drafts=new HashMap<>();
    private final Map<String,JSONObject> pending=new HashMap<>();
    private Session session;
    private JSONObject state;
    private String room, historyKey="", memberKey="";
    private boolean busy, foreground, dead;
    private LinearLayout root, members, messages, footer, roundBar;
    private TextView title, status, nextLabel, hint;
    private Button connect, send, stop, olderButton;
    private EditText input;
    private Spinner target, rounds;
    private ScrollView scroll;
    private JSONArray older=new JSONArray();
    private long cursor=0;
    private final Runnable ticker=new Runnable(){ public void run(){
        if(!foreground||dead)return;
        if(!busy&&session!=null)refresh();
        ui.postDelayed(this,2500);
    }};

    static JSONObject obj(Object... args) {
        JSONObject o=new JSONObject();
        try {for(int i=0;i<args.length;i+=2)o.put((String)args[i],args[i+1]);}
        catch(JSONException e){throw new IllegalArgumentException(e);}
        return o;
    }
    static JSONArray arr(JSONObject o,String key){JSONArray a=o==null?null:o.optJSONArray(key);return a==null?new JSONArray():a;}
    static String id(){return UUID.randomUUID().toString().replace("-","");}
    static String text(JSONObject o,String k){return o==null||o.isNull(k)?"":o.optString(k,"");}

    int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    Button button(String s,Runnable action){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(14);b.setTextColor(FG);b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));b.setMinWidth(0);b.setPadding(dp(12),dp(4),dp(12),dp(4));b.setBackground(shape(CARD,12));b.setOnClickListener(v->action.run());return b;}
    void add(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void gap(LinearLayout p,int n){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    void notice(String s){status.setText(s==null?"":s);}
    void error(Exception e){notice(e.getMessage()==null?"通信に失敗しました":e.getMessage());}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        root=col();root.setBackgroundColor(BG);setContentView(root);
        LinearLayout bar=row();bar.setPadding(dp(8),dp(6),dp(8),dp(6));
        bar.addView(button("☰",this::showRooms));
        title=label("COLOSSEUM",19,FG);title.setTypeface(null,Typeface.BOLD);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(dp(12),0,dp(4),0);
        bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        bar.addView(button("＋",this::newRoom));add(root,bar);
        members=col();members.setPadding(dp(16),dp(4),dp(16),dp(4));add(root,members);
        status=label("",13,MUTED);status.setPadding(dp(16),dp(3),dp(16),dp(7));add(root,status);
        scroll=new ScrollView(this);scroll.setFillViewport(true);messages=col();messages.setPadding(dp(16),dp(10),dp(16),dp(20));
        scroll.addView(messages,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        footer=col();footer.setPadding(dp(12),dp(8),dp(12),dp(10));footer.setBackgroundColor(BG);add(root,footer);
        roundBar=row();nextLabel=label("",13,MUTED);roundBar.addView(nextLabel,new LinearLayout.LayoutParams(0,-2,1));stop=button("停止",()->command(obj("op","round_stop","room",room)));roundBar.addView(stop);add(footer,roundBar);
        LinearLayout opts=row();target=new Spinner(this);opts.addView(target,new LinearLayout.LayoutParams(0,-2,1));rounds=new Spinner(this);ArrayAdapter<String> roundOptions=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"3周","5周","10周","20周","無制限"});roundOptions.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);rounds.setAdapter(roundOptions);opts.addView(rounds,new LinearLayout.LayoutParams(0,-2,1));hint=label("",12,MUTED);opts.addView(hint,new LinearLayout.LayoutParams(0,-2,1));add(footer,opts);
        target.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long n){controls();}public void onNothingSelected(AdapterView<?> p){}});
        LinearLayout entry=row();entry.setPadding(dp(10),dp(4),dp(4),dp(4));entry.setBackground(shape(CARD,20));
        input=new EditText(this);input.setTextColor(FG);input.setHintTextColor(MUTED);input.setTextSize(16);input.setHint("メッセージを入力");input.setBackgroundColor(Color.TRANSPARENT);input.setPadding(dp(4),dp(8),dp(8),dp(8));input.setMinLines(1);input.setMaxLines(5);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(16000)});
        entry.addView(input,new LinearLayout.LayoutParams(0,-2,1));send=button("↑",this::sendMessage);send.setTextSize(22);send.setBackground(shape(BLUE,22));entry.addView(send,new LinearLayout.LayoutParams(dp(46),dp(46)));add(footer,entry);
        emptyScreen();showConnection();
    }
    void emptyScreen(){
        title.setText("COLOSSEUM");members.removeAllViews();footer.setVisibility(View.GONE);messages.removeAllViews();
        TextView t=label("チャットを開くか、新しいチャットを開始してください。",16,MUTED);t.setGravity(Gravity.CENTER);add(messages,t);
        gap(messages,12);add(messages,button("サーバー設定",this::showConnection));
    }
    @Override protected void onResume(){super.onResume();foreground=true;ui.removeCallbacks(ticker);ui.post(ticker);}
    @Override protected void onPause(){foreground=false;ui.removeCallbacks(ticker);super.onPause();}
    @Override protected void onDestroy(){dead=true;ui.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
    interface Task {JSONObject run() throws Exception;}
    interface Done {void run(JSONObject o);}
    void request(Task t,Done ok,Runnable after,boolean silent){
        if(busy||dead)return;busy=true;controls();
        worker.execute(()->{
            JSONObject result=null;Exception failure=null;
            try{result=t.run();}catch(Exception e){failure=e;}
            JSONObject r=result;Exception f=failure;
            ui.post(()->{if(dead)return;busy=false;
                try{if(f!=null){if(f instanceof Rejected&&room!=null)pending.remove(room);error(f);}else{if(!silent)notice("");ok.run(r);}}
                catch(Exception e){error(e);}finally{if(after!=null)after.run();controls();}
            });
        });
    }
    void showConnection(){
        if(busy)return;
        LinearLayout box=col();box.setPadding(dp(22),dp(8),dp(22),0);
        add(box,label("Tailscaleに接続した状態で、VPSのアドレスとARENAのパスワードを入力。",14,MUTED));
        EditText host=new EditText(this);host.setSingleLine();host.setHint("100.x.x.x");host.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        host.setText(getPreferences(MODE_PRIVATE).getString("host",""));add(box,host);
        EditText pw=new EditText(this);pw.setSingleLine();pw.setHint("ARENAパスワード");pw.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);add(box,pw);
        add(box,label("ユーザー名：admin / ポート8768。パスワードは端末に永続保存しません。",12,MUTED));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("VPS接続").setView(box).setNegativeButton("取消",null).setPositiveButton("接続",null).create();
        dialog.setOnShowListener(x->dialog.getButton(-1).setOnClickListener(v->{
            final Session trial;
            try{trial=new Session(host.getText().toString().trim(),pw.getText().toString());}catch(Exception e){host.setError(e.getMessage());return;}
            dialog.getButton(-1).setEnabled(false);
            request(()->trial.api(obj("op","room_list")),r->{
                session=trial;state=r;room=null;drafts.clear();pending.clear();getPreferences(MODE_PRIVATE).edit().putString("host",trial.host).apply();
                dialog.dismiss();emptyScreen();notice("VPS接続済み");showRooms();
            },()->{if(dialog.isShowing())dialog.getButton(-1).setEnabled(true);},false);
        }));
        dialog.show();
    }
    void refresh(){
        final Session c=session;final String selected=room;
        request(()->c.api(selected==null?obj("op","room_list"):obj("op","room_read","room",selected)),r->{state=r;if(selected!=null)render(false);},null,true);
    }
    void command(JSONObject d){
        if(session==null||busy)return;final Session c=session;
        request(()->c.api(d),r->{state=r;render(false);notice(text(r,"notice"));},null,false);
    }
    void showRooms(){
        if(session==null){showConnection();return;}if(busy)return;
        final Session c=session;request(()->c.api(obj("op","room_list")),r->{
            JSONArray list=arr(r,"rooms");ArrayList<String> names=new ArrayList<>();names.add("＋ 新しいチャット");
            for(int i=0;i<list.length();i++)names.add(text(list.optJSONObject(i),"title"));names.add("⚙ VPS接続設定");names.add("ブラウザ・ログイン管理");
            new AlertDialog.Builder(this).setTitle("チャット履歴").setItems(names.toArray(new String[0]),(d,k)->{
                if(k==0)newRoom();else if(k==names.size()-2)showConnection();else if(k==names.size()-1)openDesktop();else selectRoom(text(list.optJSONObject(k-1),"id"));
            }).setNegativeButton("閉じる",null).show();
        },null,false);
    }
    void openDesktop(){
        if(session==null)return;
        final String host=session.host;
        android.webkit.WebView view=new android.webkit.WebView(this);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.setWebViewClient(new android.webkit.WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(android.webkit.WebView w,android.webkit.WebResourceRequest req){
                Uri u=req.getUrl();return !"http".equals(u.getScheme())||!host.equals(u.getHost())||u.getPort()!=8770;
            }
        });
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("ブラウザ・ログイン管理").setView(view).setPositiveButton("閉じる",null).create();
        dialog.setOnDismissListener(d->{view.stopLoading();view.destroy();});dialog.show();
        dialog.getWindow().setLayout(-1,-1);view.loadUrl("http://"+host+":8770/vnc.html");
    }
    void changeRoom(String i){
        if(room!=null)drafts.put(room,input.getText().toString());
        room=i;historyKey="";memberKey="";older=new JSONArray();cursor=0;input.setText(drafts.containsKey(i)?drafts.get(i):"");state=null;
    }
    void selectRoom(String i){
        if(busy||session==null)return;
        final Session c=session;
        request(()->c.api(obj("op","room_read","room",i)),r->{
            changeRoom(i);state=r;cursor=r.optLong("older",0);render(true);
            if(!i.equals(text(r,"active_room")))connectRoom();
        },null,false);
    }
    void connectRoom(){if(room!=null)command(obj("op","room_open","room",room));}
    void newRoom(){
        if(session==null){showConnection();return;}if(busy)return;
        LinearLayout box=col();box.setPadding(dp(22),0,dp(22),0);
        EditText name=new EditText(this);name.setSingleLine(true);name.setHint("チャット名（省略可）");name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(100)});add(box,name);
        add(box,label("参加AI",14,MUTED));String[] agents={"ChatGPT","モガドール","Claude"};CheckBox[] checks=new CheckBox[agents.length];
        for(int i=0;i<agents.length;i++){checks[i]=new CheckBox(this);checks[i].setText(agents[i]);checks[i].setTextSize(16);checks[i].setChecked(i<2);add(box,checks[i]);}
        String newId=id();AlertDialog dialog=new AlertDialog.Builder(this).setTitle("新しいチャット").setView(box).setNegativeButton("取消",null).setPositiveButton("開始",null).create();
        dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{
            JSONArray chosen=new JSONArray();for(int i=0;i<checks.length;i++)if(checks[i].isChecked())chosen.put(agents[i]);
            if(chosen.length()==0){toast("参加AIを選択してください");return;}
            JSONObject body=obj("op","room_create","room",newId,"agents",chosen,"title",name.getText().toString());
            dialog.getButton(-1).setEnabled(false);
            final Session c=session;request(()->c.api(body),r->{changeRoom(newId);state=r;cursor=r.optLong("older",0);dialog.dismiss();render(true);notice(text(r,"notice"));},()->{if(dialog.isShowing())dialog.getButton(-1).setEnabled(true);},false);
        }));dialog.show();
    }
    JSONArray selectedTargets(){
        JSONObject r=state==null?null:state.optJSONObject("room");JSONArray m=arr(r,"members"),a=new JSONArray();
        Object item=target.getSelectedItem();String selected=item==null?"通常":item.toString();
        for(int i=0;i<m.length();i++){String n=text(m.optJSONObject(i),"agent");if(selected.equals("通常")||selected.equals(n))a.put(n);}return a;
    }
    boolean targetsReady(){
        if(state==null||room==null)return false;JSONArray selected=selectedTargets(),m=arr(state.optJSONObject("room"),"members");if(selected.length()==0)return false;
        for(int i=0;i<1;i++){boolean found=false;for(int j=0;j<m.length();j++){JSONObject x=m.optJSONObject(j);if(selected.optString(i).equals(text(x,"agent"))&&x.optBoolean("ready"))found=true;}if(!found)return false;}
        return true;
    }
    void controls(){
        if(send==null)return;send.setEnabled(!busy&&targetsReady());hint.setText(targetsReady()?"":"会話画面の接続待ち");
        JSONObject r=state==null?null:state.optJSONObject("round");String st=text(r,"status");
        roundBar.setVisibility(r!=null&&!st.equals("idle")&&(!st.equals("stopped")||!text(r,"detail").isEmpty())?View.VISIBLE:View.GONE);
        stop.setEnabled(!busy&&!st.equals("stopped"));
        nextLabel.setText(st.equals("ready")?"自動中継："+text(r,"agent"):st.equals("waiting")?"回答待ち："+text(r,"agent"):text(r,"detail"));
        if(connect!=null)connect.setEnabled(!busy);
    }
    void sendMessage(){
        if(busy||session==null||!targetsReady())return;
        String body=input.getText().toString();if(body.trim().isEmpty())return;
        JSONArray targets=selectedTargets();JSONObject req=pending.get(room);
        if(req!=null&&(!body.equals(text(req,"text"))||!targets.toString().equals(arr(req,"targets").toString()))){
            pending.remove(room);req=null;
        }
        if(req==null){req=obj("op","room_submit","room",room,"id",id(),"text",body,"targets",targets,"rounds",new int[]{3,5,10,20,0}[Math.max(0,rounds.getSelectedItemPosition())]);pending.put(room,req);}
        final JSONObject d=req;final Session c=session;final String selected=room;
        request(()->c.api(d),r->{pending.remove(selected);if(input.getText().toString().equals(body))input.setText("");state=r;render(true);},null,false);
    }
    String stateName(String s){
        switch(s){case "QUEUED":return "送信待ち";case "DRAFTING":return "入力中";case "READY":return "送信準備";case "SENDING":return "投稿中";case "WAITING":return "回答待ち";case "COMPLETE":return "回答完了";case "UNCERTAIN":return "結果未確認・再送なし";case "STOPPED":return "追跡停止";default:return s;}
    }
    void render(boolean bottom){
        JSONObject r=state==null?null:state.optJSONObject("room");if(r==null||room==null)return;
        title.setText(text(r,"title"));footer.setVisibility(View.VISIBLE);JSONArray m=arr(r,"members"),history=arr(state,"history");
        JSONObject p=pending.get(room);
        if(p!=null){for(int i=0;i<history.length();i++)if(text(p,"id").equals(text(history.optJSONObject(i),"id"))){if(input.getText().toString().equals(text(p,"text")))input.setText("");pending.remove(room);break;}}
        String mk=m.toString();if(!mk.equals(memberKey)){
            memberKey=mk;members.removeAllViews();StringBuilder sb=new StringBuilder();boolean all=true;ArrayList<String> options=new ArrayList<>();
            if(m.length()>1)options.add("通常");
            for(int i=0;i<m.length();i++){JSONObject a=m.optJSONObject(i);boolean ready=a.optBoolean("ready");all&=ready;if(sb.length()>0)sb.append("   ");sb.append(ready?"● ":"○ ").append(text(a,"agent"));options.add(text(a,"agent"));}
            TextView chips=label(sb.toString(),14,all?0xff9ed4b3:MUTED);add(members,chips);
            connect=null;if(!all){LinearLayout line=row();connect=button("接続・復旧",this::connectRoom);line.addView(connect);StringBuilder details=new StringBuilder();for(int i=0;i<m.length();i++){JSONObject a=m.optJSONObject(i);if(!a.optBoolean("ready"))details.append(text(a,"detail")).append(" ");}TextView msg=label(details.toString(),12,MUTED);line.addView(msg,new LinearLayout.LayoutParams(0,-2,1));add(members,line);}
            Object prev=target.getSelectedItem();ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,options);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);target.setAdapter(adapter);if(prev!=null&&options.contains(prev.toString()))target.setSelection(options.indexOf(prev.toString()));
        }
        target.setEnabled(true);
        controls();if(older.length()==0)cursor=state.optLong("older",0);
        String key=older.toString()+history.toString()+cursor;if(!bottom&&key.equals(historyKey))return;historyKey=key;
        boolean atBottom=scroll.getChildAt(0).getHeight()-scroll.getHeight()-scroll.getScrollY()<dp(90);int oldY=scroll.getScrollY();
        messages.removeAllViews();if(cursor>0){olderButton=button("以前のメッセージ",this::loadOlder);add(messages,olderButton);}
        HashSet<String> seen=new HashSet<>();for(JSONArray a:new JSONArray[]{older,history})for(int i=0;i<a.length();i++){JSONObject batch=a.optJSONObject(i);if(batch!=null&&seen.add(text(batch,"id")))showBatch(batch);}
        if(seen.isEmpty())add(messages,label("ここから会話を始めよう。",16,MUTED));
        scroll.post(()->{if(bottom||atBottom)scroll.fullScroll(View.FOCUS_DOWN);else scroll.scrollTo(0,oldY);});
    }
    void showBatch(JSONObject b){
        gap(messages,10);
        if(b.optInt("round_turn",0)>0){TextView h=label("輪番 "+b.optInt("round_turn")+" ・ "+arr(b,"targets").optString(0),13,MUTED);h.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("中継文").setMessage(text(b,"prompt")).setPositiveButton("閉じる",null).show());add(messages,h);}
        else{
            TextView u=label(text(b,"prompt"),16,FG);u.setTextIsSelectable(true);u.setPadding(dp(14),dp(12),dp(14),dp(12));u.setBackground(shape(CARD,18));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.gravity=Gravity.END;lp.leftMargin=dp(35);messages.addView(u,lp);
        }
        JSONArray jobs=arr(b,"jobs");for(int j=0;j<jobs.length();j++){JSONObject x=jobs.optJSONObject(j);if(x==null)continue;gap(messages,12);TextView who=label(text(x,"agent"),14,0xffb6cce5);who.setTypeface(null,Typeface.BOLD);add(messages,who);
            String st=text(x,"state");if("COMPLETE".equals(st)){TextView reply=label(text(x,"reply"),16,FG);reply.setTextIsSelectable(true);reply.setLineSpacing(dp(3),1);reply.setPadding(0,dp(6),0,dp(10));add(messages,reply);}
            else{add(messages,label(stateName(st)+" / "+text(x,"detail"),13,MUTED));if(!"STOPPED".equals(st)){String job=text(x,"id"),selected=room;Button bStop=button("追跡停止",()->{if(selected.equals(room))command(obj("op","room_stop","room",selected,"id",job));});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);messages.addView(bStop,lp);}}
        }gap(messages,14);
    }
    void loadOlder(){
        if(busy||cursor<=0||session==null)return;final Session c=session;final long before=cursor;final String selected=room;
        request(()->c.api(obj("op","room_read","room",selected,"before",before)),r->{
            JSONArray a=arr(r,"history"),merged=new JSONArray();for(int i=0;i<a.length();i++)merged.put(a.opt(i));for(int i=0;i<older.length();i++)merged.put(older.opt(i));older=merged;cursor=r.optLong("older",0);historyKey="";render(false);
        },null,false);
    }

    // Native chat client; the optional management view is restricted to the server.
    private static final class Rejected extends IOException { Rejected(String message){super(message);} }
    private static final class Session {
        final String host,origin,auth;String csrf="";
        Session(String host,String password){
            String[] p=host.split("\\.",-1);if(p.length!=4)throw new IllegalArgumentException("Tailscale IPv4を入力してください");
            int[] n=new int[4];for(int i=0;i<4;i++){if(!p[i].matches("0|[1-9][0-9]{0,2}"))throw new IllegalArgumentException("IPv4形式が不正です");n[i]=Integer.parseInt(p[i]);if(n[i]>255)throw new IllegalArgumentException("IPv4形式が不正です");}
            if(n[0]!=100||n[1]<64||n[1]>127)throw new IllegalArgumentException("Tailscale IPv4（100.64～100.127）に限定しています");
            if(password.isEmpty()||password.indexOf('\r')>=0||password.indexOf('\n')>=0)throw new IllegalArgumentException("パスワードを入力してください");
            this.host=host;origin="http://"+host+":8768";auth="Basic "+android.util.Base64.encodeToString(("admin:"+password).getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP);
        }
        private String exchange(String path,JSONObject data)throws Exception{
            HttpURLConnection c=(HttpURLConnection)new URL(origin+path).openConnection(Proxy.NO_PROXY);
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(7000);c.setReadTimeout(18000);c.setUseCaches(false);c.setRequestProperty("Authorization",auth);
            try{
                if(data!=null){byte[] raw=data.toString().getBytes(StandardCharsets.UTF_8);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Origin",origin);c.setRequestProperty("X-CSRF-Token",csrf);c.setFixedLengthStreamingMode(raw.length);try(OutputStream out=c.getOutputStream()){out.write(raw);}}
                int code=c.getResponseCode();if(code==401)throw new IOException("認証に失敗しました。パスワードを確認してください");
                InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();
                String s="";if(in!=null){try(InputStream stream=in;ByteArrayOutputStream b=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=stream.read(buf))!=-1){if(b.size()+n>4000000)throw new IOException("応答が大きすぎます");b.write(buf,0,n);}s=new String(b.toByteArray(),StandardCharsets.UTF_8);}}
                if(code<200||code>=300){String msg="HTTP "+code;try{msg=new JSONObject(s).optString("error",msg);}catch(JSONException ignored){}if(code==403)csrf="";if(code>=400&&code<500)throw new Rejected(msg);throw new IOException(msg);}
                return s;
            }finally{c.disconnect();}
        }
        JSONObject api(JSONObject d)throws Exception{
            if(csrf.isEmpty()){
                JSONObject authSession=new JSONObject(exchange("/api/session",null));
                csrf=authSession.optString("csrf","");if(!csrf.matches("[a-f0-9]{64}"))throw new IOException("対応するCOLOSSEUMサーバーが必要です");
            }
            JSONObject r=new JSONObject(exchange("/api/live",d));if(!r.optBoolean("ok"))throw new Rejected(r.optString("error","サーバー処理失敗"));return r;
        }
    }
}
