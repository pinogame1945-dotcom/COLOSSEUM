package org.json;
// JVM-only stub for script syntax checks with a fixed sample input.
public final class JSONObject {
 public static String quote(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n")+"\"";}
}
