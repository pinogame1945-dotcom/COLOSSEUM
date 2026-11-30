package com.colosseum.arena;
public final class SessionTest{
 private static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  eq(ThreadLocation.safe(0,"https://chatgpt.com/c/abc?token=secret#x"),"https://chatgpt.com/c/abc");
  eq(ThreadLocation.safe(0,"https://chatgpt.com/"),"");
  eq(ThreadLocation.safe(0,"https://chatgpt.com.evil.test/c/abc"),"");
  eq(ThreadLocation.safe(1,"https://muse.ai/chat/abc?token=secret"),"https://muse.ai/chat/abc");
  eq(ThreadLocation.safe(1,"https://muse.ai/chat?threadId=abc&token=secret"),"https://muse.ai/chat?threadId=abc");
  eq(ThreadLocation.safe(1,"https://muse.ai/oauth/callback?threadId=abc"),"");
  eq(ThreadLocation.liveOnly(1,"https://muse.ai/chat#unknown"),true);eq(ThreadLocation.liveOnly(1,"https://muse.ai/login#unknown"),false);
  eq(ThreadLocation.safe(2,"https://gemini.google.com/app/abc"),"https://gemini.google.com/app/abc");
  HumanQueue q=new HumanQueue();eq(q.offer("hello",-1,1,0),false);eq(q.offer("hello",-1,2,1),true);eq(q.next(),1);eq(q.target(),-1);eq(q.offer("x",0,4,1),false);q.sent();eq(q.next(),0);eq(q.text(),"hello");q.sent();eq(q.pending(),false);eq(q.offer("x",0,1,1),true);q.sent();eq(q.pending(),false);
  System.out.println("PASS session location and human queue");
 }
}
