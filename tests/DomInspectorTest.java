package com.colosseum.arena;
public final class DomInspectorTest {
 public static void main(String[] args){
  System.out.println("tap".equals(args[0])?DomInspector.tap(0.65,0.3):DomInspector.script(Boolean.parseBoolean(args[0])));
 }
}
