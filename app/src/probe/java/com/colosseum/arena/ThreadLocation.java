package com.colosseum.arena;
import java.net.URI;
import java.util.Locale;
import java.util.ArrayList;
final class ThreadLocation {
 static final String CLAUDE_NEW="https://claude.ai/new";
 static final String MUSE_NEW="https://muse.ai/thread/new";
 static boolean newRoute(int tab,String raw){
  if(raw==null)return false;
  try{URI u=new URI(raw);String host=u.getHost();return "https".equalsIgnoreCase(u.getScheme())&&host!=null&&u.getRawUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&u.getRawQuery()==null&&u.getRawFragment()==null&&(tab==0?(host.equalsIgnoreCase("chatgpt.com")||host.equalsIgnoreCase("www.chatgpt.com"))&&"/".equals(u.getRawPath()):tab==1?host.equalsIgnoreCase("muse.ai")&&"/thread/new".equals(u.getRawPath()):tab==3?host.equalsIgnoreCase("grok.com")&&"/".equals(u.getRawPath()):tab==4?host.equalsIgnoreCase("chat.deepseek.com")&&"/".equals(u.getRawPath()):tab==5&&host.equalsIgnoreCase("claude.ai")&&"/new".equals(u.getRawPath()));}catch(Exception e){return false;}
 }
 static boolean createdRoute(int tab,String raw){
  String safe=safe(tab,raw);if(tab==3||tab==4||tab==5)return !safe.isEmpty();return !safe.isEmpty()&&safe.matches(tab==0?"https://(?:www\\.)?chatgpt\\.com/c/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}/?":"https://muse\\.ai/thread/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}/?");
 }
 static boolean liveOnly(int tab,String raw){
  if(raw==null||raw.length()>4096)return false;
  try{
   URI u=new URI(raw);String h=u.getHost(),path=u.getPath();
   if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getRawUserInfo()!=null||u.getPort()!=-1&&u.getPort()!=443||path==null)return false;
   h=h.toLowerCase(Locale.ROOT);
   if(tab!=1||!h.equals("muse.ai")&&!h.endsWith(".muse.ai"))return false;
   if(path.matches("(?i)/thread/new/?"))return false;
   if(path.matches("(?i).*/(auth|oauth|oauth2|login|logout|signin|signup|callback|account|settings|billing|payment|reset|verify|token|session|share|invite)(/.*)?"))return false;
   return !path.equals("/")&&!path.isEmpty()||u.getRawQuery()!=null||u.getRawFragment()!=null;
  }catch(Exception e){return false;}
 }
 static String safe(int tab,String raw){
  if(raw==null||raw.length()>2048)return "";
  try{
   URI u=new URI(raw);String host=u.getHost(),path=u.getRawPath();
   if(!"https".equalsIgnoreCase(u.getScheme())||host==null||u.getRawUserInfo()!=null||u.getPort()!=-1&&u.getPort()!=443||path==null)return "";
   host=host.toLowerCase(Locale.ROOT);
   boolean official=tab==0?(host.equals("chatgpt.com")||host.equals("www.chatgpt.com")):tab==1?(host.equals("muse.ai")||host.endsWith(".muse.ai")):tab==2?host.equals("gemini.google.com"):tab==3?host.equals("grok.com"):tab==4?host.equals("chat.deepseek.com"):tab==5&&host.equals("claude.ai");
   if(!official||!path.matches("/[A-Za-z0-9_./~-]*")||path.contains("..")||path.matches("(?i).*/(auth|oauth|oauth2|login|log-in|logout|signin|sign-in|signup|sign-up|callback|account|settings|billing|payment|reset|verify|token|session|share|invite)(/.*)?"))return "";
   if(tab==5)return path.matches("/chat/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}/?")?"https://"+host+path:"";
   if(tab==4)return path.matches("/a/chat/s/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}/?")?"https://"+host+path:"";
   if(tab==3)return path.matches("/c/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}/?")?"https://"+host+path:"";
   if(tab==1&&path.matches("(?i)/thread/new/?"))return "";
   ArrayList<String> keep=new ArrayList<>();
   String q=u.getRawQuery();if(tab==1&&q!=null)for(String v:q.split("&"))if(v.matches("(?i)(threadId|thread_id|conversationId|conversation_id|chatId|chat_id|thread|conversation|chat)=[A-Za-z0-9_-]{1,128}"))keep.add(v);
   boolean thread=tab==0?path.matches("/(?:g/[A-Za-z0-9_-]+/)?c/[A-Za-z0-9_-]+/?"):tab==2?path.matches("/app/[A-Za-z0-9_-]+/?"):!keep.isEmpty()||path.matches("/[^/]+/[^/]+(?:/[^/]+)*/?")||path.matches("/[A-Za-z0-9_-]{16,}/?");
   if(!thread)return "";
   return "https://"+host+path+(keep.isEmpty()?"":"?"+String.join("&",keep));
  }catch(Exception e){return "";}
 }
}
