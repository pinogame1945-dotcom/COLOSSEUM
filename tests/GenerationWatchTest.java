package com.colosseum.arena;
public final class GenerationWatchTest{
 static void yes(boolean v){if(!v)throw new AssertionError();}
 public static void main(String[] args){
  GenerationWatch w=new GenerationWatch(0);
  yes(!w.expired(179999));yes(w.expired(180000));
  w=new GenerationWatch(0);w.observe(1000,"generating",0);
  yes(!w.expired(600000));w.observe(599000,"generating",0);yes(w.expired(601000));
  w=new GenerationWatch(0);
  for(int i=1;i<=20;i++){long t=i*120000L;yes(!w.expired(t));w.observe(t,"generating",i*1000);}
  yes(!w.expired(2579999));yes(w.expired(2580000));
  w=new GenerationWatch(0);w.observe(1000,"generating",100);
  w.observe(100000,"generating",50);w.observe(150000,"generating",100);yes(w.expired(181000));
  w=new GenerationWatch(0);w.observe(1000,"generating",-1);w.observe(10000,"no_reply",-1);
  yes(w.expired(190000));w.observe(15000,"generating",-1);yes(w.expired(190000));
  w=new GenerationWatch(0);w.observe(1000,"turn_not_complete",100);
  w.observe(150000,"turn_not_complete",200);yes(!w.expired(329999));yes(w.expired(330000));
  w=new GenerationWatch(0);w.observe(1000,"generating",1);
  w.observe(180000,"ok",1);yes(!w.expired(189999));yes(w.expired(190000));
  yes(w.report(0,"generating"));yes(!w.report(1000,"generating"));yes(w.report(1000,"ready"));yes(w.report(11000,"ready"));
  System.out.println("PASS generation inactivity watchdog");
 }
}
