package com.colosseum.arena;
import java.util.Set;
/** Read-only preflight: do not authorize input on missing/ambiguous destination. */
final class DestinationCheck {
 static final int MAX=8;
 enum Result { WAIT, READY, CHANGED, BLOCKED, EXHAUSTED }
 private static final Set<String> RETRY=Set.of("ok","composer_missing","generating","no_reply","turn_missing","turn_not_complete","response_ambiguous","response_missing","log_ambiguous","order_ambiguous");
 private final String expected,user;
 private int attempts=0,stable=0;
 DestinationCheck(String expected,String user){this.expected=expected;this.user=user;}
 int attempts(){return attempts;}
 void deferGeneration(){stable=0;}
 Result observe(String state,boolean candidate,String id,String userId){
  attempts++;
  if(expected.isEmpty())return Result.BLOCKED;
  if(candidate){
   if(!expected.equals(id)||!user.isEmpty()&&!userId.isEmpty()&&!user.equals(userId))return Result.CHANGED;
   if(!user.isEmpty()&&userId.isEmpty())stable=0;
   else if(++stable>=2)return Result.READY;
  }else{
   stable=0;
   if(!RETRY.contains(state))return Result.BLOCKED;
  }
  return attempts>=MAX?Result.EXHAUSTED:Result.WAIT;
 }
}
