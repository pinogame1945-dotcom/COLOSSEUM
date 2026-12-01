package com.colosseum.arena;
public final class GenerationWatchTest{
 static void yes(boolean v){if(!v)throw new AssertionError();}
 public static void main(String[] args){
  GenerationWatch w=new GenerationWatch(0);
  yes(!w.expired(179999));yes(w.expired(180000));
  w=new GenerationWatch(0);w.observe(1000,"generating");
  for(int i=1;i<=1440;i++){long t=i*60000L;yes(!w.expired(t));w.observe(t,"generating");}
  long end=86400000L;w.observe(end,"ok");yes(!w.expired(end+179999));yes(w.expired(end+180000));
  w.observe(end+1000,"response_missing");yes(w.expired(end+180000));
  w=new GenerationWatch(0);w.observe(1000,"turn_not_complete");yes(!w.expired(7200000));
  w.observe(7200000,"no_reply");yes(w.expired(7380000));
  yes(w.report(0,"generating"));yes(!w.report(1000,"generating"));yes(w.report(1000,"ready"));yes(w.report(11000,"ready"));
  System.out.println("PASS generation state watchdog");
 }
}
