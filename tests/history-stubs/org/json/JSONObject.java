package org.json;
import java.util.*;
public final class JSONObject {
 private final Map<String,Object> values=new HashMap<>();
 public JSONObject put(String k,Object v)throws JSONException{values.put(k,v);return this;}
 public String optString(String k){Object v=values.get(k);return v==null?"":String.valueOf(v);}
 public JSONObject optJSONObject(String k){Object v=values.get(k);return v instanceof JSONObject?(JSONObject)v:null;}
 public int optInt(String k){Object v=values.get(k);return v instanceof Number?((Number)v).intValue():0;}
 public boolean optBoolean(String k){return Boolean.TRUE.equals(values.get(k));}
}
