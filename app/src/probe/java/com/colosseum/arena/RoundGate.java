package com.colosseum.arena;
final class RoundGate {
 private int epoch=0, accepted=0, limit=0, serial=0, expected=0;
 private boolean active=false, pending=false;
 int start(int turns){if(turns<1||turns>20)throw new IllegalArgumentException();epoch++;accepted=0;limit=turns;active=true;pending=false;return epoch;}
 int epoch(){return epoch;}
 int ticket(){return expected;}
 int count(){return accepted;}
 int next(){return accepted%2;}
 boolean active(){return active;}
 boolean issue(){if(!active||pending)return false;pending=true;expected=++serial;return true;}
 boolean accept(int token,int who){if(!active||!pending||token!=expected||who!=next())return false;pending=false;accepted++;if(accepted==limit)active=false;return true;}
 void stop(){epoch++;active=false;pending=false;}
}
