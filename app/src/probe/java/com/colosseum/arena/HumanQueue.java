package com.colosseum.arena;
/** One request at a time; ALL follows the selected membership order. */
final class HumanQueue{
 private String text="";private int original=-1,position=0;private int[] order=new int[0];
 boolean pending(){return position<order.length;}
 boolean untouched(){return pending()&&position==0;}
 String text(){return text;}
 int next(){return pending()?order[position]:-1;}
 int target(){return original;}
 boolean offer(String body,int target,int remaining,int preferred){return offer(body,target,remaining,preferred,Participants.LEGACY);}
 boolean offer(String body,int target,int remaining,int preferred,int mask){
  if(pending()||body==null||body.trim().isEmpty()||!Participants.valid(mask)||!Participants.has(mask,preferred)||target!=-1&&!Participants.has(mask,target)||remaining<(target==-1?Integer.bitCount(mask):1))return false;
  text=body;original=target;position=0;
  if(target!=-1)order=new int[]{target};else{order=new int[Integer.bitCount(mask)];order[0]=preferred;for(int i=1;i<order.length;i++)order[i]=Participants.next(mask,order[i-1]);}
  return true;
 }
 void sent(){if(!pending())throw new IllegalStateException();position++;if(!pending())text="";}
}
