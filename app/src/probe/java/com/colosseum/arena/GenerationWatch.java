package com.colosseum.arena;

/** Monotonic inactivity watchdog, not a total generation time limit. */
final class GenerationWatch {
 static final long IDLE_MS=180000L, THINK_MS=600000L;
 private long until, lastReport=Long.MIN_VALUE;
 private int highWater=0;
 private boolean generationSeen=false, generating=false, completionGraceUsed=false;
 private String reported="";
 GenerationWatch(long now){until=now+IDLE_MS;}
 static boolean generationState(String state){return "generating".equals(state)||"turn_not_complete".equals(state);}
 boolean expired(long now){return now>=until;}
 void observe(long now,String state,int chars){
  boolean busy=generationState(state);
  if(busy){
   if(!generationSeen){generationSeen=true;until=Math.max(until,now+(chars>0?IDLE_MS:THINK_MS));}
   // A spinner or repeated/shrinking text is not progress.
   if(chars>highWater){highWater=chars;until=now+IDLE_MS;}
  }else if(generating){
   until=Math.min(until,now+IDLE_MS);
   if(!completionGraceUsed&&("ok".equals(state)||"ready".equals(state))){
    completionGraceUsed=true;until=Math.max(until,now+10000L);
   }
  }
  generating=busy;
 }
 boolean report(long now,String state){
  if(!state.equals(reported)||lastReport==Long.MIN_VALUE||now-lastReport>=10000L){reported=state;lastReport=now;return true;}
  return false;
 }
}
