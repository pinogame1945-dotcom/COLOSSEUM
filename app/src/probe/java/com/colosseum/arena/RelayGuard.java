package com.colosseum.arena;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashSet;
final class RelayGuard {
 private long serial=0;
 private boolean enabled=true,active=false;
 private final LinkedHashSet<String> used=new LinkedHashSet<>();
 long start(){if(!enabled||active)return -1;active=true;return ++serial;}
 boolean valid(long ticket){return active&&enabled&&ticket==serial;}
 void stop(){active=false;serial++;}
 void setEnabled(boolean v){stop();enabled=v;}
 boolean enabled(){return enabled;}
 boolean reserve(String key){if(!active||used.contains(key))return false;used.add(key);while(used.size()>200)used.remove(used.iterator().next());return true;}
 boolean seen(String key){return used.contains(key);}
 boolean releaseBeforeMutation(long ticket,String key,String status){
  if(!valid(ticket))return false;
  switch(status){case "origin":case "composer_missing":case "composer_ambiguous":case "generating":case "draft_exists":return used.remove(key);default:return false;}
 }
 static String fingerprint(String source,String target,String id,String text){
  try{byte[] h=MessageDigest.getInstance("SHA-256").digest((source+"\n"+target+"\n"+id+"\n"+text.trim()).getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte x:h)b.append(String.format(java.util.Locale.ROOT,"%02x",x&255));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}
 }
}
