package com.colosseum.arena;
public final class RelayGuardTest{
 public static void main(String[] args){
  RelayGuard g=new RelayGuard();long a=g.start();if(!g.valid(a)||g.start()!=-1)throw new AssertionError("single flight");
  String k=RelayGuard.fingerprint("a","b","id","text");if(!g.reserve(k)||g.reserve(k))throw new AssertionError("duplicate");
  g.stop();if(g.valid(a))throw new AssertionError("stale");
  g.setEnabled(false);if(g.start()!=-1)throw new AssertionError("disabled");
  g.setEnabled(true);long b=g.start();if(!g.valid(b)||!g.seen(k)||a==b)throw new AssertionError("restart");
  String retry=RelayGuard.fingerprint("a","b","new","text");if(!g.reserve(retry)||!g.releaseBeforeMutation(b,retry,"composer_ambiguous")||g.seen(retry)||!g.reserve(retry))throw new AssertionError("retry safe failure");
  if(g.releaseBeforeMutation(b,retry,"verify_failed")||!g.seen(retry))throw new AssertionError("uncertain mutation");
  g.stop();if(g.releaseBeforeMutation(b,retry,"composer_missing"))throw new AssertionError("stale release");
  System.out.println("PASS RelayGuard");
 }
}
