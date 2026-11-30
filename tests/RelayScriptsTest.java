package com.colosseum.arena;
public final class RelayScriptsTest{
 public static void main(String[] args){
  int tab=Integer.parseInt(args[0]);boolean write=Boolean.parseBoolean(args[1]);boolean flag=Boolean.parseBoolean(args[2]);
  System.out.println(write?RelayScripts.write(tab,"line 1\nline 2",flag):RelayScripts.read(tab,flag));
 }
}
