package com.colosseum.arena;
public final class RelayGuardTest{
 public static void main(String[] args){
  RelayGuard g=new RelayGuard();long a=g.start();if(!g.valid(a)||g.start()!=-1)throw new AssertionError("single flight");
  String k=RelayGuard.fingerprint("a","b","id","text");if(!g.reserve(k)||g.reserve(k))throw new AssertionError("duplicate");
  g.stop();if(g.valid(a))throw new AssertionError("stale");
  g.setEnabled(false);if(g.start()!=-1)throw new AssertionError("disabled");
  g.setEnabled(true);long b=g.start();if(!g.valid(b)||!g.seen(k)||a==b)throw new AssertionError("restart");
  System.out.println("PASS RelayGuard");
 }
}
