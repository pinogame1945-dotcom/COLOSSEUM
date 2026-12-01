package com.colosseum.arena;
public final class BackgroundStallWatchTest {
 static void expect(BackgroundStallWatch.Action a,BackgroundStallWatch.Action b){if(a!=b)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  var w=new BackgroundStallWatch();
  expect(w.observe(0,true,false),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(120000,true,false),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(122000,true,true),BackgroundStallWatch.Action.RELOAD);
  w.afterReload();
  expect(w.observe(130000,true,true),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(249999,true,true),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(250000,true,true),BackgroundStallWatch.Action.STOP);
  w=new BackgroundStallWatch();
  expect(w.observe(0,true,true),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(119999,true,true),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(120000,false,true),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(122000,true,true),BackgroundStallWatch.Action.WAIT);
  expect(w.observe(242000,true,false),BackgroundStallWatch.Action.RELOAD);
  System.out.println("background stall policy PASS");
 }
}
