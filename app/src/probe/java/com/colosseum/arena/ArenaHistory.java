package com.colosseum.arena;
import org.json.*;
final class ArenaHistory {
 static int mask(int target){return target<0?3:1<<target;}
 static JSONObject find(JSONArray a,String id){for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&id.equals(o.optString("id")))return o;}return null;}
 static void reserve(JSONArray a,String id,String author,String body,int mask,long time)throws JSONException{if(find(a,id)!=null)return;a.put(new JSONObject().put("id",id).put("author",author).put("body",body).put("mode","発言").put("time",time).put("targets",mask).put("posted",0));}
 static void target(JSONArray a,String id,int tab)throws JSONException{JSONObject o=find(a,id);if(o!=null)o.put("targets",o.optInt("targets")|1<<tab);}
 static void post(JSONArray a,String id,int tab)throws JSONException{JSONObject o=find(a,id);if(o!=null&&(o.optInt("targets")&(1<<tab))!=0){o.put("posted",o.optInt("posted")|1<<tab);if(o.optInt("posted")==o.optInt("targets"))o.put("stopped",false);}}
 static void stop(JSONArray a,String id)throws JSONException{JSONObject o=find(a,id);if(o!=null&&o.optInt("posted")!=o.optInt("targets"))o.put("stopped",true);}
 static String detail(int mask,int posted){StringBuilder b=new StringBuilder();for(int i:new int[]{0,1,3,4,5})if((mask&(1<<i))!=0){if(b.length()>0)b.append("\n");b.append(i==0?"ChatGPT":i==1?"モガドール":i==3?"Grok":i==4?"DeepSeek":"Claude").append((posted&(1<<i))!=0?"：投稿確認済み":"：未確認");}return b.toString();}
 static JSONArray mergeLegacy(JSONArray old)throws JSONException{
  JSONArray out=new JSONArray();
  for(int i=0;i<old.length();i++){
   JSONObject o=old.optJSONObject(i);if(o==null)continue;
   String id=o.optString("id");
   if("YOU".equals(o.optString("author"))&&id.matches("you:[0-9]+:[0-9]+:[01]")){
    int tab=id.charAt(id.length()-1)-'0';String base=id.substring(0,id.length()-2);JSONObject existing=find(out,base);
    if(existing!=null&&existing.optString("body").equals(o.optString("body"))){existing.put("targets",existing.optInt("targets")|1<<tab);continue;}
    o.put("id",base).put("targets",1<<tab).put("posted",0).put("mode","旧記録・投稿未確認");
   }
   out.put(o);
  }return out;
 }
}
