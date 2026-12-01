package com.colosseum.arena;
public final class RelayScriptsTest{
 public static void main(String[] args){
  int tab=Integer.parseInt(args[0]);boolean write=Boolean.parseBoolean(args[1]);boolean flag=Boolean.parseBoolean(args[2]);
  if(args.length>3&&args[3].equals("background-probe")){System.out.println(RelayScripts.autoReadWithBackgroundProbe(tab));return;}
  if(args.length>3&&args[3].equals("muse-probe")){System.out.println(RelayScripts.autoReadWithMuseProbe());return;}
  String body=args.length>4?"段落"+"長文の検証。".repeat(75)+"\n\n"+"次の段落。".repeat(75):"line 1\nline 2";
  if(args.length>3&&args[3].equals("gpt-direct-replace")){System.out.println(RelayScripts.replaceAndSendGpt(body));return;}
  if(args.length>3&&args[3].equals("gpt-long-50k")){
   StringBuilder huge=new StringBuilder();for(int i=0;i<100;i++){if(i>0)huge.append("\n\n");huge.append("段落").append(i).append(" ").append("長文の検証。".repeat(85));}
   System.out.println(RelayScripts.sendPrepared(0,huge.toString(),true));return;
  }
  if(args.length>3&&args[3].startsWith("gpt-recover-")){
   String mode=args[3];System.out.println(RelayScripts.recoverDraft("test-token",body,mode.equals("gpt-recover-snapshot")||mode.equals("gpt-recover-clear")?"{\"raw\":\"layout changed\",\"structural\":null}":"null",!mode.equals("gpt-recover-planned"),mode.equals("gpt-recover-clear")));return;
  }
  if(args.length>3&&args[3].startsWith("claude-card-")){
   String mode=args[3];System.out.println(mode.equals("claude-card-write")?RelayScripts.writeOwned(5,body,false,"card-token"):RelayScripts.sendPreparedOwned(5,body,mode.equals("claude-card-click"),false,"",true,mode.equals("claude-card-foreign")?"other-token":"card-token"));return;
  }
  System.out.println(args.length>3&&args[3].equals("owned-write")?RelayScripts.writeOwned(0,body,false,"test-token"):args.length>3&&args[3].equals("owned-clear")?RelayScripts.ownedDraft("test-token",body,true):args.length>3&&args[3].equals("owned-check")?RelayScripts.ownedDraft("test-token",body,false):args.length>3&&args[3].equals("owned-click")?RelayScripts.sendPreparedOwned(0,body,true,false,"",true,"test-token"):args.length>3&&args[3].equals("restore")?RelayScripts.restoreProbe(tab):args.length>3&&args[3].equals("destination")?RelayScripts.destination(tab):args.length>3&&args[3].equals("posted")?RelayScripts.posted(tab):args.length>3&&args[3].equals("blank")?RelayScripts.blank(tab):args.length>3&&args[3].equals("auto")?RelayScripts.autoRead(tab):args.length>3&&args[3].equals("direct")?RelayScripts.directFile(tab,tab==0?"https://chatgpt.com/c/test":"https://muse.ai/thread/test","test-key","test-report-2026.pdf","application/pdf","AQID",args.length>4?args[4]:flag?"deliver":"init",3):args.length>3&&args[3].equals("image")?RelayScripts.sendPrepared(tab,body,flag,true):args.length>3?RelayScripts.sendPrepared(tab,body,flag):write?RelayScripts.write(tab,body,flag):RelayScripts.read(tab,flag));
 }
}
