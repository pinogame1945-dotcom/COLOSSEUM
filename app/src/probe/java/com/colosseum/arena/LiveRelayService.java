package com.colosseum.arena;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.LinkedHashMap;
import java.util.ArrayList;

/** One foreground notification, independent user-started Activity owners. Main thread only. */
public final class LiveRelayService extends Service {
 private static final class Run {
  final long ticket;boolean ready;String status="開始準備";
  Run(long ticket){this.ticket=ticket;}
 }
 private static final LinkedHashMap<BrowserActivity,Run> owners=new LinkedHashMap<>();
 private static LiveRelayService instance;
 private static long sequence=0,epoch=0;
 private long boundEpoch=-1;
 private static final String CHANNEL="colosseum_live_test";
 private static final int ID=811;
 private boolean foreground=false;
 private PowerManager.WakeLock cpuLock;
 private final Handler wakeHandler=new Handler(Looper.getMainLooper());
 private final Runnable renewWake=new Runnable(){@Override public void run(){
  if(!foreground||owners.isEmpty()||boundEpoch!=epoch){releaseWake();return;}
  try{
   if(cpuLock==null){PowerManager p=getSystemService(PowerManager.class);if(p==null)return;cpuLock=p.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"COLOSSEUM:ActiveRelay");cpuLock.setReferenceCounted(false);}
   cpuLock.acquire(120000L);wakeHandler.postDelayed(this,60000L);
  }catch(RuntimeException e){android.util.Log.w("COLOSSEUM","CPU wake lock unavailable");releaseWake();}
 }};
 private void ensureWake(){wakeHandler.removeCallbacks(renewWake);renewWake.run();}
 private void releaseWake(){wakeHandler.removeCallbacks(renewWake);if(cpuLock!=null&&cpuLock.isHeld())cpuLock.release();}
 static void launch(BrowserActivity a){
  if(owners.containsKey(a))throw new IllegalStateException("ARENA already registered");
  if(owners.isEmpty())epoch=++sequence;
  Run run=new Run(++sequence);owners.put(a,run);
  try{a.startForegroundService(new Intent(a,LiveRelayService.class).setAction("START").putExtra("ticket",run.ticket));}
  catch(RuntimeException e){owners.remove(a);if(instance!=null)instance.refreshOrStop();throw e;}
 }
 static void update(BrowserActivity a,String msg){
  Run run=owners.get(a);if(run==null)return;run.status=msg;
  if(instance!=null&&instance.foreground&&instance.boundEpoch==epoch)instance.publish();
 }
 static void finish(BrowserActivity a){
  if(owners.remove(a)==null)return;
  if(instance!=null)instance.refreshOrStop();
 }
 @Override public void onCreate(){super.onCreate();instance=this;}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent!=null&&"STOP".equals(intent.getAction())){
   if(intent.getLongExtra("epoch",-1)==epoch&&boundEpoch==epoch)halt();
   else if(owners.isEmpty())stopSelf(id);
   return START_NOT_STICKY;
  }
  long ticket=intent==null?-1:intent.getLongExtra("ticket",-1);
  try{
   getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"COLOSSEUM ARENA",NotificationManager.IMPORTANCE_LOW));
   boundEpoch=epoch;startForeground(ID,notification());foreground=true;
   if(owners.isEmpty()){releaseWake();stopSelf(id);return START_NOT_STICKY;}
   ensureWake();
   BrowserActivity target=null;Run matched=null;
   for(java.util.Map.Entry<BrowserActivity,Run> e:owners.entrySet())if(e.getValue().ticket==ticket){target=e.getKey();matched=e.getValue();break;}
   if(target!=null&&!matched.ready){matched.ready=true;target.liveServiceReady();}
   refreshOrStop();
  }catch(Exception e){halt();}
  return START_NOT_STICKY;
 }
 private Notification notification(){
  PendingIntent stop=PendingIntent.getService(this,(int)(epoch&0x7fffffff),new Intent(this,LiveRelayService.class).setAction("STOP").putExtra("epoch",epoch),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  BrowserActivity last=null;StringBuilder detail=new StringBuilder("稼働 "+owners.size()+" ARENA");
  for(java.util.Map.Entry<BrowserActivity,Run> e:owners.entrySet()){last=e.getKey();detail.append("\n").append(last.relayRoomLabel()).append(": ").append(e.getValue().status);}
  Class<?> target=last==null?BrowserActivity.class:last.getClass();
  PendingIntent open=PendingIntent.getActivity(this,2,new Intent(this,target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("COLOSSEUM / "+owners.size()+" ARENA").setContentText("稼働 "+owners.size()+" ARENA").setStyle(new Notification.BigTextStyle().bigText(detail.toString())).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"STOP ALL",stop).build()).build();
 }
 private void publish(){getSystemService(NotificationManager.class).notify(ID,notification());}
 private void refreshOrStop(){if(owners.isEmpty()){releaseWake();stopSelf();return;}if(foreground&&boundEpoch==epoch)publish();}
 private void notifyStopped(){
  if(boundEpoch!=epoch)return;
  ArrayList<BrowserActivity> snapshot=new ArrayList<>(owners.keySet());owners.clear();epoch=++sequence;
  for(BrowserActivity a:snapshot)a.liveServiceStopped();
 }
 private void halt(){releaseWake();notifyStopped();stopSelf();}
 @Override public void onTaskRemoved(Intent rootIntent){halt();super.onTaskRemoved(rootIntent);}
 @Override public void onDestroy(){releaseWake();if(instance==this){instance=null;foreground=false;stopForeground(STOP_FOREGROUND_REMOVE);notifyStopped();}super.onDestroy();}
}
