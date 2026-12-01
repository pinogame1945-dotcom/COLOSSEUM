package com.colosseum.arena;
import org.json.JSONObject;

/** Exact normalized comparison, with Claude-specific DOM representations only. */
final class PromptMatch {
 private static final String[] CLAUDE={"userRaw","userStructural","userParagraph","userDisplay","user"};
 static String canonical(String s){return s.replaceAll("[\\p{Z}\\s]+"," ").trim();}
 static String source(int tab,JSONObject actual,String expected){
  String e=canonical(expected);if(e.isEmpty())return "";
  for(String k:tab==5?CLAUDE:new String[]{"user"}){
   String value=canonical(actual.optString(k));
   if(!value.isEmpty()&&value.equals(e))return k;
  }
  return "";
 }
 static boolean matches(int tab,JSONObject actual,String expected){return !source(tab,actual,expected).isEmpty();}
 private static int difference(String a,String b){int n=Math.min(a.length(),b.length()),i=0;while(i<n&&a.charAt(i)==b.charAt(i))i++;return i==a.length()&&i==b.length()?-1:i;}
 // Do not log the user text, only lengths and first mismatch indices.
 static String diagnostics(int tab,JSONObject actual,String expected){
  if(tab!=5)return "";
  String e=canonical(expected);StringBuilder b=new StringBuilder(" / Claude alternatives");
  for(String k:CLAUDE){
   String s=actual.optString(k);if(s.isEmpty())continue;
   String n=canonical(s);b.append(' ').append(k).append('=').append(s.length()).append(':').append(n.length()).append(" diffAt=").append(difference(e,n));
  }
  return b.toString();
 }
}
