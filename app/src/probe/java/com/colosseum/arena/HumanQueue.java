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
 boolean offerTargets(String body,int targets,int remaining,int preferred,int mask){
  if(pending()||body==null||body.trim().isEmpty()||!Participants.valid(mask)||!Participants.has(mask,preferred)||targets==0||(targets&~mask)!=0||remaining<Integer.bitCount(targets))return false;
  text=body;original=Integer.bitCount(targets)==1?Integer.numberOfTrailingZeros(targets):-1;position=0;
  order=new int[Integer.bitCount(targets)];int t=preferred,pos=0;
  for(int i=0;i<Integer.bitCount(mask);i++){if((targets&(1<<t))!=0)order[pos++]=t;t=Participants.next(mask,t);}
  return true;
 }
 int[] remainingOrder(){return java.util.Arrays.copyOfRange(order,position,order.length);}
 void restore(String body,int target,int[] pending,int mask,boolean untouched){
  if(pending.length==0)return;
  if(body==null||body.trim().isEmpty()||pending.length>Integer.bitCount(mask)||target!=-1&&(pending.length!=1||pending[0]!=target))throw new IllegalArgumentException("queue");
  int used=0;for(int ai:pending){if(!Participants.has(mask,ai)||(used&(1<<ai))!=0)throw new IllegalArgumentException("queue target");used|=1<<ai;}
  text=body;original=target;
  if(untouched){order=pending.clone();position=0;}else{order=new int[pending.length+1];System.arraycopy(pending,0,order,1,pending.length);position=1;}
 }
 void sent(){if(!pending())throw new IllegalStateException();position++;if(!pending())text="";}
}
