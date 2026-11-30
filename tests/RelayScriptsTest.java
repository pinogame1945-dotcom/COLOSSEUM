package com.colosseum.arena;
public final class RelayScriptsTest{
 public static void main(String[] args){
  int tab=Integer.parseInt(args[0]);boolean write=Boolean.parseBoolean(args[1]);boolean flag=Boolean.parseBoolean(args[2]);
  String body=args.length>4?"段落"+"長文の検証。".repeat(75)+"\n\n"+"次の段落。".repeat(75):"line 1\nline 2";
  System.out.println(args.length>3&&args[3].equals("restore")?RelayScripts.restoreProbe(tab):args.length>3&&args[3].equals("posted")?RelayScripts.posted(tab):args.length>3&&args[3].equals("blank")?RelayScripts.blank(tab):args.length>3&&args[3].equals("auto")?RelayScripts.autoRead(tab):args.length>3&&args[3].equals("image")?RelayScripts.sendPrepared(tab,body,flag,true):args.length>3?RelayScripts.sendPrepared(tab,body,flag):write?RelayScripts.write(tab,body,flag):RelayScripts.read(tab,flag));
 }
}
