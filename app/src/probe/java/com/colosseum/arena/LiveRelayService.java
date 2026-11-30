package com.colosseum.arena;
import android.app.*;
import android.content.*;
import android.os.*;
import java.lang.ref.WeakReference;

/** Keeps the user-started test visible to Android. Does not restart or own account data. */
public final class LiveRelayService extends Service {
 private static WeakReference<BrowserActivity> owner=new WeakReference<>(null);
 private static LiveRelayService instance;
 private static final String CHANNEL="colosseum_live_test";
 private static final int ID=811;
 private boolean foreground=false;
 static void launch(BrowserActivity a){owner=new WeakReference<>(a);a.startForegroundService(new Intent(a,LiveRelayService.class).setAction("START"));}
 static void update(String msg){if(instance!=null&&instance.foreground)instance.getSystemService(NotificationManager.class).notify(ID,instance.notification(msg));}
 static void finish(BrowserActivity a){if(owner.get()==a)owner.clear();a.stopService(new Intent(a,LiveRelayService.class));}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent!=null&&"STOP".equals(intent.getAction())){halt();return START_NOT_STICKY;}
  BrowserActivity a=owner.get();
  if(a==null||intent==null||!"START".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
  instance=this;
  try{
   getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"COLOSSEUM 自動試験",NotificationManager.IMPORTANCE_LOW));
   startForeground(ID,notification("開始準備"));foreground=true;a.liveServiceReady();
  }catch(Exception e){halt();}
  return START_NOT_STICKY;
 }
 private Notification notification(String msg){
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,LiveRelayService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent open=PendingIntent.getActivity(this,2,new Intent(this,BrowserActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("COLOSSEUM / AUTO 試験").setContentText(msg).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"STOP",stop).build()).build();
 }
 private void halt(){BrowserActivity a=owner.get();owner.clear();if(a!=null)a.liveServiceStopped();stopSelf();}
 @Override public void onTaskRemoved(Intent rootIntent){halt();super.onTaskRemoved(rootIntent);}
 @Override public void onDestroy(){if(instance==this)instance=null;foreground=false;stopForeground(STOP_FOREGROUND_REMOVE);BrowserActivity a=owner.get();owner.clear();if(a!=null)a.liveServiceStopped();super.onDestroy();}
}
