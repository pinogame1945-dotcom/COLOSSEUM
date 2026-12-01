package com.colosseum.arena;
public final class PostReceiptTest {
 static void eq(boolean actual,boolean expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
 public static void main(String[] args){
  // There is intentionally no rendered-text parameter.
  eq(PostReceipt.fresh("old","new"),true);
  eq(PostReceipt.fresh("old","old"),false);
  eq(PostReceipt.fresh("","new"),false);
  eq(PostReceipt.fresh("old",""),false);
  eq(PostReceipt.matches("old","","new"),true);
  eq(PostReceipt.matches("old","new","new"),true);
  eq(PostReceipt.matches("old","new","different"),false);
  eq(PostReceipt.matches("old","new","old"),false);
  eq(PostReceipt.matches("old","new",""),false);
  eq(PostReceipt.first("","first"),true);
  eq(PostReceipt.first("first","first"),true);
  eq(PostReceipt.first("first","other"),false);
  eq(PostReceipt.first("",""),false);
  System.out.println("PASS post identity confirmation");
 }
}
