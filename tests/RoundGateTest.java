package com.colosseum.arena;
public class RoundGateTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  RoundGate g=new RoundGate();int e=g.start(20);
  for(int i=0;i<20;i++){check(g.next()==i%2);check(g.issue());check(!g.issue());check(!g.accept(e-1,i%2));check(!g.accept(e,1-i%2));check(g.accept(e,i%2));check(!g.accept(e,i%2));}
  check(g.count()==20&&!g.active()&&!g.issue());
  e=g.start(20);check(g.issue());g.stop();check(!g.accept(e,0));check(!g.active());
  int next=g.start(20);check(g.issue());check(!g.accept(e,0));check(g.accept(next,0));
  System.out.println("PASS: 20 turns, duplicates, wrong speaker, stop, stale callbacks");
 }
}
