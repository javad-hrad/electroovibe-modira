package com.modira.app;
import android.content.*; import android.database.*; import android.database.sqlite.*;
public class BootReceiver extends BroadcastReceiver {
    public void onReceive(Context c, Intent i){
        DBHelper h=new DBHelper(c); SQLiteDatabase db=h.getWritableDatabase();
        long now=System.currentTimeMillis();
        // Catch-up (v1.7): reminders missed while the device was off fire ONLY if their
        // trigger is within the last 24 hours; older ones are silently deactivated so a
        // stale backlog can never spam the user. Posts are staggered by postNotification.
        long windowStart=now-24L*60*60*1000;
        Cursor past=db.rawQuery("SELECT id,title,ringtone_uri,trigger_millis,kind FROM reminders WHERE is_active=1 AND trigger_millis>0 AND trigger_millis<=?",new String[]{String.valueOf(now)});
        while(past.moveToNext()){
            String uri=null, kind="normal"; long trig=0;
            try{ uri=past.getString(2); }catch(Exception e){}
            try{ trig=past.getLong(3); }catch(Exception e){}
            try{ kind=past.getString(4); if(kind==null) kind="normal"; }catch(Exception e){}
            if(trig>=windowStart) ReminderReceiver.postNotification(c,past.getString(1),uri,kind);
            android.content.ContentValues cv=new android.content.ContentValues(); cv.put("is_active",0);
            db.update("reminders",cv,"id=?",new String[]{""+past.getLong(0)});
        }
        past.close();
        // Reschedule future reminders, keeping each one's sound, mode and kind.
        Cursor cur=db.rawQuery("SELECT id,title,trigger_millis,ringtone_uri,mode,kind FROM reminders WHERE is_active=1 AND trigger_millis>?",new String[]{String.valueOf(now)});
        while(cur.moveToNext()){
            String uri=null, mode="notif", kind="normal";
            try{ uri=cur.getString(3); }catch(Exception e){}
            try{ mode=cur.getString(4); if(mode==null) mode="notif"; }catch(Exception e){}
            try{ kind=cur.getString(5); if(kind==null) kind="normal"; }catch(Exception e){}
            ReminderReceiver.schedule(c,cur.getLong(0),cur.getString(1),cur.getLong(2),uri,mode,kind);
        }
        cur.close(); db.close();
    }
}
