package com.modira.app;
import android.app.*; import android.content.*; import android.graphics.Color; import android.media.*; import android.net.Uri; import android.os.*; import android.view.*; import android.widget.*;
/** Full-screen alarm ringing screen for reminders in "alarm" mode.
    Shows over the lock screen / turns the screen on, loops the chosen
    (or default alarm) ringtone with vibration until the user stops it. */
public class AlarmRingActivity extends Activity {
    Ringtone ring; Vibrator vib;
    protected void onCreate(Bundle b){ super.onCreate(b);
        if(Build.VERSION.SDK_INT>=27){ setShowWhenLocked(true); setTurnScreenOn(true); }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        String title=getIntent().getStringExtra("title"); if(title==null) title="یادآوری مدیرا";
        String uriStr=getIntent().getStringExtra("ringtone_uri");
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(0xFF0E1621); root.setPadding(48,48,48,48);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView bell=new TextView(this); bell.setText("⏰"); bell.setTextSize(64); bell.setGravity(Gravity.CENTER); root.addView(bell);
        TextView t=new TextView(this); t.setText(title); t.setTextSize(26); t.setTextColor(Color.WHITE); t.setGravity(Gravity.CENTER);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); t.setPadding(0,32,0,16); root.addView(t);
        TextView sub=new TextView(this); sub.setText("یادآوری مدیرا — حالت آلارم"); sub.setTextSize(14); sub.setTextColor(0xFF7F91A4); sub.setGravity(Gravity.CENTER); root.addView(sub);
        Button stop=new Button(this); stop.setText("توقف"); stop.setTextSize(18); stop.setTextColor(Color.WHITE);
        android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable(); g.setColor(0xFF229ED9); g.setCornerRadius(40); stop.setBackground(g);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(200),dp(60)); lp.setMargins(0,dp(48),0,0); stop.setLayoutParams(lp);
        stop.setOnClickListener(v->finish());
        root.addView(stop);
        setContentView(root);
        // sound + vibration
        try{
            Uri uri=(uriStr!=null&&!uriStr.isEmpty())? Uri.parse(uriStr) : RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if(uri==null) uri=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            ring=RingtoneManager.getRingtone(this,uri);
            if(ring!=null){ if(Build.VERSION.SDK_INT>=28) ring.setLooping(true); ring.play(); }
        }catch(Exception e){}
        try{
            vib=(Vibrator)getSystemService(Context.VIBRATOR_SERVICE);
            if(vib!=null){ long[] pat={0,600,300,600,300};
                if(Build.VERSION.SDK_INT>=26) vib.vibrate(VibrationEffect.createWaveform(pat,0));
                else vib.vibrate(pat,0);
            }
        }catch(Exception e){}
    }
    int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    void stopAll(){ try{ if(ring!=null&&ring.isPlaying()) ring.stop(); }catch(Exception e){} try{ if(vib!=null) vib.cancel(); }catch(Exception e){} }
    protected void onDestroy(){ stopAll(); super.onDestroy(); }
}
