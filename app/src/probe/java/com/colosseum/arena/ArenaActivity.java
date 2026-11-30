package com.colosseum.arena;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public final class ArenaActivity extends Activity {
 private static final String[] CHANNELS={"general","debate","research"};
 private static final String[] AUTHORS={"YOU","ChatGPT","モガドール"};
 private final Map<String,JSONArray> rooms=new LinkedHashMap<>();
 private String room="general";
 private LinearLayout messages;
 private ScrollView scroll;
 private Spinner authors;
 private EditText draft;
 private TextView header;
 private final int BG=0xff15171e, CARD=0xff232733, FG=0xffe8eaf0, MUTED=0xffa0aabd, BLUE=0xff91afff;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
  load();
  if(state!=null&&rooms.containsKey(state.getString("room")))room=state.getString("room");
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);root.setPadding(dp(12),dp(8),dp(12),dp(8));
  LinearLayout top=new LinearLayout(this);TextView brand=label("COLOSSEUM / ARENA",20,FG);brand.setTypeface(null,Typeface.BOLD);top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  Button browser=button("BROWSER");top.addView(browser);browser.setOnClickListener(v->finish());root.addView(top);
  Button auto=button("AUTO LAB / 自動中継試験");root.addView(auto);auto.setOnClickListener(v->startActivity(new Intent(this,AutoLabActivity.class)));
  root.addView(label("YOU  •  ChatGPT  •  モガドール   |   承認中継",12,MUTED));
  LinearLayout tabs=new LinearLayout(this);for(String c:CHANNELS){Button b=button("# "+c);tabs.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{room=c;render();});}root.addView(tabs);
  header=label("",14,BLUE);root.addView(header);
  scroll=new ScrollView(this);messages=new LinearLayout(this);messages.setOrientation(1);scroll.addView(messages);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout meta=new LinearLayout(this);authors=new Spinner(this);
  ArrayAdapter<String> aa=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,AUTHORS);aa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);authors.setAdapter(aa);meta.addView(authors,new LinearLayout.LayoutParams(0,-2,1));
  Button paste=button("貼付");meta.addView(paste);paste.setOnClickListener(v->paste());Button clear=button("履歴消去");meta.addView(clear);clear.setOnClickListener(v->clearRoom());root.addView(meta);
  draft=new EditText(this);draft.setTextColor(FG);draft.setHintTextColor(MUTED);draft.setHint("発言を入力、または手動でコピーした回答を貼付");draft.setMaxLines(5);root.addView(draft,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout actions=new LinearLayout(this);
  Button save=button("記録");actions.addView(save,new LinearLayout.LayoutParams(0,-2,1));save.setOnClickListener(v->record());
  Button g=button("ChatGPTへ");actions.addView(g,new LinearLayout.LayoutParams(0,-2,1));g.setOnClickListener(v->open(0));
  Button m=button("モガドールへ");actions.addView(m,new LinearLayout.LayoutParams(0,-2,1));m.setOnClickListener(v->open(1));root.addView(actions);
  root.addView(label("記録は端末内のみ。ブラウザの承認中継は #debate に記録されます。発言タップでコピー。",11,MUTED));
  setContentView(root);
  if(state!=null){draft.setText(state.getString("draft",""));authors.setSelection(Math.max(0,Math.min(2,state.getInt("author",0))));}
  render();
 }
 private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(dp(5),dp(5),dp(5),dp(5));return t;}
 private Button button(String s){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextSize(12);return b;}
 private void load(){
  try{JSONObject all=new JSONObject(getSharedPreferences("arena_v3",MODE_PRIVATE).getString("rooms","{}"));for(String c:CHANNELS){JSONArray a=all.optJSONArray(c);rooms.put(c,a==null?new JSONArray():a);}}
  catch(JSONException e){for(String c:CHANNELS)rooms.put(c,new JSONArray());}
 }
 private void persist(){
  JSONObject all=new JSONObject();try{for(String c:CHANNELS)all.put(c,rooms.get(c));getSharedPreferences("arena_v3",MODE_PRIVATE).edit().putString("rooms",all.toString()).apply();}
  catch(JSONException e){Toast.makeText(this,"保存失敗",Toast.LENGTH_SHORT).show();}
 }
 private void render(){
  header.setText("# "+room+"  |  "+rooms.get(room).length()+"件");
  messages.removeAllViews();JSONArray a=rooms.get(room);
  for(int i=0;i<a.length();i++){
   JSONObject entry=a.optJSONObject(i);if(entry==null)continue;
   String author=entry.optString("author"),body=entry.optString("body");
   LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setBackgroundColor(CARD);card.setPadding(dp(7),dp(3),dp(7),dp(3));
   TextView name=label(author+"  /  "+entry.optString("mode","手動記録"),12,"YOU".equals(author)?FG:BLUE);name.setTypeface(null,Typeface.BOLD);card.addView(name);
   TextView content=label(body,16,FG);card.addView(content);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(4),0,dp(4));messages.addView(card,p);
   View.OnClickListener copy=v->copy(body);card.setOnClickListener(copy);content.setOnClickListener(copy);
  }
  scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
 }
 private void copy(String s){
  android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  c.setPrimaryClip(ClipData.newPlainText("COLOSSEUM message",s));Toast.makeText(this,"コピーしました",Toast.LENGTH_SHORT).show();
 }
 private void paste(){
  android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
  ClipData d=c.getPrimaryClip();if(d==null||d.getItemCount()==0)return;
  CharSequence s=d.getItemAt(0).getText();if(s==null)return;
  if(s.length()>16000){Toast.makeText(this,"16000文字以内",Toast.LENGTH_SHORT).show();return;}
  draft.setText(s);draft.setSelection(draft.length());
 }
 private void record(){
  String body=draft.getText().toString().trim();if(body.isEmpty())return;
  if(body.length()>16000){Toast.makeText(this,"16000文字以内",Toast.LENGTH_SHORT).show();return;}
  try{
   JSONArray a=rooms.get(room);a.put(new JSONObject().put("author",AUTHORS[authors.getSelectedItemPosition()]).put("body",body).put("time",System.currentTimeMillis()));
   while(a.length()>200)a.remove(0);persist();draft.setText("");render();
  }catch(JSONException e){Toast.makeText(this,"記録失敗",Toast.LENGTH_SHORT).show();}
 }
 private void open(int tab){
  if(draft.length()>0){
   new AlertDialog.Builder(this).setMessage("入力中の文章をコピーしてブラウザへ移動します。ブラウザで手動送信してください。記録は別途必要です。")
    .setNegativeButton("取消",null).setPositiveButton("コピーして移動",(d,w)->{copy(draft.getText().toString());go(tab);}).show();
  }else go(tab);
 }
 private void go(int tab){setResult(RESULT_OK,new Intent().putExtra("tab",tab));finish();}
 private void clearRoom(){new AlertDialog.Builder(this).setMessage("# "+room+" のARENA履歴を削除します。ブラウザの履歴やログイン状態には影響しません。").setNegativeButton("取消",null).setPositiveButton("消去",(d,w)->{rooms.put(room,new JSONArray());persist();render();}).show();}
 @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putString("room",room);out.putString("draft",draft.getText().toString());out.putInt("author",authors.getSelectedItemPosition());}
}
