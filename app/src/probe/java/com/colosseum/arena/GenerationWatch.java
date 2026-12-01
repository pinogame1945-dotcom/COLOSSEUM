package com.colosseum.arena;

/** Generation has no wall-clock limit; only unconfirmed/non-generating states expire. */
final class GenerationWatch {
 static final long IDLE_MS=180000L;
 private long until,lastReport=Long.MIN_VALUE;
 private boolean generating=false;
 private String reported="";
 GenerationWatch(long now){until=now+IDLE_MS;}
 static boolean generationState(String state){return "generating".equals(state)||"turn_not_complete".equals(state);}
 boolean expired(long now){return !generating&&now>=until;}
 void observe(long now,String state){
  boolean busy=generationState(state);
  if(generating&&!busy)until=now+IDLE_MS;
  generating=busy;
 }
 boolean report(long now,String state){
  if(!state.equals(reported)||lastReport==Long.MIN_VALUE||now-lastReport>=10000L){reported=state;lastReport=now;return true;}
  return false;
 }
}
