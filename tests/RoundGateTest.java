package com.colosseum.arena;
public class RoundGateTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  RoundGate g=new RoundGate();g.start(20);int first=0;
  for(int i=0;i<20;i++){check(g.next()==i%2);check(g.issue());int t=g.ticket();if(i==0)first=t;check(!g.issue());check(!g.accept(t-1,i%2));check(!g.accept(t,1-i%2));if(i>0)check(!g.accept(first,i%2));check(g.accept(t,i%2));check(!g.accept(t,i%2));}
  check(g.count()==20&&!g.active()&&!g.issue());
  g.start(20);check(g.issue());int old=g.ticket();g.stop();check(!g.accept(old,0));check(!g.active());
  g.start(20);check(g.issue());check(!g.accept(old,0));check(g.accept(g.ticket(),0));
  System.out.println("PASS: 20 turns, duplicates, wrong speaker, stop, stale callbacks");
 }
}
