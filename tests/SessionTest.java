package com.colosseum.arena;
public final class SessionTest{
 private static void eq(Object a,Object b){if(!a.equals(b))throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
  eq(ThreadLocation.safe(0,"https://chatgpt.com/c/abc?token=secret#x"),"https://chatgpt.com/c/abc");
  eq(ThreadLocation.safe(0,"https://chatgpt.com/"),"");
  eq(ThreadLocation.safe(0,"https://chatgpt.com.evil.test/c/abc"),"");
  eq(ThreadLocation.safe(1,"https://muse.ai/chat/abc?token=secret"),"https://muse.ai/chat/abc");
  eq(ThreadLocation.safe(1,"https://muse.ai/thread/new"),"");
  eq(ThreadLocation.safe(1,"https://muse.ai/thread/new?threadId=abc"),"");
  eq(ThreadLocation.liveOnly(1,"https://muse.ai/thread/new"),false);
  eq(ThreadLocation.newRoute(1,ThreadLocation.MUSE_NEW),true);
  eq(ThreadLocation.newRoute(1,"https://muse.ai/"),false);
  eq(ThreadLocation.newRoute(0,"https://chatgpt.com/"),true);
  eq(ThreadLocation.newRoute(0,"https://chatgpt.com/?x=1"),false);
  eq(ThreadLocation.createdRoute(1,"https://muse.ai/thread/12345678-1234-1234-1234-123456789abc"),true);
  eq(ThreadLocation.createdRoute(0,"https://chatgpt.com/c/12345678-1234-1234-1234-123456789abc"),true);
  eq(ThreadLocation.createdRoute(1,"https://muse.ai/thread/new"),false);
  eq(ThreadLocation.safe(1,"https://muse.ai/chat?threadId=abc&token=secret"),"https://muse.ai/chat?threadId=abc");
  eq(ThreadLocation.safe(1,"https://muse.ai/oauth/callback?threadId=abc"),"");
  eq(ThreadLocation.liveOnly(1,"https://muse.ai/chat#unknown"),true);eq(ThreadLocation.liveOnly(1,"https://muse.ai/login#unknown"),false);
  eq(ThreadLocation.safe(2,"https://gemini.google.com/app/abc"),"https://gemini.google.com/app/abc");
  HumanQueue q=new HumanQueue();eq(q.offer("hello",-1,1,0),false);eq(q.offer("hello",-1,2,1),true);eq(q.next(),1);eq(q.target(),-1);eq(q.untouched(),true);eq(q.offer("x",0,4,1),false);q.sent();eq(q.untouched(),false);eq(q.next(),0);eq(q.text(),"hello");q.sent();eq(q.pending(),false);eq(q.offer("x",0,1,1),true);q.sent();eq(q.pending(),false);
  String url="https://grok.com/c/12345678-1234-1234-1234-123456789abc";eq(ThreadLocation.safe(3,url),url);eq(ThreadLocation.safe(3,"https://grok.com/c/abc"),"");eq(ThreadLocation.newRoute(3,"https://grok.com/"),true);eq(ThreadLocation.createdRoute(3,url),true);
  eq(Participants.next(11,0),1);eq(Participants.next(11,1),3);eq(Participants.next(11,3),0);eq(Participants.next(9,0),3);eq(Participants.valid(7),false);eq(Participants.key(3,new String[]{"a","b","",""}),RelayGuard.fingerprint("a","b","arena","pair"));eq(q.offer("all",-1,3,3,11),true);eq(q.next(),3);q.sent();eq(q.next(),0);q.sent();eq(q.next(),1);q.sent();eq(q.pending(),false);
  String deep="https://chat.deepseek.com/a/chat/s/12345678-1234-1234-1234-123456789abc";eq(ThreadLocation.safe(4,deep),deep);eq(ThreadLocation.createdRoute(4,deep),true);eq(ThreadLocation.newRoute(4,"https://chat.deepseek.com/"),true);eq(ThreadLocation.safe(4,"https://chat.deepseek.com/a/chat/s/abc"),"");eq(ThreadLocation.safe(4,deep.replace("deepseek.com","deepseek.com.evil.test")),"");eq(Participants.valid(27),true);eq(Participants.valid(19),true);eq(Participants.next(27,3),4);eq(Participants.next(27,4),0);eq(Participants.next(17,0),4);eq(q.offer("all",-1,4,4,27),true);eq(q.next(),4);q.sent();eq(q.next(),0);q.sent();eq(q.next(),1);q.sent();eq(q.next(),3);q.sent();eq(q.pending(),false);
  String claude="https://claude.ai/chat/12345678-1234-1234-1234-123456789abc";eq(ThreadLocation.safe(5,claude),claude);eq(ThreadLocation.newRoute(5,ThreadLocation.CLAUDE_NEW),true);eq(ThreadLocation.createdRoute(5,claude),true);eq(ThreadLocation.safe(5,"https://claude.ai/chat/abc"),"");eq(ThreadLocation.safe(5,claude.replace("claude.ai","claude.ai.evil.test")),"");eq(Participants.valid(35),true);eq(Participants.next(35,1),5);eq(Participants.next(35,5),0);eq(q.offer("all",-1,3,5,35),true);eq(q.next(),5);q.sent();eq(q.next(),0);q.sent();eq(q.next(),1);q.sent();eq(q.pending(),false);
  eq(q.offerTargets("mention",33,1,1,35),false);eq(q.offerTargets("mention",33,2,1,35),true);eq(q.next(),5);q.sent();eq(q.next(),0);HumanQueue restored=new HumanQueue();restored.restore(q.text(),q.target(),q.remainingOrder(),35,q.untouched());eq(restored.next(),0);restored.sent();eq(restored.pending(),false);q.sent();eq(q.pending(),false);
  System.out.println("PASS session location and human queue");
 }
}
