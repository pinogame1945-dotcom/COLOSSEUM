package com.colosseum.arena;
import org.json.*;
import java.util.*;

/** One normal cursor and at most one directed exchange. The ledger remains the receipt authority. */
final class ConversationFlow {
 final int mask;
 int next,owner=-1,targets,done;
 String source="";
 final List<String> answers=new ArrayList<>();
 ConversationFlow(int mask,int first){this.mask=mask;next=first;}
 boolean directed(){return owner>=0;}
 boolean collecting(){return directed()&&done!=targets;}
 boolean returning(){return directed()&&done==targets;}
 void reset(){owner=-1;targets=done=0;source="";answers.clear();}
 void afterReply(JSONObject e,int who,boolean explicitHuman)throws JSONException{
  String key=e.optString("id"),body=e.optString("body");
  if(explicitHuman){
   if(who==next)next=Participants.next(mask,who);
   e.put("routePlanned",true).put("route",0).put("routeControl",MentionRouting.control(body));
   return;
  }
  if(collecting()){
   if((targets&(1<<who))==0||(done&(1<<who))!=0)throw new JSONException("directed reply mismatch");
   done|=1<<who;answers.add(key);
   // A directed recipient cannot open another exchange. STOP remains global.
   e.put("routePlanned",true).put("route",0).put("routeControl",MentionRouting.control(body)==MentionRouting.STOP?MentionRouting.STOP:MentionRouting.NONE);
   return;
  }
  if(returning()){
   if(who!=owner)throw new JSONException("directed owner mismatch");
   reset(); // preserve the suspended normal cursor
  }else next=Participants.next(mask,who);
  int control=MentionRouting.control(body),requested=MentionRouting.targets(body,mask,who);
  e.put("routePlanned",true).put("route",requested).put("routeControl",control);
  if(requested!=0&&control!=MentionRouting.STOP){owner=who;targets=requested;source=key;}
 }
 // Only pre-send boundaries may be interrupted by a queued YOU request.
 // A submitted or possibly submitted request must still be reconciled first.
 static boolean humanPriority(String phase,boolean pending){
  return pending&&Set.of("initial","boundary","human_wait").contains(phase);
 }
 static boolean needsSourceForDispatch(String kind,String latest){
  return !"human".equals(kind)&&!latest.isEmpty();
 }
 DeliveryEngine.Job nextJob(JSONArray a,String latest,String humanKey,int humanTo)throws JSONException{
  return humanTo>=0?direct(a,humanKey,humanTo,"human"):job(a,latest);
 }
 DeliveryEngine.Job job(JSONArray a,String latest)throws JSONException{
  if(collecting()){
   int t=owner;
   for(int i=0;i<Integer.bitCount(mask);i++){t=Participants.next(mask,t);if((targets&~done&(1<<t))!=0)return direct(a,source,t,"mention");}
   throw new JSONException("directed targets missing");
  }
  if(returning()){
   if(answers.isEmpty())throw new JSONException("directed answers missing");
   DeliveryEngine.Job j=direct(a,answers.get(0),owner,"return");if(j==null)return null;
   for(int i=1;i<answers.size();i++){String k=answers.get(i);JSONObject e=ArenaHistory.find(a,k);if(e==null)throw new JSONException("reply missing");DeliveryEngine.ensure(e,owner);if(!DeliveryEngine.pending(e,owner))throw new JSONException("reply not queued");j.keys.add(k);}
   return j;
  }
  // The latest normal human insertion, if newer than the last AI answer, is the anchor.
  JSONObject e=ArenaHistory.find(a,latest);
  boolean after=latest.isEmpty();
  for(int i=0;i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null)continue;
   if(latest.equals(x.optString("id")))after=true;
   if(after&&x.optBoolean("contextOnly"))e=x;
  }
  if(e==null||MentionRouting.cancelled(e,next))return null;
  return direct(a,e.optString("id"),next,"round");
 }
 static DeliveryEngine.Job direct(JSONArray a,String key,int to,String kind)throws JSONException{
  JSONObject e=ArenaHistory.find(a,key);if(e==null||MentionRouting.cancelled(e,to))throw new JSONException("request missing or closed");
  DeliveryEngine.ensure(e,to);
  if(!DeliveryEngine.pending(e,to))return null;
  DeliveryEngine.Job j=new DeliveryEngine.Job(e,to);j.kind=kind;return j;
 }
 JSONObject snapshot()throws JSONException{
  return new JSONObject().put("next",next).put("owner",owner+1).put("targets",targets).put("done",done).put("source",source).put("answers",String.join("\n",answers));
 }
 void restore(JSONObject o)throws JSONException{
  if(o==null)throw new JSONException("flow missing");
  next=o.optInt("next");owner=o.optInt("owner")-1;targets=o.optInt("targets");done=o.optInt("done");source=o.optString("source");answers.clear();
  String keys=o.optString("answers");if(!keys.isEmpty())answers.addAll(Arrays.asList(keys.split("\n",-1)));
  if(!Participants.has(mask,next)||owner< -1||owner>=0&&(!Participants.has(mask,owner)||targets==0||(targets&~mask)!=0||(targets&(1<<owner))!=0||(done&~targets)!=0||source.isEmpty()||answers.size()!=Integer.bitCount(done))||owner<0&&(targets!=0||done!=0||!answers.isEmpty()))throw new JSONException("flow invalid");
 }
}
