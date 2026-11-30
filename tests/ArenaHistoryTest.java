package com.colosseum.arena;
import org.json.*;
public final class ArenaHistoryTest{
 static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 public static void main(String[] args)throws Exception{
  JSONArray a=new JSONArray();ArenaHistory.reserve(a,"id","YOU","hello",3,1);ArenaHistory.reserve(a,"id","YOU","hello",3,1);
  eq(a.length(),1);JSONObject o=a.optJSONObject(0);eq(o.optInt("posted"),0);
  ArenaHistory.post(a,"id",0);ArenaHistory.post(a,"id",0);eq(o.optInt("posted"),1);
  ArenaHistory.stop(a,"id");eq(o.optBoolean("stopped"),true);ArenaHistory.post(a,"id",1);eq(o.optInt("posted"),3);eq(o.optBoolean("stopped"),false);
  JSONArray legacy=new JSONArray().put(new JSONObject().put("author","YOU").put("body","x").put("id","you:123:1:0")).put(new JSONObject().put("author","ChatGPT").put("id","0:answer")).put(new JSONObject().put("author","YOU").put("body","x").put("id","you:123:1:1"));
  JSONArray merged=ArenaHistory.mergeLegacy(legacy);eq(merged.length(),2);eq(merged.optJSONObject(0).optInt("targets"),3);eq(merged.optJSONObject(0).optInt("posted"),0);
  System.out.println("PASS arena history");
 }
}
