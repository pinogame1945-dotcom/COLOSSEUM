package com.colosseum.arena;
public final class BaselineCheckTest{
 static void eq(BaselineCheck.Result a,BaselineCheck.Result b){if(a!=b)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  BaselineCheck c=new BaselineCheck();
  eq(c.observe("no_reply",false,"","",""),BaselineCheck.Result.WAIT);
  eq(c.observe("ok",true,"a","a","u"),BaselineCheck.Result.WAIT);
  eq(c.observe("ok",true,"b","b","u"),BaselineCheck.Result.WAIT);
  eq(c.observe("generating",false,"","",""),BaselineCheck.Result.WAIT);
  eq(c.observe("ok",true,"b","b","u"),BaselineCheck.Result.WAIT);
  eq(c.observe("ok",true,"b","b","u"),BaselineCheck.Result.READY);
  c=new BaselineCheck();eq(c.observe("ok",true,"a","a","u"),BaselineCheck.Result.WAIT);
  for(int i=0;i<1000;i++)c.deferGeneration();
  if(c.attempts()!=1)throw new AssertionError("generation consumed baseline attempts");
  eq(c.observe("ok",true,"a","a","u"),BaselineCheck.Result.WAIT);
  eq(c.observe("ok",true,"a","a","u"),BaselineCheck.Result.READY);
  c=new BaselineCheck();for(int i=0;i<BaselineCheck.MAX-1;i++)eq(c.observe("no_reply",false,"","",""),BaselineCheck.Result.WAIT);
  eq(c.observe("no_reply",false,"","",""),BaselineCheck.Result.EXHAUSTED);
  eq(new BaselineCheck().observe("origin",false,"","",""),BaselineCheck.Result.BLOCKED);
  System.out.println("PASS baseline gate");
 }
}
