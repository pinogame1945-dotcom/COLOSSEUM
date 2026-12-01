package com.colosseum.arena;
import org.json.*;
public final class PromptMatchTest {
 static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 public static void main(String[] args)throws Exception{
  String expected="【未共有の会話履歴】\n"+"議論 ABC 123\n\n".repeat(500)+"@Claude";
  JSONObject a=new JSONObject().put("user",expected.replace(" ","")).put("userRaw",expected).put("userDisplay","UI label\n"+expected.replace(" ",""));
  eq(PromptMatch.source(5,a,expected),"userRaw");eq(PromptMatch.matches(0,a,expected),false);
  JSONObject b=new JSONObject().put("user","onetwo").put("userRaw","onetwo").put("userStructural","one\ntwo");
  eq(PromptMatch.source(5,b,"one two"),"userStructural");
  eq(PromptMatch.matches(5,b,"one three"),false);
  eq(PromptMatch.matches(5,b,""),false);
  eq(PromptMatch.matches(5,new JSONObject().put("user","line 1\n\nline 2"),"line 1 line 2"),true);
  eq(PromptMatch.matches(5,new JSONObject().put("user","old"),"new"),false);
  eq(PromptMatch.matches(1,new JSONObject().put("user","hello"),"hello"),true);
  String diag=PromptMatch.diagnostics(5,b,"one three");
  eq(diag.contains("userRaw=6:6 diffAt=3"),true);eq(diag.contains("onetwo"),false);
  System.out.println("PASS exact normalized prompt matching");
 }
}
