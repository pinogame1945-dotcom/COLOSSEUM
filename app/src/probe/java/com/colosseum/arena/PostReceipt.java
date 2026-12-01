package com.colosseum.arena;

/** Post confirmation uses DOM identity, not rendered user-message text. */
final class PostReceipt {
 static boolean fresh(String before,String observed){
  return !before.isEmpty()&&!observed.isEmpty()&&!before.equals(observed);
 }
 static boolean matches(String before,String confirmed,String observed){
  return fresh(before,observed)&&(confirmed.isEmpty()||confirmed.equals(observed));
 }
 // Only Muse may replace an optimistic post ID. Require the actual outgoing
 // text, unique observed ID and adjacent user/answer with the same previous-user anchor.
 static boolean sameBody(String expected,String observed){
  return !expected.isEmpty()&&expected.replace("\r\n","\n").trim().equals(observed.replace("\r\n","\n").trim());
 }
 static boolean museReplacement(String before,String provisional,String observed,String expected,String actual,String prior,boolean adjacent,boolean unique,boolean provisionalPresent){
  return fresh(before,provisional)&&fresh(before,observed)&&!provisional.equals(observed)
   &&before.equals(prior)&&adjacent&&unique&&!provisionalPresent&&sameBody(expected,actual);
 }
 static boolean museFirstReplacement(String provisional,String observed,String expected,String actual,int users,boolean adjacent,boolean unique,boolean provisionalPresent){
  return !provisional.isEmpty()&&!observed.isEmpty()&&!provisional.equals(observed)&&users==1&&adjacent&&unique&&!provisionalPresent&&sameBody(expected,actual);
 }
 // A new thread was independently verified empty before the first click.
 static boolean first(String confirmed,String observed){
  return !observed.isEmpty()&&(confirmed.isEmpty()||confirmed.equals(observed));
 }
}
