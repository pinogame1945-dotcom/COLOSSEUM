package com.colosseum.arena;

/** A missing, unchanged reply is a recovery candidate, not proof of a failed generation. */
final class BackgroundStallWatch {
 static final long STALL_MS=120000L;
 enum Action { WAIT, RELOAD, STOP }
 private long since=-1;
 private boolean hidden=false,used=false;
 Action observe(long now,boolean eligible,boolean background){
  if(!eligible){since=-1;hidden=false;return Action.WAIT;}
  if(since<0)since=now;
  hidden|=background;
  if(!hidden||now-since<STALL_MS)return Action.WAIT;
  if(used)return Action.STOP;
  used=true;since=-1;hidden=false;return Action.RELOAD;
 }
 void afterReload(){since=-1;hidden=true;}
}
