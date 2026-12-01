package com.colosseum.arena;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Main-thread-confined ownership of relay runs and conversation endpoints. */
final class ArenaRunRegistry<T> {
 private static final class Entry<T> {
  final T owner;
  final Set<String> threads;
  Entry(T owner,Set<String> threads){this.owner=owner;this.threads=threads;}
 }
 private final Map<String,Entry<T>> runs=new HashMap<>();
 private final Map<String,String> threadOwners=new HashMap<>();
 static String threadKey(int participant,String url){
  if(url==null||url.isEmpty())return "";
  // Input has already passed official-origin/thread validation.
  String key=url;
  if(participant==0){
   key=key.replaceFirst("^https://www\\.chatgpt\\.com/","https://chatgpt.com/");
   key=key.replaceFirst("^https://chatgpt\\.com/g/[^/]+/c/","https://chatgpt.com/c/");
  }
  return participant+":"+key.replaceFirst("/(?=\\?|#|$)","");
 }
 private Set<String> endpoints(String[] keys){
  Set<String> result=new HashSet<>();
  if(keys==null||keys.length<2)return null;
  for(String key:keys)if(key==null||key.isEmpty()||!result.add(key))return null;
  return result;
 }
 boolean canClaim(String arena,String[] keys){
  if(arena==null||arena.isEmpty()||runs.containsKey(arena))return false;
  Set<String> threads=endpoints(keys);
  if(threads==null)return false;
  for(String thread:threads)if(threadOwners.containsKey(thread))return false;
  return true;
 }
 boolean claim(String arena,T owner,String[] keys){
  if(owner==null||!canClaim(arena,keys))return false;
  Set<String> threads=endpoints(keys);
  runs.put(arena,new Entry<>(owner,threads));
  for(String thread:threads)threadOwners.put(thread,arena);
  return true;
 }
 boolean owns(String arena,T owner){
  Entry<T> entry=runs.get(arena);
  return owner!=null&&entry!=null&&entry.owner==owner;
 }
 boolean release(String arena,T owner){
  if(!owns(arena,owner))return false;
  Entry<T> entry=runs.remove(arena);
  for(String thread:entry.threads)threadOwners.remove(thread,arena);
  return true;
 }
 int size(){return runs.size();}
}
