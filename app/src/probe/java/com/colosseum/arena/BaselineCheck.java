package com.colosseum.arena;
import java.util.Set;
/** Read-only baseline gate. Never falls back to an older assistant message. */
final class BaselineCheck{
 static final int MAX=90;
 enum Result{WAIT,READY,BLOCKED,EXHAUSTED}
 private static final Set<String> RETRY=Set.of("ok","composer_missing","generating","no_reply","turn_missing","turn_not_complete","response_ambiguous","response_missing","log_ambiguous","order_ambiguous");
 private int attempts=0,stable=0;private String id="",text="",user="";
 int attempts(){return attempts;}
 void deferGeneration(){stable=0;id="";text="";user="";}
 Result observe(String status,boolean candidate,String nextId,String nextText,String nextUser){
  attempts++;
  if(candidate&&!nextId.isEmpty()&&!nextText.trim().isEmpty()){
   if(id.equals(nextId)&&text.equals(nextText)&&user.equals(nextUser))stable++;
   else{id=nextId;text=nextText;user=nextUser;stable=1;}
   if(stable>=2)return Result.READY;
  }else{
   stable=0;id="";text="";user="";
   if(!RETRY.contains(status))return Result.BLOCKED;
  }
  return attempts>=MAX?Result.EXHAUSTED:Result.WAIT;
 }
}
