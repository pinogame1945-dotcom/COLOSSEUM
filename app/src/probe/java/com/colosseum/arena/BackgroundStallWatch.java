package com.colosseum.arena;

/** Recovery heuristic only. Never treats a stalled reply as complete. */
final class BackgroundStallWatch {
 static final long EMPTY_MS=120000L, BODY_MS=45000L, TIMER_MS=15000L, MAX_POLL_GAP_MS=8000L;
 enum Action { WAIT, RELOAD, STOP }
 private long since=-1,last=-1;
 private String previous="";
 private boolean timerDelayed=false,used=false;
 boolean used(){return used;}
 void restoreUsed(boolean value){used=value;reset();}
 private void reset(){since=-1;last=-1;previous="";timerDelayed=false;}
 Action observe(long now,String signature,boolean hasBody,boolean background,long timerDelayMs){
  if(!background||signature==null||signature.isEmpty()){reset();return Action.WAIT;}
  if(since<0||!signature.equals(previous)||now<last||now-last>MAX_POLL_GAP_MS){
   reset();since=now;previous=signature;
  }
  last=now;
  timerDelayed|=timerDelayMs>=TIMER_MS;
  long threshold=hasBody?BODY_MS:EMPTY_MS;
  if(now-since<threshold||hasBody&&!timerDelayed)return Action.WAIT;
  if(used)return Action.STOP;
  used=true;reset();return Action.RELOAD;
 }
 void afterReload(){reset();}
}
