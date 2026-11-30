package org.json;
import java.util.*;
public final class JSONArray {
 private final List<Object> values=new ArrayList<>();
 public int length(){return values.size();}
 public JSONObject optJSONObject(int i){return i<0||i>=values.size()||!(values.get(i) instanceof JSONObject)?null:(JSONObject)values.get(i);}
 public JSONArray put(Object o){values.add(o);return this;}
}
