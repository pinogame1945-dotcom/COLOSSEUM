package com.colosseum.arena;
public final class RelayScriptsTest{
 public static void main(String[] args){
  int tab=Integer.parseInt(args[0]);boolean write=Boolean.parseBoolean(args[1]);boolean flag=Boolean.parseBoolean(args[2]);
  System.out.println(args.length>3&&args[3].equals("auto")?RelayScripts.autoRead(tab):args.length>3?RelayScripts.sendPrepared(tab,"line 1\nline 2",flag):write?RelayScripts.write(tab,"line 1\nline 2",flag):RelayScripts.read(tab,flag));
 }
}
