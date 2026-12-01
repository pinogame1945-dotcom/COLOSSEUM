package com.colosseum.arena;
public final class ArenaSlotPlanTest {
 private static void check(ArenaSlotPlan.Action want,boolean current,boolean other,boolean registered){
  if(ArenaSlotPlan.choose(current,other,registered)!=want)throw new AssertionError("slot routing");
 }
 public static void main(String[] args){
  check(ArenaSlotPlan.Action.REPLACE_CURRENT,false,false,true);
  check(ArenaSlotPlan.Action.REPLACE_CURRENT,false,true,true);
  check(ArenaSlotPlan.Action.OPEN_OTHER,true,false,true);
  check(ArenaSlotPlan.Action.BOTH_BUSY,true,true,true);
  check(ArenaSlotPlan.Action.REGISTER_FIRST,true,false,false);
  check(ArenaSlotPlan.Action.REGISTER_FIRST,true,true,false);
  System.out.println("ArenaSlotPlanTest PASS");
 }
}
