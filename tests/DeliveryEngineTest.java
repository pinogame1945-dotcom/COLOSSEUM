package com.colosseum.arena;
import org.json.*;
import java.util.*;
public final class DeliveryEngineTest {
 static void yes(boolean b){if(!b)throw new AssertionError();}
 static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 static JSONObject msg(JSONArray a,String key,String who,String body)throws JSONException{
  JSONObject e=new JSONObject().put("id",key).put("author",who).put("body",body);a.put(e);return e;
 }
 static void deliver(JSONArray a,DeliveryEngine.Job job,String post,JSONObject reply,int mask)throws JSONException{
  DeliveryEngine.begin(a,job);
  DeliveryEngine.waiting(a,job.keys,job.to);
  DeliveryEngine.posted(a,job.keys,job.to,post);
  DeliveryEngine.complete(a,job.keys,job.to,post,reply);
  MentionRouting.plan(reply,mask);DeliveryEngine.schedule(reply,mask);
 }
 public static void main(String[] args)throws Exception{
  int mask=35;
  JSONArray a=new JSONArray();
  JSONObject g=msg(a,"g","ChatGPT","評価してください\n@ALL");MentionRouting.plan(g,mask);DeliveryEngine.schedule(g,mask);
  DeliveryEngine.Job first=DeliveryEngine.next(a,mask,"",-1,null);eq(first.to,1);
  JSONObject m=msg(a,"m","モガドール","評価A\n@ChatGPT");deliver(a,first,"post1",m,mask);
  DeliveryEngine.Job second=DeliveryEngine.next(a,mask,"",-1,null);eq(second.primary(),"g");eq(second.to,5);
  JSONObject c=msg(a,"c","Claude","評価B\n@ChatGPT");deliver(a,second,"post2",c,mask);
  DeliveryEngine.Job back=DeliveryEngine.next(a,mask,"",-1,null);eq(back.to,0);eq(back.keys,List.of("m","c"));
  MentionRouting.Delivery envelope=DeliveryEngine.envelope(a,back,false,mask);
  yes(envelope.body.contains("【今回の発言要求】"));yes(envelope.body.contains("評価A"));yes(envelope.body.contains("評価B"));
  yes(envelope.body.indexOf("評価A")>envelope.body.indexOf("【今回の発言要求】"));
  yes(envelope.body.indexOf("評価B")>envelope.body.indexOf("【今回の発言要求】"));
  JSONObject end=msg(a,"end","ChatGPT","完了\n@STOP");deliver(a,back,"post3",end,mask);
  eq(DeliveryEngine.state(m,0),DeliveryEngine.COMPLETE);eq(DeliveryEngine.state(c,0),DeliveryEngine.COMPLETE);
  eq(DeliveryEngine.record(m,0).optString("reply"),"end");eq(DeliveryEngine.record(c,0).optString("reply"),"end");
  eq(DeliveryEngine.record(m,0).optString("post"),"post3");
  yes(DeliveryEngine.next(a,mask,"",-1,null)==null);
  DeliveryEngine.complete(a,back.keys,0,"post3",end); // identical recovery is idempotent
  boolean rejected=false;try{DeliveryEngine.begin(a,back);}catch(JSONException e){rejected=true;}yes(rejected);
  rejected=false;try{DeliveryEngine.complete(a,back.keys,0,"other",end);}catch(JSONException e){rejected=true;}yes(rejected);
  JSONArray h=new JSONArray();ArenaHistory.reserve(h,"you","YOU","全員へ",mask,1);
  JSONObject human=ArenaHistory.find(h,"you");DeliveryEngine.schedule(human,mask);
  DeliveryEngine.Job j=DeliveryEngine.next(h,mask,"you",1,null);eq(j.primary(),"you");eq(j.to,1);
  JSONObject reply=msg(h,"a","モガドール","意見\n@Claude");deliver(h,j,"post4",reply,mask);
  eq(DeliveryEngine.next(h,mask,"you",5,null).primary(),"you"); // human batch before child mentions
  MentionRouting.abandonPrevious(h);DeliveryEngine.cancelClosed(h,mask);
  eq(DeliveryEngine.state(human,1),DeliveryEngine.COMPLETE);eq(DeliveryEngine.state(human,5),DeliveryEngine.CANCELLED);eq(DeliveryEngine.state(reply,5),DeliveryEngine.CANCELLED);
  yes(DeliveryEngine.next(h,mask,"",-1,null)==null);
  JSONArray v=new JSONArray();JSONObject source=msg(v,"source","ChatGPT","long");
  DeliveryEngine.Job remap=DeliveryEngine.fallback(source,1);
  DeliveryEngine.begin(v,remap);DeliveryEngine.waiting(v,remap.keys,1);DeliveryEngine.posted(v,remap.keys,1,"temporary");
  JSONObject result=msg(v,"result","モガドール","verified");
  DeliveryEngine.rebindMuse(v,remap.keys,"temporary","formal");
  DeliveryEngine.complete(v,remap.keys,1,"formal",result);
  eq(DeliveryEngine.record(source,1).optString("postInitial"),"temporary");
  eq(DeliveryEngine.record(source,1).optString("post"),"formal");
  eq(DeliveryEngine.record(source,1).optString("state"),DeliveryEngine.COMPLETE);
  DeliveryEngine.rebindMuse(v,remap.keys,"temporary","formal");
  DeliveryEngine.complete(v,remap.keys,1,"formal",result);
  rejected=false;try{DeliveryEngine.rebindMuse(v,remap.keys,"formal","different");}catch(JSONException e){rejected=true;}yes(rejected);
  JSONArray z=new JSONArray();
  JSONObject x=msg(z,"x","Claude","answer A"),y=msg(z,"y","モガドール","answer B");
  DeliveryEngine.Job batch=DeliveryEngine.fallback(x,0);
  DeliveryEngine.ensure(y,0);batch.keys.add("y");
  yes(!DeliveryEngine.unsent(z,batch.keys,0));
  DeliveryEngine.begin(z,batch);
  yes(DeliveryEngine.unsent(z,batch.keys,0));
  ArenaHistory.stop(z,"x");yes(DeliveryEngine.unsent(z,batch.keys,0));
  yes(!DeliveryEngine.unsent(z,List.of(),0));
  yes(!DeliveryEngine.unsent(z,List.of("missing"),0));
  DeliveryEngine.record(y,0).put("post","unexpected");
  yes(!DeliveryEngine.unsent(z,batch.keys,0));
  DeliveryEngine.record(y,0).put("post","");
  DeliveryEngine.record(y,0).put("state",DeliveryEngine.CANCELLED);
  yes(!DeliveryEngine.unsent(z,batch.keys,0));
  DeliveryEngine.record(y,0).put("state",DeliveryEngine.DISPATCH);
  DeliveryEngine.waiting(z,batch.keys,0);
  yes(!DeliveryEngine.unsent(z,batch.keys,0));
  DeliveryEngine.posted(z,batch.keys,0,"post-new");
  yes(!DeliveryEngine.unsent(z,batch.keys,0));
  DeliveryEngine.complete(z,batch.keys,0,"post-new",msg(z,"new-reply","ChatGPT","done"));
  yes(!DeliveryEngine.unsent(z,batch.keys,0));
  System.out.println("PASS delivery IDs, batch ordering, grouped replies, recovery, cancellation, Muse rebind and unsent rebase gate");
 }
}
