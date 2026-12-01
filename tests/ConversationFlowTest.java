package com.colosseum.arena;
import org.json.*;
import java.util.*;

public final class ConversationFlowTest {
 static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 static void yes(boolean ok){if(!ok)throw new AssertionError();}
 static JSONObject msg(JSONArray a,String id,String author,String body)throws JSONException{
  JSONObject e=new JSONObject().put("id",id).put("author",author).put("body",body);a.put(e);return e;
 }
 static JSONObject human(JSONArray a,String id,String body)throws JSONException{return msg(a,id,"YOU",body).put("contextOnly",true);}
 static DeliveryEngine.Job expect(ConversationFlow f,JSONArray a,String latest,int to,String... keys)throws JSONException{
  DeliveryEngine.Job j=f.job(a,latest);yes(j!=null);eq(j.to,to);eq(j.keys,Arrays.asList(keys));return j;
 }
 static JSONObject complete(ConversationFlow f,JSONArray a,DeliveryEngine.Job j,String id,String body)throws JSONException{
  MentionRouting.Delivery d=DeliveryEngine.conversationEnvelope(a,j,false,f.mask);
  DeliveryEngine.begin(a,j);DeliveryEngine.waiting(a,j.keys,j.to);
  DeliveryEngine.posted(a,j.keys,j.to,"post-"+id);MentionRouting.confirm(a,d.keys,j.primary(),j.to);
  JSONObject e=msg(a,id,MentionRouting.name(j.to),body);
  DeliveryEngine.complete(a,j.keys,j.to,"post-"+id,e);f.afterReply(e,j.to,false);return e;
 }
 public static void main(String[] args)throws Exception{
  int mask=35;JSONArray a=new JSONArray();ConversationFlow f=new ConversationFlow(mask,0);
  human(a,"u","start");DeliveryEngine.Job j=expect(f,a,"",0,"u");eq(j.kind,"round");
  complete(f,a,j,"g1","first");
  j=expect(f,a,"g1",1,"g1");String envelope=DeliveryEngine.conversationEnvelope(a,j,false,mask).body;yes(envelope.contains("start"));
  complete(f,a,j,"m1","second");
  human(a,"u2","intervention A");human(a,"u3","intervention B");
  j=expect(f,a,"m1",5,"u3");envelope=DeliveryEngine.conversationEnvelope(a,j,false,mask).body;
  yes(envelope.indexOf("first")<envelope.indexOf("second"));yes(envelope.indexOf("second")<envelope.indexOf("intervention A"));yes(envelope.indexOf("intervention A")<envelope.indexOf("intervention B"));
  complete(f,a,j,"c1","third");
  j=expect(f,a,"c1",0,"c1");yes(!DeliveryEngine.conversationEnvelope(a,j,false,mask).body.contains("first"));
  complete(f,a,j,"g2","ask Claude\n@Claude");
  eq(f.next,1);j=expect(f,a,"g2",5,"g2");eq(j.kind,"mention");
  complete(f,a,j,"c2","answer; ignored route\n@モガドール");
  j=expect(f,a,"c2",0,"c2");eq(j.kind,"return");
  human(a,"u4","during directed exchange");
  yes(DeliveryEngine.conversationEnvelope(a,j,false,mask).body.contains("during directed exchange"));
  complete(f,a,j,"g3","thanks\n@ALL");
  eq(f.next,1);j=expect(f,a,"g3",1,"g3");
  complete(f,a,j,"m2","answer A\n@Claude");
  ConversationFlow restored=new ConversationFlow(mask,5);restored.restore(f.snapshot());f=restored;
  j=expect(f,a,"m2",5,"g3");complete(f,a,j,"c3","answer B\n@モガドール");
  j=expect(f,a,"c3",0,"m2","c3");eq(j.kind,"return");
  complete(f,a,j,"g4","return to rotation");
  yes(!f.directed());j=expect(f,a,"g4",1,"g4");
  yes(DeliveryEngine.conversationEnvelope(a,j,false,mask).body.contains("answer B"));
  complete(f,a,j,"m3","x".repeat(20000));
  j=expect(f,a,"m3",5,"m3");
  yes(DeliveryEngine.conversationEnvelope(a,j,false,mask).body.contains("x".repeat(20000)));
  complete(f,a,j,"c4","done\n@STOP");
  eq(MentionRouting.pendingControl(a,mask,MentionRouting.STOP).optString("id"),"c4");
  eq(DeliveryEngine.state(ArenaHistory.find(a,"m2"),0),DeliveryEngine.COMPLETE);
  eq(DeliveryEngine.state(ArenaHistory.find(a,"c3"),0),DeliveryEngine.COMPLETE);
  // Explicit YOU routing must not depend on the preceding Claude DOM.
  for(String phase:Arrays.asList("initial","boundary","human_wait"))yes(ConversationFlow.humanPriority(phase,true));
  for(String phase:Arrays.asList("dispatch","click","wait","ended"))yes(!ConversationFlow.humanPriority(phase,true));
  yes(!ConversationFlow.humanPriority("boundary",false));
  yes(!ConversationFlow.needsSourceForDispatch("human","old Claude answer"));
  yes(ConversationFlow.needsSourceForDispatch("round","old Claude answer"));
  yes(!ConversationFlow.needsSourceForDispatch("round",""));
  JSONArray b=new JSONArray();ConversationFlow direct=new ConversationFlow(mask,5);
  JSONObject old=msg(b,"claude-old","Claude","@ChatGPT");direct.afterReply(old,5,false);
  yes(direct.directed());
  msg(b,"human-direct","YOU","ask Muse");
  DeliveryEngine.Job override=direct.nextJob(b,"claude-old","human-direct",1);
  eq(override.to,1);eq(override.kind,"human");eq(override.primary(),"human-direct");
  JSONObject response=msg(b,"human-reply","モガドール","done");
  direct.afterReply(response,1,true);
  yes(direct.directed());eq(direct.owner,5);eq(direct.done,0);
  eq(direct.nextJob(b,"human-reply","",-1).to,0);
  System.out.println("PASS rotation, human insertion, directed exchange, multi-return, restore, long body, STOP, explicit human priority");
 }
}
