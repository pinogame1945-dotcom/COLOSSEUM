package com.colosseum.arena;

public final class ArenaRunRegistryTest {
 private static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
 public static void main(String[] args){
  ArenaRunRegistry<Object> r=new ArenaRunRegistry<>();
  Object a=new Object(), b=new Object(), next=new Object();
  String[] alpha={"0:gpt-a","1:muse-a"}, beta={"0:gpt-b","5:claude-b"};
  check(r.claim("a",a,alpha),"claim A");
  check(r.claim("b",b,beta),"independent claim B");
  check(r.size()==2&&r.owns("a",a)&&r.owns("b",b),"two independent owners");
  check(!r.claim("a",next,new String[]{"0:gpt-c","1:muse-c"}),"duplicate arena");
  check(!r.claim("c",next,new String[]{"0:gpt-a","5:claude-c"}),"shared thread rejected");
  check(!r.claim("c",next,new String[]{"","5:claude-c"}),"empty endpoint rejected");
  check(!r.claim("c",next,new String[]{"0:gpt-c","0:gpt-c"}),"duplicate endpoint rejected");
  check(!r.claim("c",null,new String[]{"0:gpt-c","1:muse-c"}),"null owner rejected");
  check(!r.release("a",b)&&r.owns("a",a),"wrong owner cannot release");
  alpha[0]="changed";
  check(r.release("a",a)&&r.owns("b",b),"release A leaves B intact");
  check(r.claim("a",next,new String[]{"0:gpt-a","1:muse-a"}),"A restarts with fresh owner");
  check(!r.owns("a",a)&&!r.release("a",a)&&r.owns("a",next),"stale callback cannot release new run");
  check(r.release("b",b)&&r.release("a",next)&&r.size()==0,"cleanup");
  String canonical=ArenaRunRegistry.threadKey(0,"https://chatgpt.com/c/abc");
  check(canonical.equals(ArenaRunRegistry.threadKey(0,"https://www.chatgpt.com/c/abc/")),"GPT alias");
  check(canonical.equals(ArenaRunRegistry.threadKey(0,"https://chatgpt.com/g/g-123/c/abc")),"GPT project alias");
  check(!canonical.equals(ArenaRunRegistry.threadKey(1,"https://chatgpt.com/c/abc")),"participant namespace");
  check(ArenaRunRegistry.threadKey(1,"https://muse.ai/thread/x/?threadId=y").equals("1:https://muse.ai/thread/x?threadId=y"),"trailing slash");
  check(ArenaRunRegistry.threadKey(0,null).isEmpty(),"missing URL");
  System.out.println("ArenaRunRegistryTest PASS");
 }
}
