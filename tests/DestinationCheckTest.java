package com.colosseum.arena;
public final class DestinationCheckTest{
 static void eq(DestinationCheck.Result a,DestinationCheck.Result b){if(a!=b)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  DestinationCheck c=new DestinationCheck("a","");
  eq(c.observe("turn_missing",false,"",""),DestinationCheck.Result.WAIT);
  eq(c.observe("ok",true,"a",""),DestinationCheck.Result.WAIT);
  eq(c.observe("composer_missing",false,"",""),DestinationCheck.Result.WAIT);
  eq(c.observe("ok",true,"a",""),DestinationCheck.Result.WAIT);
  eq(c.observe("ok",true,"a",""),DestinationCheck.Result.READY);
  c=new DestinationCheck("a","");
  eq(c.observe("ok",true,"b",""),DestinationCheck.Result.CHANGED);
  c=new DestinationCheck("a","u");
  eq(c.observe("ok",true,"a","v"),DestinationCheck.Result.CHANGED);
  c=new DestinationCheck("a","u");
  eq(c.observe("ok",true,"a",""),DestinationCheck.Result.WAIT);
  eq(c.observe("ok",true,"a","u"),DestinationCheck.Result.WAIT);
  eq(c.observe("ok",true,"a","u"),DestinationCheck.Result.READY);
  c=new DestinationCheck("a","");
  for(int i=0;i<DestinationCheck.MAX-1;i++)eq(c.observe("generating",false,"",""),DestinationCheck.Result.WAIT);
  eq(c.observe("generating",false,"",""),DestinationCheck.Result.EXHAUSTED);
  c=new DestinationCheck("a","");
  eq(c.observe("origin",false,"",""),DestinationCheck.Result.BLOCKED);
  c=new DestinationCheck("a","u");
  eq(c.observe("ok",true,"a","u"),DestinationCheck.Result.WAIT);
  for(int i=0;i<1000;i++)c.deferGeneration();
  if(c.attempts()!=1)throw new AssertionError("generation consumed destination attempts");
  eq(c.observe("ok",true,"a","u"),DestinationCheck.Result.WAIT);
  eq(c.observe("ok",true,"a","u"),DestinationCheck.Result.READY);
  System.out.println("PASS destination preflight");
 }
}
