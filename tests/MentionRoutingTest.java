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
  System.out.println("PASS mention routing and per-recipient context ledger");
 }
}
