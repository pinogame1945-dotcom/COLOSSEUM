package com.colosseum.arena;
public final class BackgroundStallWatchTest {
 static final BackgroundStallWatch.Action WAIT=BackgroundStallWatch.Action.WAIT, RELOAD=BackgroundStallWatch.Action.RELOAD, STOP=BackgroundStallWatch.Action.STOP;
 static void expect(BackgroundStallWatch.Action a,BackgroundStallWatch.Action b){if(a!=b)throw new AssertionError(a+" != "+b);}
 static void polls(BackgroundStallWatch w,long from,long to,String sig,boolean body,boolean hidden,long lag,BackgroundStallWatch.Action end){
  for(long t=from;t<to;t+=2000)expect(w.observe(t,sig,body,hidden,lag),WAIT);
  expect(w.observe(to,sig,body,hidden,lag),end);
 }
 public static void main(String[] args){
  var w=new BackgroundStallWatch();
  polls(w,0,120000,"empty",false,false,0,WAIT);
  polls(w,122000,242000,"empty",false,true,0,RELOAD);
  w.afterReload();
  polls(w,244000,364000,"empty",false,true,0,STOP);
  w=new BackgroundStallWatch();
  polls(w,0,60000,"body:A",true,true,0,WAIT);
  polls(w,62000,64000,"body:B",true,true,20000,WAIT);
  polls(w,66000,106000,"body:B",true,true,20000,WAIT);
  expect(w.observe(108000,"body:B",true,true,20000),RELOAD);
  if(!w.used())throw new AssertionError("reload flag");
  var restored=new BackgroundStallWatch();restored.restoreUsed(w.used());
  polls(restored,0,46000,"body:B",true,true,20000,STOP);
  w=new BackgroundStallWatch();
  polls(w,0,44000,"body:A",true,true,20000,WAIT);
  expect(w.observe(46000,"",false,true,20000),WAIT);
  expect(w.observe(48000,"body:A",true,true,20000),WAIT);
  expect(w.observe(100000,"body:A",true,true,20000),WAIT);
  expect(w.observe(102000,"body:A",true,false,20000),WAIT);
  polls(w,104000,150000,"body:A",true,true,20000,RELOAD);
  System.out.println("background stall policy PASS");
 }
}
