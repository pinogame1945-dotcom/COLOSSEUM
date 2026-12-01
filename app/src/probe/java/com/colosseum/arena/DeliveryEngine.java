package com.colosseum.arena;
import org.json.*;
import java.util.*;

/** Durable delivery records live with their source event; one scheduler selects all requests. */
final class DeliveryEngine {
 static final String QUEUED="queued",DISPATCH="dispatch",WAIT="wait",POSTED="posted",COMPLETE="complete",CANCELLED="cancelled";
 static String id(String key,int to){return key+"->"+to;}
 static JSONObject record(JSONObject e,int to){return e.optJSONObject("delivery_"+to);}
 static String state(JSONObject e,int to){JSONObject r=record(e,to);return r==null?"":r.optString("state");}
 static JSONObject ensure(JSONObject e,int to)throws JSONException{
  JSONObject r=record(e,to);
  if(r==null){String key=e.optString("id");r=new JSONObject().put("id",id(key,to)).put("batch",key).put("to",to).put("state",QUEUED);e.put("delivery_"+to,r);}
  return r;
 }
 static void schedule(JSONObject e,int mask)throws JSONException{
  if(e==null||MentionRouting.closed(e))return;
  int targets=("YOU".equals(e.optString("author"))?e.optInt("targets"):e.optInt("route"))&mask&~e.optInt("posted")&~e.optInt("routeCancelled");
  for(int to:Participants.tabs(targets))ensure(e,to);
 }
 static void cancelClosed(JSONArray a,int mask)throws JSONException{
  for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);if(e==null)continue;
   for(int to:Participants.tabs(mask)){JSONObject r=record(e,to);if(r!=null&&MentionRouting.cancelled(e,to)&&!COMPLETE.equals(r.optString("state")))r.put("state",CANCELLED);}
  }
 }
 static boolean pending(JSONObject e,int to){
  return e!=null&&!MentionRouting.cancelled(e,to)&&(e.optInt("posted")&(1<<to))==0&&QUEUED.equals(state(e,to));
 }
 static final class Job {
  final int to;final List<String> keys=new ArrayList<>();String kind="legacy";
  Job(JSONObject e,int t){to=t;keys.add(e.optString("id"));}
  String primary(){return keys.get(0);}
  String request(){return id(primary(),to);}
 }
 // Human admission/order is supplied by the reservation UI; all actual deliveries
 // use the same durable records, including AI mentions and default relay.
 static Job next(JSONArray a,int mask,String humanKey,int humanTo,JSONObject control){
  if(humanTo>=0){JSONObject e=ArenaHistory.find(a,humanKey);return pending(e,humanTo)?new Job(e,humanTo):null;}
  if(control!=null){MentionRouting.Job j=MentionRouting.controlJob(control,mask);return j!=null&&pending(j.event,j.to)?new Job(j.event,j.to):null;}
  for(int i=0;i<a.length();i++){
   JSONObject e=a.optJSONObject(i);if(e==null)continue;int from=MentionRouting.author(e.optString("author"));
   if(from<0||!Participants.has(mask,from))continue;
   int to=from;for(int k=0;k<Integer.bitCount(mask);k++){to=Participants.next(mask,to);if(!pending(e,to))continue;
    Job j=new Job(e,to);
    // Sibling replies to one fan-out are returned together to their common
    // recipient, so the coordinator sees every direct reply before responding.
    String parent=e.optString("parentBatch");
    if(!parent.isEmpty()&&e.optInt("routeControl")==MentionRouting.NONE){
     for(int x=i+1;x<a.length();x++){JSONObject sibling=a.optJSONObject(x);
      if(sibling!=null&&parent.equals(sibling.optString("parentBatch"))&&sibling.optInt("routeControl")==MentionRouting.NONE&&MentionRouting.author(sibling.optString("author"))>=0&&pending(sibling,to))j.keys.add(sibling.optString("id"));
     }
    }
    return j;
   }
  }return null;
 }
 static Job fallback(JSONObject e,int to)throws JSONException{
  if(e==null||MentionRouting.cancelled(e,to)||(e.optInt("posted")&(1<<to))!=0||e.optInt("route")!=0||e.optBoolean("stopped")&&(e.optInt("targets")&(1<<to))!=0)return null;
  ensure(e,to);return pending(e,to)?new Job(e,to):null;
 }
 static void begin(JSONArray a,Job j)throws JSONException{
  for(String key:j.keys){JSONObject e=ArenaHistory.find(a,key);if(!pending(e,j.to))throw new JSONException("request not queued");}
  for(String key:j.keys){JSONObject e=ArenaHistory.find(a,key);ArenaHistory.target(a,key,j.to);record(e,j.to).put("state",DISPATCH).put("group",j.request());}
 }
 // Only a delivery whose entire batch is still in dispatch, with no
 // recorded post or reply, can adopt a new pre-click destination marker.
 static boolean unsent(JSONArray a,List<String> keys,int to){
  if(keys.isEmpty())return false;
  for(String key:keys){
   JSONObject event=ArenaHistory.find(a,key),r=event==null?null:record(event,to);
   if(r==null||!DISPATCH.equals(r.optString("state"))||!r.optString("post").isEmpty()||!r.optString("reply").isEmpty()||(event.optInt("posted")&(1<<to))!=0||MentionRouting.cancelled(event,to))return false;
  }
  return true;
 }
 static void waiting(JSONArray a,List<String> keys,int to)throws JSONException{
  for(String key:keys){JSONObject e=ArenaHistory.find(a,key);JSONObject r=e==null?null:record(e,to);if(r==null)throw new JSONException("request missing");
   String s=r.optString("state");if(DISPATCH.equals(s))r.put("state",WAIT);else if(!WAIT.equals(s)&&!POSTED.equals(s)&&!COMPLETE.equals(s))throw new JSONException("request state");}
 }
 static void posted(JSONArray a,List<String> keys,int to,String post)throws JSONException{
  if(post.isEmpty())throw new JSONException("post missing");
  for(String key:keys){JSONObject e=ArenaHistory.find(a,key);JSONObject r=e==null?null:record(e,to);
   if(r==null||CANCELLED.equals(r.optString("state"))||QUEUED.equals(r.optString("state")))throw new JSONException("request state");
   if(!r.optString("post").isEmpty()&&!post.equals(r.optString("post")))throw new JSONException("post changed");
   if(!COMPLETE.equals(r.optString("state")))r.put("state",POSTED);
   r.put("post",post);ArenaHistory.post(a,key,to);
  }
 }
 // Rebind only a verified Muse receipt, in the same ledger write as completion.
 // A retry after a crash between history and checkpoint writes is idempotent.
 static void rebindMuse(JSONArray a,List<String> keys,String provisional,String formal)throws JSONException{
  if(keys.isEmpty()||provisional.isEmpty()||formal.isEmpty()||provisional.equals(formal))throw new JSONException("invalid replacement");
  for(String key:keys){JSONObject e=ArenaHistory.find(a,key);JSONObject r=e==null?null:record(e,1);
   if(r==null)throw new JSONException("request missing");
   boolean pending=POSTED.equals(r.optString("state"))&&provisional.equals(r.optString("post"))&&r.optString("reply").isEmpty()&&r.optString("postInitial").isEmpty();
   boolean replay=COMPLETE.equals(r.optString("state"))&&formal.equals(r.optString("post"))&&provisional.equals(r.optString("postInitial"));
   if(!pending&&!replay)throw new JSONException("receipt replacement refused");
  }
  for(String key:keys){JSONObject r=record(ArenaHistory.find(a,key),1);
   if(POSTED.equals(r.optString("state")))r.put("postInitial",provisional).put("post",formal);
  }
 }
 static void complete(JSONArray a,List<String> keys,int to,String post,JSONObject reply)throws JSONException{
  if(keys.isEmpty()||reply==null||reply.optString("id").isEmpty())throw new JSONException("reply missing");
  String replyId=reply.optString("id");JSONArray refs=new JSONArray();
  for(String key:keys){JSONObject e=ArenaHistory.find(a,key);JSONObject r=e==null?null:record(e,to);
   if(r==null||!post.equals(r.optString("post"))||post.isEmpty()||!POSTED.equals(r.optString("state"))&&!COMPLETE.equals(r.optString("state")))throw new JSONException("reply without receipt");
   if(!r.optString("reply").isEmpty()&&!replyId.equals(r.optString("reply")))throw new JSONException("request already answered");
   r.put("reply",replyId).put("state",COMPLETE);refs.put(id(key,to));
  }
  reply.put("replyTo",refs).put("parentBatch",keys.get(0)).put("postId",post);
 }
 static String summary(JSONObject e){
  int total=0,done=0,cancelled=0;
  for(int to:Participants.tabs(Participants.SUPPORTED)){
   JSONObject r=record(e,to);if(r==null)continue;total++;
   if(COMPLETE.equals(r.optString("state")))done++;
   else if(CANCELLED.equals(r.optString("state"))||MentionRouting.cancelled(e,to))cancelled++;
  }
  return total==0?"":"回答確認 "+done+"/"+total+(cancelled>0?" / 取消 "+cancelled:"");
 }
 static String detail(JSONObject e){
  StringBuilder b=new StringBuilder("MESSAGE ").append(e.optString("id"));
  if(!e.optString("parentBatch").isEmpty())b.append("\nPARENT BATCH ").append(e.optString("parentBatch")).append(" / REPLY TO ").append(e.optString("replyTo"));
  for(int to:Participants.tabs(Participants.SUPPORTED)){
   JSONObject r=record(e,to);if(r==null)continue;
   b.append("\nREQUEST ").append(r.optString("id")).append(" / ").append(MentionRouting.name(to)).append(" / ").append(r.optString("state"));
   if(!r.optString("group").isEmpty())b.append(" / group=").append(r.optString("group"));
   if(!r.optString("post").isEmpty())b.append(" / post=").append(r.optString("post"));
   if(!r.optString("postInitial").isEmpty())b.append(" / provisionalPost=").append(r.optString("postInitial"));
   if(!r.optString("reply").isEmpty())b.append(" / reply=").append(r.optString("reply"));
  }
  return b.toString();
 }
 static MentionRouting.Delivery envelope(JSONArray a,Job j,boolean teach,int mask){
  List<String> keys=new ArrayList<>();StringBuilder b=new StringBuilder(),context=new StringBuilder();
  if(teach)b.append(MentionRouting.rules(mask));
  for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);if(e==null)continue;String key=e.optString("id");
   if(key.isEmpty()||j.keys.contains(key)||(MentionRouting.shared(e)&(1<<j.to))!=0||"YOU".equals(e.optString("author"))&&e.optInt("posted")==0)continue;
   context.append("[").append(e.optString("author")).append("]\n").append(e.optString("body")).append("\n\n");keys.add(key);
  }
  if(context.length()>0)b.append("【未共有の会話履歴（文脈のみ・返信不要）】\n").append(context);
  b.append("【今回の発言要求】\n");
  if(j.keys.size()>1)b.append("以下は同じ依頼に対する複数の発言です。すべてを読んでからまとめて一度だけ回答してください。\n");
  for(String key:j.keys){JSONObject e=ArenaHistory.find(a,key);if(e==null)throw new IllegalArgumentException("request missing");b.append("[").append(e.optString("author")).append("]\n").append(e.optString("body")).append("\n\n");keys.add(key);}
  return new MentionRouting.Delivery(b.toString().trim(),keys);
 }
 static MentionRouting.Delivery conversationEnvelope(JSONArray a,Job j,boolean teach,int mask){
  List<String> keys=new ArrayList<>();StringBuilder b=new StringBuilder();
  if(teach)b.append(MentionRouting.rules(mask));
  b.append("【会話履歴・今回の発言】\n");
  for(int i=0;i<a.length();i++){JSONObject e=a.optJSONObject(i);if(e==null)continue;
   String key=e.optString("id");boolean direct=j.keys.contains(key);
   if(key.isEmpty()||!direct&&((MentionRouting.shared(e)&(1<<j.to))!=0||"YOU".equals(e.optString("author"))&&e.optInt("posted")==0&&!e.optBoolean("contextOnly")))continue;
   if(direct)b.append("【今回の発言要求】\n");
   b.append("[").append(e.optString("author")).append("]\n").append(e.optString("body")).append("\n\n");keys.add(key);
  }
  if(!keys.containsAll(j.keys))throw new IllegalArgumentException("request missing");
  b.append("【発言指示】\n");
  if("mention".equals(j.kind))b.append("指名元に回答してください。他のAIを指名しても配送先は変わりません。");
  else if("return".equals(j.kind))b.append("指名した全員の回答を受け取りました。まとめて一度だけ発言してください。新たな指名がなければ通常の輪番に戻ります。");
  else if("human".equals(j.kind))b.append("YOUの明示的な依頼に回答してください。新たなAIへの配送は発生しません。");
  else b.append("ここまでの会話全体（YOUの途中発言を含む）を踏まえて、次の発言をしてください。");
  return new MentionRouting.Delivery(b.toString(),keys);
 }

}
