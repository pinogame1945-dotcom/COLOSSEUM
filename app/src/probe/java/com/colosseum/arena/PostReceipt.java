package com.colosseum.arena;

/** Post confirmation uses DOM identity, not rendered user-message text. */
final class PostReceipt {
 static boolean fresh(String before,String observed){
  return !before.isEmpty()&&!observed.isEmpty()&&!before.equals(observed);
 }
 static boolean matches(String before,String confirmed,String observed){
  return fresh(before,observed)&&(confirmed.isEmpty()||confirmed.equals(observed));
 }
 // A new thread was independently verified empty before the first click.
 static boolean first(String confirmed,String observed){
  return !observed.isEmpty()&&(confirmed.isEmpty()||confirmed.equals(observed));
 }
}
