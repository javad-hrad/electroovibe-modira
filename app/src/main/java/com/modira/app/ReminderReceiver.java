package com.modira.app;
import android.content.*; import android.app.*; import android.database.*; import android.database.sqlite.*; import android.net.Uri; import android.os.*;
public class ReminderReceiver extends BroadcastReceiver {
    public void onReceive(Context c, Intent i){
        String title=i.getStringExtra("title"); if(title==null) title="MODIRA Reminder";
        String uri=i.getStringExtra("ringtone_uri"); String mode=i.getStringExtra("mode"); long id=i.getLongExtra("rid",0);
        String kind=i.getStringExtra("kind"); if(kind==null) kind="normal";
        fire(c,id,title,uri,mode,kind);
    }
    /** Central firing path used by the alarm, the boot catch-up and the in-app catch-up. */
    public static void fire(Context c,long id,String title,String ringtoneUri,String mode){ fire(c,id,title,ringtoneUri,mode,"normal"); }
    public static void fire(Context c,long id,String title,String ringtoneUri,String mode,String kind){
        if("alarm".equals(mode)){
            // Full-screen ringing screen (works with the screen off / app closed),
            // backed by a full-screen-intent notification.
            // Android 10+ restricts background activity launches. Use a high-priority
            // full-screen alarm notification as the supported entry point.
            if(Build.VERSION.SDK_INT<29){ try{ Intent ring=new Intent(c,AlarmRingActivity.class); ring.putExtra("title",title); ring.putExtra("ringtone_uri",ringtoneUri); ring.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP); c.startActivity(ring); }catch(Exception ignored){} }
            postFullScreen(c,id,title,ringtoneUri);
        } else {
            postNotification(c,title,ringtoneUri,kind);
        }
    }
    static String channelFor(String ringtoneUri){
        if(ringtoneUri==null||ringtoneUri.isEmpty()) return "modira_reminders";
        return "modira_rem_"+Math.abs(ringtoneUri.hashCode());
    }
    static void ensureChannel(Context c,String ringtoneUri){
        if(Build.VERSION.SDK_INT<26) return;
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        String chId=channelFor(ringtoneUri);
        if(nm.getNotificationChannel(chId)!=null) return;
        NotificationChannel ch=new NotificationChannel(chId,"MODIRA Reminders",NotificationManager.IMPORTANCE_HIGH);
        if(ringtoneUri!=null&&!ringtoneUri.isEmpty()){
            android.media.AudioAttributes aa=new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            ch.setSound(Uri.parse(ringtoneUri),aa);
        }
        nm.createNotificationChannel(ch);
    }
    // ===== v1.7: staggered posting (>=500ms apart) + BigTextStyle =====
    private static long lastPostAt=0;
    private static int notifSeq=0;
    private static final Handler POST_HANDLER=new Handler(Looper.getMainLooper());
    /** Reserves the next posting slot: every post happens at least 500ms after the previous one. */
    private static synchronized long reserveSlotDelay(){
        long now=System.currentTimeMillis();
        long at=Math.max(now,lastPostAt+500);
        lastPostAt=at;
        return at-now;
    }
    private static synchronized int nextNotifId(){ return 1000+(notifSeq=(notifSeq+1)%50000)+(int)(System.currentTimeMillis()%997); }
    public static void postNotification(Context c,String title){ postNotification(c,title,null,"normal"); }
    public static void postNotification(Context c,String title,String ringtoneUri){ postNotification(c,title,ringtoneUri,"normal"); }
    public static void postNotification(final Context c,final String title,final String ringtoneUri,String kind){
        final String text="report".equals(kind)? reportText(c,title) : title;
        long delay=reserveSlotDelay();
        final Context app=c.getApplicationContext();
        POST_HANDLER.postDelayed(new Runnable(){ public void run(){ postNow(app,title,text,ringtoneUri); } },delay);
    }
    private static void postNow(Context c,String title,String text,String ringtoneUri){
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            ensureChannel(c,ringtoneUri);
            Intent open=new Intent(c,MainActivity.class); PendingIntent pi=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b= Build.VERSION.SDK_INT>=26? new Notification.Builder(c,channelFor(ringtoneUri)) : new Notification.Builder(c);
            b.setContentTitle("مدیرا - یادآوری").setContentText(text).setSmallIcon(android.R.drawable.ic_dialog_info).setContentIntent(pi).setAutoCancel(true);
            // Full (untruncated) text for long Persian titles.
            b.setStyle(new Notification.BigTextStyle().bigText(text));
            if(Build.VERSION.SDK_INT<26 && ringtoneUri!=null&&!ringtoneUri.isEmpty()) b.setSound(Uri.parse(ringtoneUri));
            nm.notify(nextNotifId(), b.build());
        }catch(Exception e){}
    }
    /** v1.7: end-of-day report text — counts today's daily_plan done/total from the DB. */
    static String reportText(Context c,String fallbackTitle){
        try{
            DBHelper h=new DBHelper(c); SQLiteDatabase rdb=h.getReadableDatabase();
            String today=Jalali.todayGregorian();
            int total=0, done=0;
            Cursor q=rdb.rawQuery("SELECT is_done FROM daily_plan WHERE date=?",new String[]{today});
            while(q.moveToNext()){ total++; if(q.getInt(0)==1) done++; }
            q.close(); rdb.close(); h.close();
            if(total==0) return fallbackTitle;
            int pct=done*100/total;
            return "گزارش امروز: "+done+" از "+total+" برنامه انجام شد ("+pct+"٪)";
        }catch(Exception e){ return fallbackTitle; }
    }
    static void postFullScreen(Context c,long id,String title,String ringtoneUri){
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        ensureChannel(c,ringtoneUri);
        Intent ring=new Intent(c,AlarmRingActivity.class);
        ring.putExtra("title",title); ring.putExtra("ringtone_uri",ringtoneUri);
        ring.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent fs=PendingIntent.getActivity(c,(int)(id==0?999:id),ring,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Intent open=new Intent(c,MainActivity.class); PendingIntent pi=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b= Build.VERSION.SDK_INT>=26? new Notification.Builder(c,channelFor(ringtoneUri)) : new Notification.Builder(c);
        b.setContentTitle("مدیرا - آلارم").setContentText(title).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
         .setContentIntent(pi).setAutoCancel(true).setCategory(Notification.CATEGORY_ALARM).setPriority(Notification.PRIORITY_MAX);
        b.setStyle(new Notification.BigTextStyle().bigText(title));
        if(Build.VERSION.SDK_INT>=29) b.setFullScreenIntent(fs,true);
        nm.notify((int)(id==0?(System.currentTimeMillis()%100000):id), b.build());
    }
    public static void schedule(Context c,long id,String title,long when){ schedule(c,id,title,when,null,"notif","normal"); }
    public static void schedule(Context c,long id,String title,long when,String ringtoneUri,String mode){ schedule(c,id,title,when,ringtoneUri,mode,"normal"); }
    public static void schedule(Context c,long id,String title,long when,String ringtoneUri,String mode,String kind){
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        Intent i=new Intent(c,ReminderReceiver.class); i.putExtra("title",title); i.putExtra("rid",id);
        if(ringtoneUri!=null) i.putExtra("ringtone_uri",ringtoneUri);
        i.putExtra("mode",mode==null?"notif":mode);
        i.putExtra("kind",kind==null?"normal":kind);
        PendingIntent pi=PendingIntent.getBroadcast(c,(int)id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        boolean exactOk=true;
        if(Build.VERSION.SDK_INT>=31){ try{ exactOk=am.canScheduleExactAlarms(); }catch(Exception e){ exactOk=false; } }
        try{
            if(exactOk) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);
        }catch(Exception e){
            try{ am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi); }catch(Exception e2){ am.set(AlarmManager.RTC_WAKEUP,when,pi); }
        }
    }
    /** Cancels the pending alarm for a reminder id (extras are ignored for PendingIntent identity). */
    public static void cancel(Context c,long id){
        try{
            AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
            Intent i=new Intent(c,ReminderReceiver.class);
            PendingIntent pi=PendingIntent.getBroadcast(c,(int)id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            am.cancel(pi); pi.cancel();
        }catch(Exception e){}
    }
}
