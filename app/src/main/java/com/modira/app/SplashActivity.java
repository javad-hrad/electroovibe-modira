package com.modira.app;
import android.app.*; import android.content.*; import android.database.*; import android.database.sqlite.*; import android.graphics.*; import android.graphics.drawable.*; import android.os.*; import android.view.*; import android.widget.*;
/** v1.9 splash screen (the launcher activity): the MODIRA icon large + «مدیرا» +
    «ElectrooVibe» on the accent gradient for ~900 ms, then MainActivity.
    Colors mirror MainActivity.applyTheme(): the saved accent and theme are read from
    the same settings table so the splash matches the user's chosen look (default =
    Telegram blue, light). MainActivity's auth/session flow is untouched — this
    activity only shows the brand and forwards. */
public class SplashActivity extends Activity {
    static int shade(int c,float f){ int r=Math.min(255,Math.max(0,Math.round(Color.red(c)*f))); int g=Math.min(255,Math.max(0,Math.round(Color.green(c)*f))); int b=Math.min(255,Math.max(0,Math.round(Color.blue(c)*f))); return Color.rgb(r,g,b); }
    static String getSetting(SQLiteDatabase db,String k){ try{ Cursor c=db.rawQuery("SELECT value FROM settings WHERE key=?",new String[]{k}); String v=c.moveToFirst()?c.getString(0):null; c.close(); return v; }catch(Exception e){ return null; } }
    @Override protected void onCreate(Bundle b){ super.onCreate(b);
        int accent=0xFF229ED9; boolean dark=false;
        try{ DBHelper h=new DBHelper(this); SQLiteDatabase db=h.getReadableDatabase();
            String session=getSetting(db,"session_account_id"); String suffix=(session==null||session.isEmpty())?"":"_profile_"+session;
            String acc=getSetting(db,"accent"+suffix); if(acc==null) acc=getSetting(db,"accent");
            String custom=getSetting(db,"accent_hex"+suffix); if(custom==null) custom=getSetting(db,"accent_hex");
            if(custom!=null&&!custom.isEmpty()) try{ accent=Color.parseColor(custom); }catch(Exception ignored){}
            String th=getSetting(db,"theme"+suffix); if(th==null) th=getSetting(db,"theme");
            if("green".equals(acc)) accent=0xFF2EAF6A; else if("purple".equals(acc)) accent=0xFF7C5CD6; else if("orange".equals(acc)) accent=0xFFF07D2B; else if("red".equals(acc)) accent=0xFFE05252; else if("teal".equals(acc)) accent=0xFF12A5A5;
            if("dark".equals(th)) dark=true;
            else if("auto".equals(th)){ int nm=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK; dark=(nm==android.content.res.Configuration.UI_MODE_NIGHT_YES); }
            db.close(); h.close();
        }catch(Exception e){}
        int top=dark? 0xFF17212B : accent;
        int bottom=dark? 0xFF0E1621 : shade(accent,0.70f);
        if(Build.VERSION.SDK_INT>=21) getWindow().setStatusBarColor(top);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        float d=getResources().getDisplayMetrics().density;
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom}));
        ImageView iv=new ImageView(this);
        iv.setImageResource(getResources().getIdentifier("ic_launcher","mipmap",getPackageName()));
        int iconPx=(int)(120*d+0.5f); root.addView(iv,new LinearLayout.LayoutParams(iconPx,iconPx));
        TextView name=new TextView(this); name.setText("مدیرا"); name.setTextSize(36); name.setTextColor(Color.WHITE); name.setTypeface(Typeface.DEFAULT_BOLD); name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(-1,-2); nlp.setMargins(0,(int)(16*d+0.5f),0,0); name.setLayoutParams(nlp); root.addView(name);
        TextView lat=new TextView(this); lat.setText("M O D I R A"); lat.setTextSize(13); lat.setTextColor(0xCCFFFFFF); lat.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams llp=new LinearLayout.LayoutParams(-1,-2); llp.setMargins(0,(int)(4*d+0.5f),0,0); lat.setLayoutParams(llp); root.addView(lat);
        TextView team=new TextView(this); team.setText("ElectrooVibe"); team.setTextSize(14); team.setTextColor(0x99FFFFFF); team.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(-1,-2); tlp.setMargins(0,(int)(26*d+0.5f),0,0); team.setLayoutParams(tlp); root.addView(team);
        setContentView(root);
        new Handler(Looper.getMainLooper()).postDelayed(()->{ try{ startActivity(new Intent(this,MainActivity.class)); }catch(Exception e){} finish(); },900);
    }
}
