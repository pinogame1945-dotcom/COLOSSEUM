package com.colosseum.arena;
final class Participants{
 static final int LEGACY=3, SUPPORTED=59;
 static boolean valid(int mask){return (mask&~SUPPORTED)==0&&Integer.bitCount(mask)>=2;}
 static int[] tabs(int mask){return java.util.stream.IntStream.of(0,1,3,4,5).filter(i->(mask&(1<<i))!=0).toArray();}
 static boolean has(int mask,int t){return t>=0&&t<6&&(mask&(1<<t))!=0;}
 static int next(int mask,int t){int[] a=tabs(mask);for(int i=0;i<a.length;i++)if(a[i]==t)return a[(i+1)%a.length];return a[0];}
 static int index(int mask,int tab){int[] a=tabs(mask);for(int i=0;i<a.length;i++)if(a[i]==tab)return i;return -1;}
 static String key(int mask,String[] urls){if(!valid(mask))return "";for(int i:tabs(mask))if(i>=urls.length||urls[i]==null||urls[i].isEmpty())return "";if(mask==LEGACY)return RelayGuard.fingerprint(urls[0],urls[1],"arena","pair");return RelayGuard.fingerprint(Integer.toString(mask),String.join("\n",java.util.Arrays.stream(tabs(mask)).mapToObj(i->urls[i]).toArray(String[]::new)),"arena","members-v1");}
}
