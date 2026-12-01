package com.colosseum.arena;
import org.json.*;
import java.util.*;
/** Final-line routing and per-recipient delivery ledger. Context sharing never consumes a directed request. */
final class MentionRouting {
 static String name(int i){return i==0?"ChatGPT":i==1?"モガドール":i==3?"Grok":i==4?"DeepSeek":"Claude";}
 static int author(String s){for(int i:new int[]{0,1,3,4,5})if(name(i).equals(s))return i;return -1;}
 static final int NONE=0,YOU=1,STOP=2;
 private static String[] tokens(String text){
  String[] lines=text.trim().split("\\R",-1);if(lines.length==0)return new String[0];
  String line=lines[lines.length-1].trim();
  if(!line.matches("(?i)@(?:ChatGPT|モガドール|Muse|Grok|DeepSeek|Claude|ALL|YOU|STOP)(?:[ \\t　]+@(?:ChatGPT|モガドール|Muse|Grok|DeepSeek|Claude|ALL|YOU|STOP))*"))return new String[0];
  boolean fenced=false;for(int i=0;i<lines.length-1;i++)if(lines[i].trim().startsWith("\u0060\u0060\u0060")||lines[i].trim().startsWith("~~~"))fenced=!fenced;
  return fenced?new String[0]:line.split("[ \\t　]+");
 }
 static int control(String text){
  int result=NONE;
  for(String token:tokens(text)){
   if(token.equalsIgnoreCase("@STOP"))return STOP;
   if(token.equalsIgnoreCase("@YOU"))result=YOU;
  }
  return result;
 }
 static int targets(String text,int mask,int from){
  int result=0;
  // STOP is terminal even when an AI mistakenly appends another mention.
  if(from>=0&&control(text)==STOP)return 0;
  for(String token:tokens(text)){
   String n=token.substring(1);
   if(n.equalsIgnoreCase("ALL"))result|=mask;
   else if(n.equalsIgnoreCase("Muse"))result|=2;
   else for(int i:Participants.tabs(mask))if(name(i).equalsIgnoreCase(n))result|=1<<i;
  }
  return result&mask&~(from<0?0:1<<from);
 }
 static String rules(int mask){
  StringBuilder names=new StringBuilder();for(int i:Participants.tabs(mask)){if(names.length()>0)names.append(" / ");names.append("@").append(name(i));}
  return "【COLOSSEUM 共通通信規約】\n参加者: YOU（人間） / "+names+"\n"
   +"次の発言先または停止条件を指定する場合は、回答末尾の独立した1行にメンションを書いてください。複数は空白区切り、@ALL は自分以外の全参加AI。メンションなしは通常順。本文中の言及は宛先指定になりません。\n"
   +"人間の判断・回答が必要なら末尾に @YOU と書くと自動中継が停止し、YOUの発言待ちになります。@YOU @Claude のように併記した場合は指定AIの回答を得てから停止します。\n"
   +"議論・作業が完了し、追加回答が不要なら結論を述べた後、末尾に @STOP と書いてください。アプリが自動中継を終了します。@STOP は他のメンションより優先されます。@ALL は人間を含みません。\n"
   +"通常は固定順の輪番です。指名されたAIは指名元にのみ回答し、第三者へのメンションは配送を発生させません。複数指名は全員の回答を揃えて指名元へ一括返却します。指名元のメンションなし発言で元の輪番に戻ります。\n"
   +"未共有履歴とYOUの途中発言を含め、会話全体を踏まえて発言してください。他AIの役を演じず、YOUの指示を優先してください。不要な反復を避けてください。\n"
   +"本文はプレーンテキストで書き、コードブロック、Markdown表、数式表示、特殊ウィジェットを使わないでください。URLはそのまま記載し、コードや構造化データは共通Dropboxのファイルで共有してください。\n\n";
 }
 static int shared(JSONObject e){int a=author(e.optString("author"));return e.optInt("shared")|e.optInt("posted")|(a<0?0:1<<a);}
 static void plan(JSONObject e,int mask)throws JSONException{
  if(e==null||author(e.optString("author"))<0||e.optBoolean("routePlanned")||closed(e))return;
  e.put("routePlanned",true).put("route",targets(e.optString("body"),mask,author(e.optString("author")))).put("routeControl",control(e.optString("body")));
 }
 // A delivery request has a lifecycle independent of the conversation ledger.
 static boolean closed(JSONObject e){return e.optBoolean("routeClosed");}
 static int pendingMask(JSONObject e,int mask){return closed(e)?0:e.optInt("route")&mask&~e.optInt("posted")&~e.optInt("routeCancelled");}
 static boolean cancelled(JSONObject e,int to){return closed(e)||(e.optInt("routeCancelled")&(1<<to))!=0;}
 // Called only for an explicitly new run, never for ordinary resume.
 // Preserve actual receipts and shared context; never pretend an uncertain post succeeded.
 static int abandonPrevious(JSONArray a)throws JSONException{
  int count=0;
  for(int i=0;i<a.length();i++){
   JSONObject e=a.optJSONObject(i);if(e==null)continue;
   int outstanding=(e.optInt("route")|e.optInt("targets"))&~e.optInt("posted")&~e.optInt("routeCancelled");
   if(outstanding!=0){e.put("routeCancelled",e.optInt("routeCancelled")|outstanding);count+=Integer.bitCount(outstanding);}
   if(author(e.optString("author"))>=0)e.put("routeClosed",true);
  }
  return count;
 }
 // A boundary has no active click/dispatch/wait to recover. Older versions could
 // leave an attempted, stopped route here after replacing a checkpoint.
 // Retire only those uncertain attempted destinations, not untouched recipients.
 static int retireStaleAttempts(JSONArray a)throws JSONException{
  int count=0;
  for(int i=0;i<a.length();i++){
   JSONObject e=a.optJSONObject(i);
   if(e==null||closed(e)||author(e.optString("author"))<0||!e.optBoolean("stopped"))continue;
   int uncertain=e.optInt("targets")&~e.optInt("posted")&~e.optInt("routeCancelled");
   if(uncertain!=0){e.put("routeCancelled",e.optInt("routeCancelled")|uncertain);count+=Integer.bitCount(uncertain);}
  }
  return count;
 }
 // Controls are only taken from planned, live assistant events, never from shared text.
 static JSONObject pendingControl(JSONArray a,int mask,int kind){
  for(int i=0;i<a.length();i++){
   JSONObject e=a.optJSONObject(i);if(e==null||closed(e)||e.optBoolean("controlDone")||e.optInt("routeControl")!=kind)continue;
   int from=author(e.optString("author"));if(from>=0&&Participants.has(mask,from))return e;
  }return null;
 }
 static Job controlJob(JSONObject e,int mask){
  int from=author(e.optString("author")),p=pendingMask(e,mask);
  if(from<0||p==0)return null;
  int t=from;for(int i=0;i<Integer.bitCount(mask);i++){t=Participants.next(mask,t);if((p&(1<<t))!=0)return new Job(e,t);}
  return null;
 }
 static void consumeControl(JSONObject e)throws JSONException{e.put("controlDone",true);}
 static final class Job{final JSONObject event;final int to;Job(JSONObject e,int t){event=e;to=t;}}
 static Job pending(JSONArray a,int mask){
  for(int i=0;i<a.length();i++){
   JSONObject e=a.optJSONObject(i);if(e==null)continue;int from=author(e.optString("author"));
   if(from<0||!Participants.has(mask,from))continue;
   int pending=pendingMask(e,mask)&~(1<<from);
   int t=from;for(int j=0;j<Integer.bitCount(mask);j++){t=Participants.next(mask,t);if((pending&(1<<t))!=0)return new Job(e,t);}
  }return null;
 }
 static final class Delivery{final String body;final List<String> keys;Delivery(String b,List<String> k){body=b;keys=k;}}
 static Delivery delivery(JSONArray a,String request,int to,boolean teach,int mask){
  JSONObject current=ArenaHistory.find(a,request);if(current==null)throw new IllegalArgumentException("request missing");
  List<String> keys=new ArrayList<>();StringBuilder b=new StringBuilder(),context=new StringBuilder();
  if(teach)b.append(rules(mask));
  for(int i=0;i<a.length();i++){
   JSONObject e=a.optJSONObject(i);if(e==null)continue;String key=e.optString("id"),who=e.optString("author");
   if(key.isEmpty()||key.equals(request)||(shared(e)&(1<<to))!=0)continue;
   if("YOU".equals(who)&&e.optInt("posted")==0)continue;
   context.append("[").append(who).append("]\n").append(e.optString("body")).append("\n\n");keys.add(key);
  }
  if(context.length()>0)b.append("【未共有の会話履歴（文脈のみ）】\n").append(context).append("【今回の発言要求】\n");
  b.append("[").append(current.optString("author")).append("]\n").append(current.optString("body"));
  keys.add(request);return new Delivery(b.toString(),keys);
 }
 static void confirm(JSONArray a,List<String> keys,String request,int to)throws JSONException{
  for(String key:keys){JSONObject e=ArenaHistory.find(a,key);if(e==null)throw new JSONException("shared event missing");e.put("shared",shared(e)|(1<<to));}
  ArenaHistory.post(a,request,to);
 }
}
