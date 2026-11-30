package com.colosseum.arena;
/** One human request at a time; ALL is sequential and consumes two send slots. */
final class HumanQueue {
 private String text="";
 private int first=-1,second=-1,original=-1;
 boolean pending(){return first>=0;}
 String text(){return text;}
 int next(){return first;}
 int target(){return original;}
 boolean offer(String body,int target,int remaining,int preferred){
  if(pending()||body==null||body.trim().isEmpty()||target< -1||target>1||preferred<0||preferred>1||remaining<(target==-1?2:1))return false;
  text=body;original=target;first=target==-1?preferred:target;second=target==-1?1-preferred:-1;return true;
 }
 void sent(){if(!pending())throw new IllegalStateException();first=second;second=-1;if(first<0)text="";}
}
