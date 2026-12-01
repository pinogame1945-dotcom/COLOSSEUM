package com.colosseum.arena;
import org.json.*;
public final class MentionRoutingTest {
 static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 static void yes(boolean b){if(!b)throw new AssertionError("condition failed");}
 static JSONObject msg(String id,String who,String body)throws JSONException{return new JSONObject().put("id",id).put("author",who).put("body",body);}
 public static void main(String[] args)throws Exception{
  int mask=35;
  eq(MentionRouting.targets("依頼\n@Claude",mask,0),32);
  eq(MentionRouting.targets("依頼\n@Claude @Muse @Claude",mask,0),34);
  eq(MentionRouting.targets("依頼\n@ALL",mask,0),34);
  eq(MentionRouting.targets("依頼\n@ChatGPT @DeepSeek",mask,0),0);
  eq(MentionRouting.targets("例: @Claude",mask,0),0);
  eq(MentionRouting.targets("説明\n~~~\n@Claude",mask,0),0);
  eq(MentionRouting.targets("説明\n@Claude\n次の段落",mask,0),0);
  eq(MentionRouting.targets("依頼\n@claude @ChatGPT",mask,-1),33);
  yes(MentionRouting.rules(mask).contains("@Claude"));yes(!MentionRouting.rules(mask).contains("@Grok"));
  JSONArray a=new JSONArray();
  ArenaHistory.reserve(a,"seed","YOU","seed",mask,1);
  for(int t:Participants.tabs(mask))ArenaHistory.post(a,"seed",t);
  JSONObject g=msg("g","ChatGPT","design\n@モガドール @Claude");a.put(g);MentionRouting.plan(g,mask);
  eq(MentionRouting.pending(a,mask).to,1);
  ArenaHistory.target(a,"g",1);
  MentionRouting.Delivery d=MentionRouting.delivery(a,"g",1,false,mask);
  eq(d.body,"[ChatGPT]\ndesign\n@モガドール @Claude");
  MentionRouting.confirm(a,d.keys,"g",1);
  eq(MentionRouting.pending(a,mask).to,5);
  JSONObject m=msg("m","モガドール","review\n@ChatGPT");a.put(m);MentionRouting.plan(m,mask);
  JSONObject queued=msg("unsent","YOU","future");a.put(queued);
  ArenaHistory.target(a,"g",5);d=MentionRouting.delivery(a,"g",5,true,mask);
  yes(d.body.contains("【未共有の会話履歴（文脈のみ）】"));
  yes(d.body.contains("[モガドール]\nreview"));
  yes(d.body.endsWith("[ChatGPT]\ndesign\n@モガドール @Claude"));
  yes(!d.body.contains("future"));yes(!d.body.contains("[YOU]\nseed"));
  MentionRouting.confirm(a,d.keys,"g",5);
  eq(MentionRouting.shared(m)&32,32);eq(m.optInt("posted"),0);
  eq(MentionRouting.pending(a,mask).to,0);
  eq(MentionRouting.pending(a,mask).event.optString("id"),"m");
  ArenaHistory.target(a,"m",0);d=MentionRouting.delivery(a,"m",0,false,mask);MentionRouting.confirm(a,d.keys,"m",0);
  yes(MentionRouting.pending(a,mask)==null);
  JSONObject c=msg("c","Claude","new");a.put(c);
  ArenaHistory.target(a,"c",5);
  d=MentionRouting.delivery(a,"c",5,false,mask);
  yes(!d.body.contains("review"));yes(!d.body.contains("design"));
  // Reproduction: Claude failed in an earlier run; new GPT asks Muse.
  JSONArray stale=new JSONArray();
  JSONObject old=msg("old","ChatGPT","old discussion\n@Claude");stale.put(old);MentionRouting.plan(old,mask);
  ArenaHistory.target(stale,"old",5);ArenaHistory.stop(stale,"old");
  JSONObject newer=msg("new","ChatGPT","new discussion\n@モガドール");stale.put(newer);MentionRouting.plan(newer,mask);
  eq(MentionRouting.pending(stale,mask).to,5);
  // STOP alone keeps the job; migration at a safe boundary retires only stale attempts.
  eq(MentionRouting.retireStaleAttempts(stale),1);
  eq(MentionRouting.retireStaleAttempts(stale),0);
  eq(MentionRouting.pending(stale,mask).to,1);
  eq(MentionRouting.pending(stale,mask).event.optString("id"),"new");
  yes(MentionRouting.cancelled(old,5));eq(old.optInt("posted"),0);eq(MentionRouting.shared(old),1);
  d=MentionRouting.delivery(stale,"new",1,false,mask);
  yes(d.body.contains("[ChatGPT]\nold discussion\n@Claude"));yes(d.body.endsWith("[ChatGPT]\nnew discussion\n@モガドール"));
  // Unattempted recipients of a multi-mention survive ordinary recovery.
  JSONArray multi=new JSONArray();JSONObject all=msg("all","ChatGPT","work\n@ALL");multi.put(all);MentionRouting.plan(all,mask);
  ArenaHistory.target(multi,"all",1);ArenaHistory.stop(multi,"all");
  eq(MentionRouting.retireStaleAttempts(multi),1);eq(MentionRouting.pending(multi,mask).to,5);
  // Explicit new run closes all old demands, including unplanned old replies.
  JSONObject unplanned=msg("unplanned","Claude","old reply\n@ChatGPT");multi.put(unplanned);
  ArenaHistory.reserve(multi,"old-you","YOU","old human request",mask,1);ArenaHistory.post(multi,"old-you",0);
  eq(MentionRouting.abandonPrevious(multi),3);
  yes(MentionRouting.pending(multi,mask)==null);eq(multi.length(),3);
  MentionRouting.plan(unplanned,mask);yes(MentionRouting.closed(unplanned));eq(MentionRouting.pendingMask(unplanned,mask),0);
  eq(ArenaHistory.find(multi,"old-you").optInt("posted"),1);
  eq(MentionRouting.abandonPrevious(multi),0);
  JSONObject fresh=msg("fresh","ChatGPT","new request\n@モガドール");multi.put(fresh);MentionRouting.plan(fresh,mask);
  eq(MentionRouting.pending(multi,mask).to,1);eq(MentionRouting.pending(multi,mask).event.optString("id"),"fresh");
  yes(MentionRouting.delivery(multi,"fresh",1,false,mask).body.contains("old human request"));
  System.out.println("PASS mention routing and per-recipient context ledger + delivery lifecycle");
 }
}
