package com.colosseum.arena;
/** Pure routing policy; the preview uses two live Activity slots. */
final class ArenaSlotPlan {
 enum Action {REPLACE_CURRENT,OPEN_OTHER,BOTH_BUSY,REGISTER_FIRST}
 static Action choose(boolean currentRunning,boolean otherBusy,boolean registered){
  if(!currentRunning)return Action.REPLACE_CURRENT;
  if(!registered)return Action.REGISTER_FIRST;
  if(otherBusy)return Action.BOTH_BUSY;
  return Action.OPEN_OTHER;
 }
}
