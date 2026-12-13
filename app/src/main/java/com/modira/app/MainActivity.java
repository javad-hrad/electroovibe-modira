package com.modira.app;
import android.app.*; import android.content.*; import android.content.res.ColorStateList; import android.database.*; import android.database.sqlite.*; import android.graphics.*; import android.graphics.drawable.*; import android.os.*; import android.view.*; import android.widget.*; import java.io.File; import java.util.*;
public class MainActivity extends Activity {
    // ===== Telegram-style theme =====
    // BLUE is the user-chosen accent (v1.7 personalization); applyTheme() reassigns it
    // from settings.accent before any view is built. Default = Telegram blue.
    static int BLUE=0xFF229ED9; static final int GREEN=0xFF4CAF50, RED=0xFFE53935;
    // Theme palette — values are (re)assigned by applyTheme() from settings.theme at startup and on toggle.
    static int BLUE_DARK=0xFF1B7FB8, BG=0xFFEDEDED, CARD=Color.WHITE, SURF2=0xFFF1F1F1,
        INK=0xFF222222, SUB=0xFF707579, DIV=0xFFE3E3E3, APPBAR=0xFF229ED9, NAV=Color.WHITE, STATUSBAR=0xFF1B7FB8;
    static boolean darkTheme=false;
    static final int[] AVATAR_COLORS={0xFF229ED9,0xFF7BC862,0xFFFFB84D,0xFFF77B7B,0xFF9B7BDC,0xFF4FC3C3,0xFFE57BA1};
    DBHelper helper; SQLiteDatabase db; LinearLayout content; String taskFilter="All";
    int currentSection=0; TextView fab; LinearLayout[] navTabs; TextView[] navLabels; View[] navDots;
    int[] tabSections=null; // v1.7: sections shown in the bottom bar (خانه + chosen + بیشتر)
    View navWrap;
    FrameLayout frameLayout; LinearLayout rootLayout, appBarLayout, navBarLayout; View navDividerView;
    String dailyFocus=null; int savedSection=-1; String savedDailyFocus=null, savedCalSel=null;
    // Back-navigation history: stack of previously visited sections.
    final java.util.ArrayDeque<Integer> history=new java.util.ArrayDeque<>();
    // ===== v2.0: bulk multi-select state (Daily plan / Tasks / Calendar agenda) =====
    static final int SEL_NONE=0, SEL_DAILY=1, SEL_TASKS=2, SEL_AGENDA=3;
    int selMode=SEL_NONE;
    /** Which selectable context the rows currently being built belong to (set by the screen). */
    int rowSelContext=SEL_NONE;
    final java.util.LinkedHashSet<Long> selPlanIds=new java.util.LinkedHashSet<>();
    final java.util.LinkedHashSet<Long> selTaskIds=new java.util.LinkedHashSet<>();
    // Auth state
    boolean authShowing=false; int authTab=1; int authStep=0; // authTab: 0=login, 1=register ; authStep: 0=form, 1=verify code
    // Forgot-password flow (v1.6): 0=off, 1=enter contact, 2=enter backup password, 3=set new password
    int forgotStep=0; String forgotContact=""; long forgotAccountId=-1;
    // Calendar state
    int calJy=-1, calJm=1; String calSel=null;
    boolean calGreg=false; int calGy=-1, calGm=1;
    static final String[] GMONTHS={"January","February","March","April","May","June","July","August","September","October","November","December"};
    static final String[] JMONTHS={"فروردین","اردیبهشت","خرداد","تیر","مرداد","شهریور","مهر","آبان","آذر","دی","بهمن","اسفند"};
    int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    GradientDrawable rounded(int color,int radiusDp){ GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radiusDp)); return g; }
    GradientDrawable circleBg(int color){ GradientDrawable g=new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color); return g; }

    // ===== v1.9: visual polish helpers =====
    /** Blends color b over color a by factor t (0..1) — used for accent tints/shades. */
    static int blend(int a,int b,float t){ return Color.rgb(
        Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*t),
        Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*t),
        Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t)); }
    /** Accent-tinted surface: the accent mixed into the current card color. */
    int accentTint(float t){ return blend(CARD,BLUE,t); }
    GradientDrawable gradientV(int top,int bottom,int radiusDp){ GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom}); g.setCornerRadius(dp(radiusDp)); return g; }
    /** App-bar gradient: current bar color fading to a darker shade of itself (works in both palettes). */
    GradientDrawable appBarGradient(){ return gradientV(APPBAR,shade(APPBAR,0.70f),0); }
    GradientDrawable fabGradient(){ GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{shade(BLUE,1.12f),shade(BLUE,0.72f)}); g.setShape(GradientDrawable.OVAL); return g; }
    /** Rounded outline input background: card-color fill + a divider stroke. */
    GradientDrawable inputBg(){ GradientDrawable g=rounded(CARD,12); g.setStroke(dp(1),blend(DIV,INK,0.12f)); return g; }
    /** 1dp divider hairline for use inside cards. */
    View hairline(){ View v=new View(this); v.setBackgroundColor(DIV); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Math.max(1,dp(1))); lp.setMargins(dp(2),dp(6),dp(2),dp(6)); v.setLayoutParams(lp); return v; }
    /** Padded vertical container used as the view of edit dialogs. */
    LinearLayout dialogForm(){ LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18),dp(10),dp(18),dp(2)); return l; }
    /** Centered empty state: a large soft glyph + a one-line hint. */
    void emptyState(String glyph,String hint){
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER); box.setPadding(dp(16),dp(30),dp(16),dp(22));
        TextView g=new TextView(this); g.setText(glyph); g.setTextSize(42); g.setTextColor(SUB); g.setAlpha(0.45f); g.setGravity(Gravity.CENTER); box.addView(g);
        TextView h=new TextView(this); h.setText(hint); h.setTextSize(13); h.setTextColor(SUB); h.setGravity(Gravity.CENTER); h.setPadding(0,dp(8),0,0); box.addView(h);
        content.addView(box);
    }
    /** v1.9 menu row (More menu / Settings): accent-tinted circular badge + title + subtitle + chevron. */
    LinearLayout menuRow(String glyph,String title,String subtitle,View.OnClickListener click){
        LinearLayout wrap=new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL); wrap.setBackground(rounded(CARD,16));
        LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(-1,-2); wlp.setMargins(0,dp(3),0,dp(3)); wrap.setLayoutParams(wlp); wrap.setElevation(dp(2));
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(12),dp(11),dp(12),dp(11));
        TextView badge=new TextView(this); badge.setText(glyph); badge.setTextSize(17); badge.setTextColor(BLUE_DARK); badge.setTypeface(Typeface.DEFAULT_BOLD); badge.setGravity(Gravity.CENTER);
        badge.setBackground(circleBg(accentTint(0.16f)));
        row.addView(badge,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout mid=new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL); mid.setPadding(dp(12),0,dp(8),0);
        TextView tt=new TextView(this); tt.setText(title); tt.setTextSize(15); tt.setTextColor(INK); tt.setTypeface(Typeface.DEFAULT_BOLD); tt.setMaxLines(1); tt.setEllipsize(android.text.TextUtils.TruncateAt.END); mid.addView(tt);
        if(subtitle!=null&&!subtitle.isEmpty()){ TextView st=new TextView(this); st.setText(subtitle); st.setTextSize(12); st.setTextColor(SUB); st.setMaxLines(2); st.setEllipsize(android.text.TextUtils.TruncateAt.END); mid.addView(st); }
        row.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
        TextView ch=new TextView(this); ch.setText("‹"); ch.setTextSize(22); ch.setTextColor(SUB); row.addView(ch);
        wrap.addView(row); if(click!=null) wrap.setOnClickListener(click);
        content.addView(wrap); return wrap;
    }
    /** v1.9 dashboard progress ring: canvas arc in the accent color with the % in the center. */
    static class RingView extends View {
        int pct=0; int ringColor=0xFF229ED9, trackColor=0xFFE3E3E3, textColor=0xFF222222;
        RingView(Context c){ super(c); }
        void setData(int p,int col,int track,int ink){ pct=Math.max(0,Math.min(100,p)); ringColor=col; trackColor=track; textColor=ink; invalidate(); }
        @Override protected void onDraw(Canvas cv){ super.onDraw(cv);
            float d=getResources().getDisplayMetrics().density;
            float w=getWidth(), h=getHeight(); float sw=9*d; float r=Math.min(w,h)/2f-sw/2f-2*d;
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(sw); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(trackColor); cv.drawCircle(w/2f,h/2f,r,p);
            p.setColor(ringColor); RectF o=new RectF(w/2f-r,h/2f-r,w/2f+r,h/2f+r); cv.drawArc(o,-90f,3.6f*pct,false,p);
            Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG); tp.setColor(textColor); tp.setTextSize(19*d); tp.setTypeface(Typeface.DEFAULT_BOLD); tp.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm=tp.getFontMetrics();
            cv.drawText(pct+"٪",w/2f,h/2f-(fm.ascent+fm.descent)/2f,tp);
        }
    }

    protected void onCreate(Bundle b){ super.onCreate(b); helper=new DBHelper(this); db=helper.getWritableDatabase();
        applyTheme();
        if(Build.VERSION.SDK_INT>=33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
        if(Build.VERSION.SDK_INT>=26){ NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE); nm.createNotificationChannel(new NotificationChannel("modira_reminders","MODIRA Reminders",NotificationManager.IMPORTANCE_HIGH)); nm.createNotificationChannel(new NotificationChannel("modira_verify","MODIRA Verification",NotificationManager.IMPORTANCE_HIGH)); }
        catchUpReminders();
        if(Build.VERSION.SDK_INT>=21) getWindow().setStatusBarColor(STATUSBAR);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        FrameLayout frame=new FrameLayout(this); frameLayout=frame; frame.setBackgroundColor(BG);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG); rootLayout=root;
        frame.addView(root,new FrameLayout.LayoutParams(-1,-1));

        // --- App bar (Telegram blue) ---
        LinearLayout bar=new LinearLayout(this); bar.setOrientation(LinearLayout.VERTICAL); bar.setBackground(appBarGradient()); appBarLayout=bar;
        bar.setPadding(dp(16),dp(12),dp(16),dp(12));
        // v1.5: no app-name title in the main app bar (user request) — just the date line.
        TextView barSub=new TextView(this); barSub.setText(Jalali.weekdayFa()+" "+Jalali.todayJalali()); barSub.setTextSize(15); barSub.setTextColor(Color.WHITE); barSub.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(barSub); root.addView(bar);

        // --- Content scroll ---
        content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(10),dp(10),dp(10),dp(10));
        ScrollView cs=new ScrollView(this); cs.addView(content); root.addView(cs,new LinearLayout.LayoutParams(-1,0,1));

        // --- Bottom navigation ---
        navWrap=buildBottomNav(); root.addView(navWrap);

        // --- FAB (Telegram pencil-style round +) ---
        fab=new TextView(this); fab.setText("+"); fab.setTextSize(30); fab.setTextColor(Color.WHITE); fab.setGravity(Gravity.CENTER);
        fab.setBackground(fabGradient()); fab.setElevation(dp(6));
        FrameLayout.LayoutParams flp=new FrameLayout.LayoutParams(dp(56),dp(56)); flp.gravity=Gravity.BOTTOM|Gravity.END; flp.setMargins(dp(16),0,dp(16),dp(74));
        fab.setLayoutParams(flp); fab.setOnClickListener(v->fabAction()); frame.addView(fab);

        setContentView(frame);
        if(b!=null){ savedSection=b.getInt("section",-1); savedDailyFocus=b.getString("dailyFocus"); savedCalSel=b.getString("calSel"); }
        String sess=getSetting("session_account_id");
        if(sess==null||sess.isEmpty()) showAuth();
        else if(savedSection>=0){ if(savedDailyFocus!=null) dailyFocus=savedDailyFocus; if(savedCalSel!=null) calSel=savedCalSel; showSection(savedSection); }
        else showDashboard();
    }

    // ===== settings helpers =====
    String getSetting(String k){ try{ Cursor c=db.rawQuery("SELECT value FROM settings WHERE key=?",new String[]{k}); String v=c.moveToFirst()?c.getString(0):null; c.close(); return v; }catch(Exception e){ return null; } }
    void setSetting(String k,String v){ ContentValues cv=new ContentValues(); cv.put("key",k); cv.put("value",v); db.insertWithOnConflict("settings",null,cv,SQLiteDatabase.CONFLICT_REPLACE); }
    String profileSettingKey(String key){ long id=sessionId(); return id>0?key+"_profile_"+id:key; }
    String getProfileSetting(String key){ String value=getSetting(profileSettingKey(key)); return value==null?getSetting(key):value; }
    void setProfileSetting(String key,String value){ setSetting(profileSettingKey(key),value); }
    long sessionId(){ String s=getSetting("session_account_id"); if(s==null||s.isEmpty()) return -1; try{ return Long.parseLong(s); }catch(Exception e){ return -1; } }

    // ===== password hashing (salted SHA-256, never plaintext) =====
    static String newSalt(){ byte[] b=new byte[16]; new java.security.SecureRandom().nextBytes(b); return hex(b); }
    static String hex(byte[] b){ StringBuilder sb=new StringBuilder(); for(byte x:b) sb.append(String.format("%02x",x)); return sb.toString(); }
    static String sha256Hex(String s){ try{ java.security.MessageDigest md=java.security.MessageDigest.getInstance("SHA-256"); return hex(md.digest(s.getBytes("UTF-8"))); }catch(Exception e){ return ""; } }
    static String hashPw(String salt,String pw){ return sha256Hex(salt+":"+pw); }
    static final String ADMIN_EMAIL="javad.hamidi13990@gmail.com";
    /** STRICT normalizer — ONLY for verification codes, phones, passwords and numeric/date/time
        fields: converts Persian (U+06F0-06F9) and Arabic-Indic (U+0660-0669) digits to Latin 0-9,
        trims, and drops spaces/ZWNJ so values typed with a Persian keyboard match Latin ones.
        NEVER use this on free text/titles: it deletes every space (that was the v1.6 bug that
        garbled chat-parsed titles like «مطالعه کنترل خطی» into «مطالعهکنترلخطی»). */
    static String normDigitsStrict(String s){ if(s==null) return ""; StringBuilder sb=new StringBuilder();
        for(int i=0;i<s.length();i++){ char c=s.charAt(i);
            if(c>='\u06F0'&&c<='\u06F9') sb.append((char)('0'+(c-'\u06F0')));
            else if(c>='\u0660'&&c<='\u0669') sb.append((char)('0'+(c-'\u0660')));
            else if(c=='\u200C'||c==' ') continue;
            else sb.append(c); }
        return sb.toString().trim(); }
    /** TEXT normalizer (v1.7) — for free Persian text and parser matching ONLY: converts
        Persian/Arabic-Indic digits to Latin 0-9 and preserves EVERY other character exactly
        as typed — spaces, ZWNJ, punctuation and Arabic ي/ك are all kept untouched, and the
        spelling is never altered. The conversion is 1 char -> 1 char, so match offsets found
        in the normalized string are valid in the original string too. */
    static String normDigitsText(String s){ if(s==null) return ""; StringBuilder sb=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++){ char c=s.charAt(i);
            if(c>='\u06F0'&&c<='\u06F9') sb.append((char)('0'+(c-'\u06F0')));
            else if(c>='\u0660'&&c<='\u0669') sb.append((char)('0'+(c-'\u0660')));
            else sb.append(c); }
        return sb.toString(); }
    /** Renders Latin digits as Persian digits (for Jalali calendar display). */
    static String faDigits(String s){ if(s==null) return ""; StringBuilder sb=new StringBuilder();
        for(int i=0;i<s.length();i++){ char c=s.charAt(i); if(c>='0'&&c<='9') sb.append((char)('\u06F0'+(c-'0'))); else sb.append(c); } return sb.toString(); }

    // ===== instant-reminder catch-up on app start =====
    void catchUpReminders(){ try{ long now=System.currentTimeMillis();
        // v1.7: only reminders missed within the last 24h fire (staggered inside
        // postNotification); older ones are silently deactivated — no notification spam.
        long windowStart=now-24L*60*60*1000;
        Cursor c=db.rawQuery("SELECT id,title,ringtone_uri,trigger_millis,kind FROM reminders WHERE is_active=1 AND trigger_millis>0 AND trigger_millis<=?",new String[]{""+now});
        while(c.moveToNext()){ String uri=null, kind="normal"; long trig=0;
            try{ uri=c.getString(2); }catch(Exception e){}
            try{ trig=c.getLong(3); }catch(Exception e){}
            try{ kind=c.getString(4); if(kind==null) kind="normal"; }catch(Exception e){}
            if(trig>=windowStart) ReminderReceiver.postNotification(this,c.getString(1),uri,kind);
            ContentValues cv=new ContentValues(); cv.put("is_active",0); db.update("reminders",cv,"id=?",new String[]{""+c.getLong(0)}); }
        c.close(); }catch(Exception e){} }

    // ===== navigation core =====
    /** In-app navigation: pushes the current section so Back returns to it. */
    void go(int section){ if(section==currentSection){ showSection(section); return; } history.push(currentSection); showSection(section); }
    /** Bottom-tab navigation: a tab is a root; Back from a tab root goes to Dashboard first. */
    void goTab(int section){ history.clear(); if(section!=0) history.push(0); showSection(section); }
    @Override public void onBackPressed(){
        if(authShowing){ if(forgotStep>0){ forgotStep=0; showAuth(); } else if(authStep==1){ authStep=0; showAuth(); } else showExitDialog(); return; }
        // v2.0: Back inside multi-select mode just leaves the mode, not the screen.
        if(selMode!=SEL_NONE){ exitSelection(); showSection(currentSection); return; }
        if(!history.isEmpty()){ showSection(history.pop()); return; }
        if(currentSection!=0){ showSection(0); return; }
        showExitDialog();
    }
    @Override protected void onSaveInstanceState(Bundle b){ super.onSaveInstanceState(b); b.putInt("section",currentSection); if(dailyFocus!=null) b.putString("dailyFocus",dailyFocus); if(calSel!=null) b.putString("calSel",calSel); }
    void showExitDialog(){ new AlertDialog.Builder(this).setTitle("خروج از مدیرا").setMessage("آیا می‌خواهید از برنامه خارج شوید؟")
        .setPositiveButton("خروج",(d,w)->finish()).setNegativeButton("انصراف",null).show(); }

    // ===== v1.7: user-chosen bottom tabs (settings.bottom_tabs = CSV of section ids) =====
    static final int[] TAB_CANDIDATES={1,14,3,5,6,8,7,2};
    static final String[] TAB_CANDIDATE_NAMES={"وظایف","تقویم","برنامه روزانه","مطالعه","دفترچه شخصی","اهداف","عادت‌ها","پروژه‌ها"};
    static String tabLabelFor(int section){ switch(section){ case 0: return "خانه"; case 1: return "وظایف"; case 14: return "تقویم"; case 3: return "برنامه"; case 5: return "مطالعه"; case 6: return "دفترچه"; case 8: return "اهداف"; case 7: return "عادت‌ها"; case 2: return "پروژه‌ها"; default: return "بیشتر"; } }
    /** Chosen middle tabs: داشبورد (0) + up to 3 user sections + بیشتر (99). Default = وظایف، تقویم، مطالعه. */
    int[] chosenTabs(){
        java.util.ArrayList<Integer> out=new java.util.ArrayList<>();
        String csv=getSetting("bottom_tabs");
        if(csv!=null&&!csv.trim().isEmpty()){
            for(String p: csv.split(",")){ try{ int id=Integer.parseInt(p.trim()); boolean cand=false; for(int cId: TAB_CANDIDATES) if(cId==id) cand=true; if(cand&&!out.contains(id)&&out.size()<3) out.add(id); }catch(Exception e){} }
        }
        if(out.isEmpty()){ out.add(1); out.add(14); out.add(5); }
        int[] r=new int[out.size()]; for(int i=0;i<r.length;i++) r[i]=out.get(i); return r;
    }
    LinearLayout buildBottomNav(){
        LinearLayout nav=new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setBackgroundColor(NAV); navBarLayout=nav;
        nav.setPadding(0,dp(6),0,dp(6));
        int[] chosen=chosenTabs();
        tabSections=new int[chosen.length+2]; tabSections[0]=0;
        for(int i=0;i<chosen.length;i++) tabSections[i+1]=chosen[i];
        tabSections[tabSections.length-1]=99;
        int n=tabSections.length;
        navTabs=new LinearLayout[n]; navLabels=new TextView[n]; navDots=new View[n];
        for(int i=0;i<n;i++){ final int section=tabSections[i];
            LinearLayout tab=new LinearLayout(this); tab.setOrientation(LinearLayout.VERTICAL); tab.setGravity(Gravity.CENTER); tab.setPadding(dp(4),dp(5),dp(4),dp(5));
            View dot=new View(this); LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(dp(7),dp(7)); dot.setLayoutParams(dlp);
            TextView lab=new TextView(this); lab.setText(tabLabelFor(section)); lab.setTextSize(13); lab.setGravity(Gravity.CENTER); lab.setPadding(0,dp(3),0,0);
            tab.addView(dot); tab.addView(lab);
            tab.setOnClickListener(v->goTab(section));
            LinearLayout.LayoutParams ntlp=new LinearLayout.LayoutParams(0,-2,1); ntlp.setMargins(dp(3),0,dp(3),0); nav.addView(tab,ntlp);
            navTabs[i]=tab; navLabels[i]=lab; navDots[i]=dot;
        }
        // wrap with top divider
        LinearLayout wrap=new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        View div=new View(this); div.setBackgroundColor(DIV); navDividerView=div; wrap.addView(div,new LinearLayout.LayoutParams(-1,dp(1)));
        wrap.addView(nav); return wrap;
    }
    void updateNav(int selected){
        if(navLabels==null) return;
        for(int i=0;i<navLabels.length;i++){ boolean sel=i==selected;
            navLabels[i].setTextColor(sel?BLUE:SUB); navLabels[i].setTypeface(sel?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
            navDots[i].setBackground(sel?circleBg(BLUE):null);
            if(navTabs!=null&&navTabs[i]!=null) navTabs[i].setBackground(sel? rounded(accentTint(0.14f),14):null);
        }
    }
    int tabFor(int section){ if(tabSections!=null){ for(int i=0;i<tabSections.length;i++) if(tabSections[i]==section) return i; return tabSections.length-1; } return 0; }
    void fabAction(){ switch(currentSection){
        case 0: case 1: editTask(0,null,null,null,"Medium",0,0); break;
        case 2: editProject(0,null,null,"Active"); break;
        case 3: editDaily(0,today(),"08:00","09:00",null); break;
        case 4: editEvent(0,null,null,today(),"10:00"); break;
        case 5: new AlertDialog.Builder(this).setTitle("مطالعه").setItems(new String[]{"جلسه مطالعه جدید","درس جدید"},(d,w)->{ if(w==0)editSession(); else editSubject(0,null); }).show(); break;
        case 6: editNote(0,null,null); break;
        case 7: editHabit(0,null); break;
        case 8: editGoal(0,null,null,today(),0,"Active"); break;
        case 9: editReminder(); break;
        case 14: new AlertDialog.Builder(this).setTitle("افزودن برای "+Jalali.formatGregorian(calSel)).setItems(new String[]{"وظیفه جدید برای این روز","رویداد جدید برای این روز","یادآوری برای این روز"},(d,w)->{ if(w==0) editTask(0,null,null,calSel,"Medium",0,0,()->showCalendar()); else if(w==1) editEvent(0,null,null,calSel,"10:00",()->showCalendar()); else editReminder(calSel,()->showCalendar()); }).show(); break;
        default: showDashboard(); break; } }
    void setFab(boolean visible){ if(fab!=null) fab.setVisibility(visible?View.VISIBLE:View.GONE); }

    // ===== shared UI builders =====
    void clear(){ content.removeAllViews(); }
    TextView tv(String s){ return tv(s,16,INK,false); }
    TextView tv(String s,int size,int color,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(dp(4),dp(4),dp(4),dp(4)); content.addView(t); return t; }
    void sectionLabel(String s){ LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(6),dp(14),dp(6),dp(4));
        View barv=new View(this); barv.setBackground(rounded(BLUE,2)); row.addView(barv,new LinearLayout.LayoutParams(dp(4),dp(15)));
        TextView t=new TextView(this); t.setText(s); t.setTextSize(13); t.setTextColor(BLUE_DARK); t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(dp(7),0,0,0); row.addView(t);
        content.addView(row); }
    LinearLayout card(){ LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setBackground(rounded(CARD,16)); c.setElevation(dp(2)); c.setPadding(dp(14),dp(12),dp(14),dp(12));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,dp(4),0,dp(8)); c.setLayoutParams(lp); content.addView(c); return c; }
    TextView cardTv(LinearLayout card,String s,int size,int color,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(dp(2),dp(3),dp(2),dp(3)); card.addView(t); return t; }
    Button styledBtn(String s,boolean primary,View.OnClickListener o){ Button b=new Button(this); b.setText(s); b.setTextSize(15); b.setAllCaps(false);
        if(primary){ b.setBackground(gradientV(shade(BLUE,1.05f),shade(BLUE,0.80f),12)); b.setTextColor(Color.WHITE); } else { GradientDrawable sb=rounded(SURF2,12); sb.setStroke(dp(1),DIV); b.setBackground(sb); b.setTextColor(INK); }
        b.setElevation(dp(1));
        b.setPadding(dp(10),dp(6),dp(10),dp(6)); b.setOnClickListener(o);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,dp(4),0,dp(4)); b.setLayoutParams(lp); content.addView(b); return b; }
    // Telegram chat-style row: circular avatar + bold title + gray subtitle + trailing time
    LinearLayout chatRow(String title,String subtitle,String trailing,View.OnClickListener click){
        LinearLayout wrap=new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL); wrap.setBackground(rounded(CARD,16));
        LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(-1,-2); wlp.setMargins(0,dp(3),0,dp(3)); wrap.setLayoutParams(wlp); wrap.setElevation(dp(2));
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(12),dp(10),dp(12),dp(10));
        TextView av=new TextView(this); String letter=(title==null||title.trim().isEmpty())?"؟":title.trim().substring(0,1);
        av.setText(letter); av.setTextSize(19); av.setTextColor(Color.WHITE); av.setTypeface(Typeface.DEFAULT_BOLD); av.setGravity(Gravity.CENTER);
        int col=AVATAR_COLORS[Math.abs(title==null?0:title.hashCode())%AVATAR_COLORS.length]; av.setBackground(circleBg(col));
        LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(dp(52),dp(52)); row.addView(av,alp);
        LinearLayout mid=new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL); mid.setPadding(dp(12),0,dp(8),0);
        TextView tt=new TextView(this); tt.setText(title); tt.setTextSize(16); tt.setTextColor(INK); tt.setTypeface(Typeface.DEFAULT_BOLD); tt.setMaxLines(1); tt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        mid.addView(tt);
        if(subtitle!=null&&!subtitle.isEmpty()){ TextView st=new TextView(this); st.setText(subtitle); st.setTextSize(13); st.setTextColor(SUB); st.setMaxLines(2); st.setEllipsize(android.text.TextUtils.TruncateAt.END); mid.addView(st); }
        row.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
        if(trailing!=null&&!trailing.isEmpty()){ TextView tr=new TextView(this); tr.setText(trailing); tr.setTextSize(12); tr.setTextColor(SUB); row.addView(tr); }
        wrap.addView(row); if(click!=null) wrap.setOnClickListener(click);
        content.addView(wrap); return wrap;
    }
    EditText quickField(String hint){ EditText e=new EditText(this); e.setHint(hint); e.setTextSize(15); e.setSingleLine(true); e.setTextColor(INK); e.setHintTextColor(SUB);
        GradientDrawable qg=rounded(CARD,20); qg.setStroke(dp(1),blend(DIV,INK,0.12f)); e.setBackground(qg); e.setPadding(dp(16),dp(10),dp(16),dp(10)); e.setElevation(dp(1)); return e; }
    LinearLayout quickAddRow(String hint, java.util.function.Consumer<String> onAdd){
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2); rlp.setMargins(0,dp(2),0,dp(8)); row.setLayoutParams(rlp);
        EditText e=quickField(hint); row.addView(e,new LinearLayout.LayoutParams(0,-2,1));
        TextView plus=new TextView(this); plus.setText("+"); plus.setTextSize(24); plus.setTextColor(Color.WHITE); plus.setGravity(Gravity.CENTER); plus.setBackground(circleBg(BLUE)); plus.setElevation(dp(3));
        LinearLayout.LayoutParams plp=new LinearLayout.LayoutParams(dp(44),dp(44)); plp.setMargins(dp(8),0,0,0); plus.setLayoutParams(plp);
        plus.setOnClickListener(v->{ String s=e.getText().toString().trim(); if(!s.isEmpty()) onAdd.accept(s); });
        row.addView(plus); content.addView(row); return row;
    }
    TextView chip(String label,boolean selected,View.OnClickListener o){ TextView t=new TextView(this); t.setText(label); t.setTextSize(14); t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14),dp(7),dp(14),dp(7)); t.setBackground(rounded(selected?BLUE:CARD,18)); t.setTextColor(selected?Color.WHITE:SUB);
        t.setOnClickListener(o); return t; }

    void showSection(int i){ rowSelContext=SEL_NONE;
        // v2.0: selection belongs to its screen — leaving that section clears it.
        if((selMode==SEL_DAILY&&i!=3)||(selMode==SEL_TASKS&&i!=1)||(selMode==SEL_AGENDA&&i!=14)) exitSelection();
        currentSection=i; updateNav(tabFor(i)); setFab(i<=9||i==14); switch(i){case 0:showDashboard();break;case 1:showTasks();break;case 2:showProjects();break;case 3:showDaily();break;case 4:showEvents();break;case 5:showStudy();break;case 6:showNotes("");break;case 7:showHabits();break;case 8:showGoals();break;case 9:showReminders();break;case 10:showAnalytics();break;case 11:showBackup();break;case 12:showSettings();break;case 13:showAbout();break;case 14:showCalendar();break;case 15:showAiChat();break;case 16:showTimetable();break;case 17:showEisenhower();break;case 99:showMore();break;} }
    String today(){ return Jalali.todayGregorian(); }
    int count(String sql,String[] a){ Cursor c=db.rawQuery(sql,a); c.moveToFirst(); int v=c.getInt(0); c.close(); return v; }

    // ===== MORE menu (Telegram-style list) =====
    void showMore(){ currentSection=99; updateNav(tabFor(currentSection)); setFab(false); clear();
        sectionLabel("بیشتر");
        menuRow("◆","پروژه‌ها","پروژه‌ها و پیشرفت آن‌ها",v->go(2));
        menuRow("▦","تقویم","تقویم شمسی ماهانه — کارها، رویدادها و عقب‌افتاده‌ها",v->go(14));
        menuRow("☰","برنامه روزانه","وظایف و فعالیت‌های زمان‌بندی‌شده امروز و روزها",v->go(3));
        menuRow("◉","رویدادها","تقویم شمسی و رویدادهای پیش رو",v->go(4));
        menuRow("✎","دفترچه شخصی","یادداشت‌های شخصی با جستجو",v->go(6));
        menuRow("↻","عادت‌ها","پیگیری عادت‌های روزانه و هفتگی",v->go(7));
        menuRow("◎","اهداف","هدف‌ها و درصد پیشرفت آن‌ها",v->go(8));
        menuRow("◕","یادآوری‌ها","هشدارهای زمان‌دار با اعلان",v->go(9));
        menuRow("◐","تحلیل و پیشنهاد","تحلیل عملکرد و پیشنهاد هوشمند آفلاین",v->go(10));
        menuRow("✦","گفت‌وگو با دستیار","با دستیار چت کنید تا از روی پیام شما برنامه و یادآوری بسازد",v->go(15));
        menuRow("▤","برنامه هفتگی","جدول کلاسی هفته — روزها، ساعت‌ها و تیک انجام",v->go(16));
        menuRow("▩","ماتریس آیزنهاور","دسته‌بندی وظایف بر اساس مهم و فوری بودن",v->go(17));
        menuRow("▣","پشتیبان‌گیری","خروجی و بازیابی رمزنگاری‌شده اطلاعات",v->go(11));
        menuRow("≡","تنظیمات","تم برنامه و یادداشت پشتیبان",v->go(12));
        menuRow("i","درباره ما","مدیرا (MODIRA) — تیم ElectrooVibe",v->go(13));
    }

    // ===== DASHBOARD =====
    void showDashboard(){ currentSection=0; updateNav(tabFor(currentSection)); setFab(true); clear();
        int total=count("SELECT COUNT(*) FROM tasks WHERE deadline=?",new String[]{today()});
        int done=count("SELECT COUNT(*) FROM tasks WHERE deadline=? AND is_done=1",new String[]{today()});
        int overdue=count("SELECT COUNT(*) FROM tasks WHERE deadline<? AND is_done=0 AND deadline IS NOT NULL AND deadline!=''",new String[]{today()});
        int pct=total==0?0:done*100/total;
        LinearLayout hero=card();
        cardTv(hero,"امروز — "+Jalali.weekdayFa()+" "+Jalali.todayJalali(),17,INK,true);
        LinearLayout hrow=new LinearLayout(this); hrow.setOrientation(LinearLayout.HORIZONTAL); hrow.setGravity(Gravity.CENTER_VERTICAL); hrow.setPadding(0,dp(8),0,dp(2));
        RingView ring=new RingView(this); ring.setData(pct,BLUE,DIV,INK);
        hrow.addView(ring,new LinearLayout.LayoutParams(dp(88),dp(88)));
        LinearLayout hcol=new LinearLayout(this); hcol.setOrientation(LinearLayout.VERTICAL); hcol.setPadding(dp(14),0,0,0);
        cardTv(hcol,"پیشرفت روزانه: "+pct+"٪",16,INK,true);
        cardTv(hcol,done+" از "+total+" وظیفه امروز انجام شده",13,SUB,false);
        cardTv(hcol,overdue>0? (overdue+" وظیفه عقب‌افتاده") : "وظیفه عقب‌افتاده‌ای نیست",13,overdue>0?RED:SUB,overdue>0);
        hrow.addView(hcol,new LinearLayout.LayoutParams(0,-2,1));
        hero.addView(hrow);
        // stat chips row
        int studyToday=count("SELECT COALESCE(SUM(minutes),0) FROM study_sessions WHERE date=?",new String[]{today()});
        LinearLayout stats=new LinearLayout(this); stats.setOrientation(LinearLayout.HORIZONTAL);
        String[][] data={{"وظایف امروز",""+total,"✓"},{"عقب‌افتاده",""+overdue,"✕"},{"مطالعه امروز",studyToday+" د","◔"}};
        for(String[] d: data){ LinearLayout sc=new LinearLayout(this); sc.setOrientation(LinearLayout.VERTICAL); sc.setGravity(Gravity.CENTER); sc.setBackground(rounded(accentTint(0.10f),16)); sc.setPadding(dp(4),dp(9),dp(4),dp(9));
            TextView gl=new TextView(this); gl.setText(d[2]); gl.setTextSize(15); gl.setTextColor(BLUE_DARK); gl.setTypeface(Typeface.DEFAULT_BOLD); gl.setGravity(Gravity.CENTER);
            TextView v=new TextView(this); v.setText(d[1]); v.setTextSize(17); v.setTextColor(INK); v.setTypeface(Typeface.DEFAULT_BOLD); v.setGravity(Gravity.CENTER);
            TextView l=new TextView(this); l.setText(d[0]); l.setTextSize(11); l.setTextColor(SUB); l.setGravity(Gravity.CENTER);
            sc.addView(gl); sc.addView(v); sc.addView(l); LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(0,-2,1); slp.setMargins(dp(3),dp(2),dp(3),dp(6)); stats.addView(sc,slp); }
        content.addView(stats);
        String wSat=weekSaturday(); String wFri=addDays(wSat,6);
        int wTot=count("SELECT COUNT(*) FROM daily_plan WHERE date>=? AND date<=?",new String[]{wSat,wFri});
        int wDn=count("SELECT COUNT(*) FROM daily_plan WHERE date>=? AND date<=? AND is_done=1",new String[]{wSat,wFri});
        int wPct=wTot==0?0:wDn*100/wTot;
        LinearLayout wcard=card(); cardTv(wcard,"پیشرفت برنامه هفتگی: "+wDn+" از "+wTot+" بلوک ("+wPct+"٪)",14,INK,true);
        ProgressBar wpb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); wpb.setMax(100); wpb.setProgress(wPct);
        if(Build.VERSION.SDK_INT>=21){ wpb.setProgressTintList(ColorStateList.valueOf(BLUE)); wpb.setProgressBackgroundTintList(ColorStateList.valueOf(DIV)); }
        LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(-1,dp(10)); wlp.setMargins(0,dp(8),0,dp(2)); wcard.addView(wpb,wlp);
        wcard.setOnClickListener(v->go(16));
        // smart assistant — restored entry point on the dashboard
        chatRow("دستیار هوشمند","ساخت برنامه، وظیفه و یادآوری از روی متن شما — آفلاین","✦",v->go(15));
        // today's plan + tasks
        sectionLabel("برنامه امروز");
        Cursor p=db.rawQuery("SELECT title,start_time,end_time,is_done FROM daily_plan WHERE date=? ORDER BY start_time",new String[]{today()});
        boolean anyPlan=false; while(p.moveToNext()){ anyPlan=true; LinearLayout prow=chatRow(p.getString(0),"برنامه روزانه",(p.getString(1)+"–"+p.getString(2))+(p.getInt(3)==1?"  ✓":""),v->go(3)); applyDoneToChatRow(prow,p.getInt(3)==1); } p.close();
        Cursor t2=db.rawQuery("SELECT id,title,priority,is_done,deadline FROM tasks WHERE deadline=? ORDER BY is_done",new String[]{today()});
        while(t2.moveToNext()){ anyPlan=true; int dn=t2.getInt(3); taskRow(t2.getLong(0),t2.getString(1),"وظیفه • "+t2.getString(2),dn==1?"انجام شد ✓":"",t2.getString(4),dn,v->go(1),()->showDashboard()); } t2.close();
        if(!anyPlan) chatRow("برنامه‌ای برای امروز ثبت نشده","با دکمه + یک وظیفه یا برنامه اضافه کنید","",null);
        // active projects
        sectionLabel("پروژه‌های فعال");
        Cursor c=db.rawQuery("SELECT id,title FROM projects WHERE status='Active'",null); boolean any=false;
        while(c.moveToNext()){ any=true; long pid=c.getLong(0); int tt=count("SELECT COUNT(*) FROM tasks WHERE project_id=?",new String[]{""+pid}); int dd=count("SELECT COUNT(*) FROM tasks WHERE project_id=? AND is_done=1",new String[]{""+pid}); chatRow(c.getString(1),"پروژه • "+dd+" از "+tt+" وظیفه",(tt==0?0:dd*100/tt)+"٪",v->go(2)); } c.close();
        if(!any) tv("پروژه فعالی نیست.",13,SUB,false);
        // upcoming
        sectionLabel("پیش رو");
        Cursor e=db.rawQuery("SELECT title,date,time FROM events WHERE date>=? ORDER BY date,time LIMIT 3",new String[]{today()}); boolean anyE=false;
        while(e.moveToNext()){ anyE=true; chatRow(e.getString(0),"رویداد",Jalali.formatGregorian(e.getString(1))+" "+e.getString(2),v->go(4)); } e.close();
        Cursor r=db.rawQuery("SELECT title,trigger_text FROM reminders WHERE is_active=1 ORDER BY trigger_millis LIMIT 3",null);
        while(r.moveToNext()){ anyE=true; chatRow(r.getString(0),"یادآوری",r.getString(1),v->go(9)); } r.close();
        if(!anyE) tv("رویداد یا یادآوری نزدیکی نیست.",13,SUB,false);
    }

    // ===== v1.5: task status box (done=blue check / pending=? / overdue=red X) =====
    TextView statusBox(boolean done,String deadline,View.OnClickListener toggle){
        TextView b=new TextView(this); b.setGravity(Gravity.CENTER); b.setTextSize(15); b.setTypeface(Typeface.DEFAULT_BOLD);
        boolean over=!done&&deadline!=null&&!deadline.isEmpty()&&deadline.compareTo(today())<0;
        GradientDrawable g;
        if(done){ b.setText("✓"); b.setTextColor(Color.WHITE); g=rounded(BLUE,7); }
        else if(over){ b.setText("✕"); b.setTextColor(RED); g=rounded(SURF2,7); g.setStroke(dp(2),RED); }
        else { b.setText("؟"); b.setTextColor(SUB); g=rounded(SURF2,7); g.setStroke(dp(2),DIV); }
        b.setBackground(g);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(36),dp(36)); lp.setMargins(0,0,dp(10),0); b.setLayoutParams(lp);
        if(toggle!=null) b.setOnClickListener(toggle);
        return b;
    }
    // ===== v1.7: shared "done" styling — readable strikethrough + diagonal hatch =====
    static android.graphics.drawable.Drawable hatchCache=null; static int hatchCacheKey=0;
    /** Layered background: rounded CARD base + a tiling diagonal-hatch line (low alpha). */
    android.graphics.drawable.Drawable hatchBg(){
        int key=CARD*31+SUB;
        if(hatchCache!=null&&hatchCacheKey==key) return hatchCache;
        Bitmap bmp=Bitmap.createBitmap(14,14,Bitmap.Config.ARGB_8888);
        Canvas cv=new Canvas(bmp); Paint p=new Paint(); p.setColor(SUB); p.setAlpha(64); p.setStrokeWidth(dp(1)+1);
        cv.drawLine(-4,14,14,-4,p); cv.drawLine(0,18,18,0,p); // two segments so the tile wraps seamlessly
        BitmapDrawable bd=new BitmapDrawable(getResources(),bmp); bd.setTileModeXY(Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
        android.graphics.drawable.LayerDrawable ld=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{rounded(CARD,16),bd});
        hatchCache=ld; hatchCacheKey=key; return ld;
    }
    /** Applies (done) or clears the done look: title gets a readable strikethrough + muted
        color, and the row background becomes the diagonal hatch. Text stays fully readable. */
    void doneStyle(TextView title,View row,boolean done){
        if(title!=null){
            if(done){ title.setPaintFlags(title.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG); title.setTextColor(SUB); }
            else { title.setPaintFlags(title.getPaintFlags()&~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG); title.setTextColor(INK); }
        }
        if(row!=null&&done) row.setBackground(hatchBg());
    }
    /** Finds the title TextView inside a chatRow wrap and applies doneStyle to it + the wrap. */
    void applyDoneToChatRow(LinearLayout wrap,boolean done){
        try{
            LinearLayout row=(LinearLayout)wrap.getChildAt(0);
            LinearLayout mid=(LinearLayout)row.getChildAt(1);
            TextView tt=(TextView)mid.getChildAt(0);
            doneStyle(tt,wrap,done);
        }catch(Exception e){}
    }
    /** Chat-style task row WITH a tappable status box at its side. Box toggles done; row click = rowClick.
        v2.0: when the owning screen is in bulk-select mode (selMode == rowSelContext), the status box
        is replaced by a selection circle, a tap toggles selection (never done), and a long-press in
        normal mode enters selection mode with this row selected. */
    LinearLayout taskRow(long taskId,String title,String subtitle,String trailing,String deadline,int done,View.OnClickListener rowClick,Runnable afterToggle){
        final boolean selecting=selMode!=SEL_NONE&&selMode==rowSelContext;
        final boolean selected=selecting&&selTaskIds.contains(taskId);
        LinearLayout wrap=new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL); wrap.setBackground(rounded(CARD,16));
        LinearLayout.LayoutParams wlp=new LinearLayout.LayoutParams(-1,-2); wlp.setMargins(0,dp(3),0,dp(3)); wrap.setLayoutParams(wlp); wrap.setElevation(dp(2));
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(12),dp(10),dp(12),dp(10));
        if(selecting) row.addView(selCircle(selected));
        else row.addView(statusBox(done==1,deadline,v->{ ContentValues cv=new ContentValues(); cv.put("is_done",done==1?0:1); db.update("tasks",cv,"id=?",new String[]{""+taskId}); if(afterToggle!=null) afterToggle.run(); }));
        LinearLayout mid=new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL);
        TextView tt=new TextView(this); tt.setText(title); tt.setTextSize(16); tt.setTextColor(done==1?SUB:INK); tt.setTypeface(Typeface.DEFAULT_BOLD); tt.setMaxLines(1); tt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        doneStyle(tt,wrap,done==1);
        mid.addView(tt);
        if(subtitle!=null&&!subtitle.isEmpty()){ TextView st=new TextView(this); st.setText(subtitle); st.setTextSize(13); st.setTextColor(SUB); st.setMaxLines(2); st.setEllipsize(android.text.TextUtils.TruncateAt.END); mid.addView(st); }
        row.addView(mid,new LinearLayout.LayoutParams(0,-2,1));
        if(trailing!=null&&!trailing.isEmpty()){ TextView tr=new TextView(this); tr.setText(trailing); tr.setTextSize(12); tr.setTextColor(SUB); row.addView(tr); }
        wrap.addView(row);
        if(selected) wrap.setBackground(rounded(accentTint(0.20f),16));
        if(selecting){
            // Selection mode: any tap (row or the circle area) toggles selection only.
            wrap.setOnClickListener(v->{ toggleSelTask(taskId); if(afterToggle!=null) afterToggle.run(); });
            wrap.setOnLongClickListener(v->{ toggleSelTask(taskId); if(afterToggle!=null) afterToggle.run(); return true; });
        } else {
            if(rowClick!=null) wrap.setOnClickListener(rowClick);
            if(rowSelContext==SEL_TASKS||rowSelContext==SEL_AGENDA){
                wrap.setOnLongClickListener(v->{ selMode=rowSelContext; selPlanIds.clear(); selTaskIds.clear(); selTaskIds.add(taskId); if(afterToggle!=null) afterToggle.run(); return true; });
            }
        }
        content.addView(wrap); return wrap;
    }

    // ===== v2.0: BULK MULTI-SELECT (Daily plan / Tasks / Calendar agenda) =====
    void exitSelection(){ selMode=SEL_NONE; selPlanIds.clear(); selTaskIds.clear(); }
    void toggleSelTask(long id){ if(selTaskIds.contains(id)) selTaskIds.remove(id); else selTaskIds.add(id); }
    void toggleSelPlan(long id){ if(selPlanIds.contains(id)) selPlanIds.remove(id); else selPlanIds.add(id); }
    int selCount(int mode){ if(mode==SEL_TASKS) return selTaskIds.size(); if(mode==SEL_AGENDA) return selPlanIds.size()+selTaskIds.size(); return selPlanIds.size(); }
    /** Selection checkbox shown at the start of a row in selection mode:
        filled accent circle with ✓ when selected, hollow outline circle otherwise. */
    TextView selCircle(boolean selected){
        TextView b=new TextView(this); b.setGravity(Gravity.CENTER); b.setTextSize(15); b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g=new GradientDrawable(); g.setShape(GradientDrawable.OVAL);
        if(selected){ b.setText("✓"); b.setTextColor(Color.WHITE); g.setColor(BLUE); }
        else { b.setText(""); g.setColor(Color.TRANSPARENT); g.setStroke(dp(2),SUB); }
        b.setBackground(g);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(36),dp(36)); lp.setMargins(0,0,dp(10),0); b.setLayoutParams(lp);
        return b;
    }
    /** Top bar shown while a screen is in bulk-select mode: count + select-all + delete + exit. */
    void selectionBar(int mode,Runnable refresh){
        int n=selCount(mode);
        LinearLayout bar=new LinearLayout(this); bar.setOrientation(LinearLayout.HORIZONTAL); bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(rounded(accentTint(0.16f),16)); bar.setElevation(dp(2)); bar.setPadding(dp(12),dp(6),dp(12),dp(6));
        LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,-2); blp.setMargins(0,dp(2),0,dp(8)); bar.setLayoutParams(blp);
        TextView cnt=new TextView(this); cnt.setText(n+" مورد انتخاب شده"); cnt.setTextSize(15); cnt.setTextColor(INK); cnt.setTypeface(Typeface.DEFAULT_BOLD);
        bar.addView(cnt,new LinearLayout.LayoutParams(0,-2,1));
        Button all=new Button(this); all.setText("انتخاب همه"); all.setAllCaps(false); all.setTextSize(13);
        all.setOnClickListener(v->{ selectAllListed(mode); refresh.run(); });
        bar.addView(all);
        Button del=new Button(this); del.setText("حذف 🗑"); del.setAllCaps(false); del.setTextSize(13); del.setEnabled(n>0);
        if(n>0) del.setTextColor(RED);
        del.setOnClickListener(v->confirmBulkDelete(mode,refresh));
        bar.addView(del);
        Button cancel=new Button(this); cancel.setText("لغو"); cancel.setAllCaps(false); cancel.setTextSize(13);
        cancel.setOnClickListener(v->{ exitSelection(); refresh.run(); });
        bar.addView(cancel);
        content.addView(bar);
    }
    /** «انتخاب همه» = every row currently listed on the owning screen:
        Daily -> the viewed day (dailyFocus) or all listed days; Tasks -> the active filter;
        Agenda -> the selected calendar day's tasks + plan blocks. */
    void selectAllListed(int mode){
        try{
            if(mode==SEL_DAILY){
                Cursor c= dailyFocus!=null? db.rawQuery("SELECT id FROM daily_plan WHERE date=?",new String[]{dailyFocus}) : db.rawQuery("SELECT id FROM daily_plan",null);
                while(c.moveToNext()) selPlanIds.add(c.getLong(0)); c.close();
            } else if(mode==SEL_TASKS){
                String q="SELECT id FROM tasks"; String[] a=null;
                if(taskFilter.equals("Today")){ q="SELECT id FROM tasks WHERE deadline=?"; a=new String[]{today()}; }
                if(taskFilter.equals("Overdue")){ q="SELECT id FROM tasks WHERE deadline<? AND is_done=0"; a=new String[]{today()}; }
                Cursor c=db.rawQuery(q,a); while(c.moveToNext()) selTaskIds.add(c.getLong(0)); c.close();
            } else if(mode==SEL_AGENDA){
                Cursor c=db.rawQuery("SELECT id FROM daily_plan WHERE date=?",new String[]{calSel});
                while(c.moveToNext()) selPlanIds.add(c.getLong(0)); c.close();
                Cursor c2=db.rawQuery("SELECT id FROM tasks WHERE deadline=?",new String[]{calSel});
                while(c2.moveToNext()) selTaskIds.add(c2.getLong(0)); c2.close();
            }
        }catch(Exception e){}
    }
    void confirmBulkDelete(int mode,Runnable refresh){
        int n=selCount(mode); if(n==0) return;
        new AlertDialog.Builder(this).setTitle("حذف گروهی").setMessage(n+" مورد حذف شود؟ این کار برگشت‌پذیر نیست.")
            .setPositiveButton("حذف",(d,w)->{ doBulkDelete(); if(refresh!=null) refresh.run(); })
            .setNegativeButton("لغو",null).show();
    }
    /** Deletes the selected rows. Plan blocks also lose their pending 15-minutes-before
        reminder (cancelled + deactivated, same matching as move-to-tomorrow). Tasks are
        deleted on their own — plan blocks created from them are independent copies and
        are NOT touched (see CHANGELOG.md). Selection mode is exited afterwards. */
    void doBulkDelete(){
        int n=0;
        for(Long pid: new ArrayList<>(selPlanIds)){
            Cursor c=db.rawQuery("SELECT date,start_time,title FROM daily_plan WHERE id=?",new String[]{""+pid});
            if(c.moveToFirst()){ cancelBlockReminder(c.getString(0),c.getString(1),c.getString(2)); db.delete("daily_plan","id=?",new String[]{""+pid}); n++; }
            c.close();
        }
        for(Long tid: new ArrayList<>(selTaskIds)){ db.delete("tasks","id=?",new String[]{""+tid}); n++; }
        exitSelection();
        Toast.makeText(this,n+" مورد حذف شد",Toast.LENGTH_LONG).show();
    }
    /** Cancels + deactivates the pending reminder of one daily-plan block, matched by
        title + exact trigger millis (start − 15 min on the block's date). */
    void cancelBlockReminder(String date,String start,String title){
        try{ String[] dp2=date.split("-"); String[] tp=start.split(":");
            Calendar cal=Calendar.getInstance(); cal.set(Integer.parseInt(dp2[0]),Integer.parseInt(dp2[1])-1,Integer.parseInt(dp2[2]),Integer.parseInt(tp[0]),Integer.parseInt(tp[1]),0);
            long remTrig=cal.getTimeInMillis()-15L*60*1000;
            Cursor r=db.rawQuery("SELECT id FROM reminders WHERE is_active=1 AND title=? AND trigger_millis=?",new String[]{title,""+remTrig});
            while(r.moveToNext()){ long rid=r.getLong(0); ReminderReceiver.cancel(this,rid); ContentValues dc=new ContentValues(); dc.put("is_active",0); db.update("reminders",dc,"id=?",new String[]{""+rid}); }
            r.close();
        }catch(Exception ex){}
    }

    // ===== dialog helpers (unchanged logic) =====
    EditText field(LinearLayout l,String hint,String val){ EditText e=new EditText(this); e.setHint(hint); if(val!=null) e.setText(val); e.setTextSize(15); e.setTextColor(INK); e.setHintTextColor(SUB); e.setBackground(inputBg()); e.setPadding(dp(14),dp(11),dp(14),dp(11)); LinearLayout.LayoutParams flp=new LinearLayout.LayoutParams(-1,-2); flp.setMargins(0,dp(5),0,dp(5)); e.setLayoutParams(flp); l.addView(e); return e; }
    void confirmDelete(String table,long id,Runnable after){ new AlertDialog.Builder(this).setTitle("حذف").setMessage("حذف شود؟").setPositiveButton("بله",(d,w)->{db.delete(table,"id=?",new String[]{""+id}); after.run();}).setNegativeButton("خیر",null).show(); }

    // Date/time entry: keyboard remains available; adjacent calendar/clock buttons open pickers.
    String dateForDisplay(String stored){
        if(stored==null||stored.trim().isEmpty()) return today();
        try{ if(stored.matches("\\d{4}-\\d{2}-\\d{2}.*")) return Jalali.formatGregorian(stored.substring(0,10)); }catch(Exception ignored){}
        return stored;
    }
    String dateForStorage(String entered){
        String v=normDigitsStrict(entered.trim());
        try{
            if(v.matches("\\d{4}/\\d{1,2}/\\d{1,2}")){ String[] a=v.split("/"); return Jalali.gregorianOf(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2])); }
            if(v.matches("\\d{4}-\\d{1,2}-\\d{1,2}")){ String[] a=v.split("-"); int y=Integer.parseInt(a[0]),m=Integer.parseInt(a[1]),d=Integer.parseInt(a[2]); if(y>=1300&&y<=1500) return Jalali.gregorianOf(y,m,d); return String.format(Locale.US,"%04d-%02d-%02d",y,m,d); }
        }catch(Exception ex){ throw new IllegalArgumentException("تاریخ معتبر نیست. از قالب سال/ماه/روز استفاده کنید."); }
        throw new IllegalArgumentException("تاریخ معتبر نیست. از قالب سال/ماه/روز استفاده کنید.");
    }
    void addDatePickerRow(LinearLayout parent,String label,EditText edit){
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        if(edit.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup)edit.getParent()).removeView(edit);
        row.addView(edit,new LinearLayout.LayoutParams(0,-2,1));
        TextView pick=new TextView(this); pick.setText("▦"); pick.setTextSize(23); pick.setTextColor(BLUE); pick.setGravity(Gravity.CENTER); pick.setContentDescription("انتخاب تاریخ"); pick.setPadding(dp(12),dp(8),dp(12),dp(8));
        pick.setOnClickListener(v->showJalaliDatePicker(edit)); row.addView(pick,new LinearLayout.LayoutParams(dp(52),-2)); parent.addView(row);
    }
    String persianDigits(String value){ return value.replace('0','۰').replace('1','۱').replace('2','۲').replace('3','۳').replace('4','۴').replace('5','۵').replace('6','۶').replace('7','۷').replace('8','۸').replace('9','۹'); }
    void showJalaliDatePicker(EditText target){
        int[] now=Jalali.fromGregorian(today()); int y=now[0],m=now[1],d=now[2];
        try{ String v=normDigitsStrict(target.getText().toString()); String[] a=v.replace('-','/').split("/"); if(a.length==3){y=Integer.parseInt(a[0]);m=Integer.parseInt(a[1]);d=Integer.parseInt(a[2]);} }catch(Exception ignored){}
        LinearLayout box=new LinearLayout(this); box.setGravity(Gravity.CENTER); box.setOrientation(LinearLayout.HORIZONTAL);
        NumberPicker py=new NumberPicker(this), pm=new NumberPicker(this), pd=new NumberPicker(this);
        py.setMinValue(1300); py.setMaxValue(1500); py.setValue(Math.max(1300,Math.min(1500,y)));
        pm.setMinValue(1); pm.setMaxValue(12); pm.setDisplayedValues(JMONTHS); pm.setValue(Math.max(1,Math.min(12,m)));
        pd.setMinValue(1); pd.setMaxValue(Jalali.daysInJalaliMonth(py.getValue(),pm.getValue())); pd.setValue(Math.max(1,Math.min(pd.getMaxValue(),d)));
        String[] yearLabels=new String[201]; for(int yi=1300;yi<=1500;yi++) yearLabels[yi-1300]=persianDigits(String.valueOf(yi)); py.setDisplayedValues(yearLabels);
        String[] dayLabels=new String[31]; for(int di=1;di<=31;di++) dayLabels[di-1]=persianDigits(String.valueOf(di)); pd.setDisplayedValues(dayLabels);
        android.widget.NumberPicker.OnValueChangeListener update=(picker,oldVal,newVal)->{ int max=Jalali.daysInJalaliMonth(py.getValue(),pm.getValue()); pd.setDisplayedValues(null); pd.setMaxValue(max); String[] labels=new String[max]; for(int di=1;di<=max;di++) labels[di-1]=persianDigits(String.valueOf(di)); pd.setDisplayedValues(labels); if(pd.getValue()>max) pd.setValue(max); };
        py.setOnValueChangedListener(update); pm.setOnValueChangedListener(update);
        box.addView(pd); box.addView(pm); box.addView(py);
        new AlertDialog.Builder(this).setTitle("انتخاب تاریخ شمسی").setView(box).setPositiveButton("انتخاب",(di,w)->target.setText(persianDigits(String.format(Locale.US,"%04d/%02d/%02d",py.getValue(),pm.getValue(),pd.getValue())))).setNegativeButton("لغو",null).show();
    }
    void addTimePickerRow(LinearLayout parent,EditText edit){
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        if(edit.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup)edit.getParent()).removeView(edit);
        row.addView(edit,new LinearLayout.LayoutParams(0,-2,1)); if(edit.getText()!=null&&edit.getText().length()>0) edit.setText(persianDigits(edit.getText().toString())); TextView pick=new TextView(this); pick.setText("◷"); pick.setTextSize(24); pick.setTextColor(BLUE); pick.setGravity(Gravity.CENTER); pick.setPadding(dp(12),dp(8),dp(12),dp(8));
        pick.setOnClickListener(v->{ int h=8,m=0; try{String[] a=normDigitsStrict(edit.getText().toString()).split(":"); h=Integer.parseInt(a[0]);m=Integer.parseInt(a[1]);}catch(Exception ignored){} new TimePickerDialog(this,(view,hh,mm)->edit.setText(persianDigits(String.format(Locale.US,"%02d:%02d",hh,mm))),h,m,true).show(); }); row.addView(pick,new LinearLayout.LayoutParams(dp(52),-2)); parent.addView(row);
    }
    // ===== TASKS =====
    void showTasks(){ currentSection=1; updateNav(tabFor(currentSection)); setFab(true); clear();
        rowSelContext=SEL_TASKS;
        if(selMode==SEL_TASKS) selectionBar(SEL_TASKS,()->showTasks());
        LinearLayout chips=new LinearLayout(this); chips.setOrientation(LinearLayout.HORIZONTAL); chips.setPadding(0,dp(2),0,dp(8));
        chips.addView(chip("همه",taskFilter.equals("All"),v->{taskFilter="All";showTasks();}));
        TextView sp1=new TextView(this); sp1.setText(" "); chips.addView(sp1);
        chips.addView(chip("امروز",taskFilter.equals("Today"),v->{taskFilter="Today";showTasks();}));
        TextView sp2=new TextView(this); sp2.setText(" "); chips.addView(sp2);
        chips.addView(chip("عقب‌افتاده",taskFilter.equals("Overdue"),v->{taskFilter="Overdue";showTasks();}));
        content.addView(chips);
        quickAddRow("وظیفه جدید… (سررسید: امروز)",s->{ ContentValues cv=new ContentValues(); cv.put("title",s); cv.put("description",""); cv.put("deadline",today()); cv.put("priority","Medium"); cv.put("project_id",0); cv.put("is_done",0); cv.put("created_at",today()); db.insert("tasks",null,cv); showTasks(); });
        String q="SELECT * FROM tasks ORDER BY deadline"; String[] a=null;
        if(taskFilter.equals("Today")){q="SELECT * FROM tasks WHERE deadline=? ORDER BY deadline"; a=new String[]{today()};}
        if(taskFilter.equals("Overdue")){q="SELECT * FROM tasks WHERE deadline<? AND is_done=0 ORDER BY deadline"; a=new String[]{today()};}
        Cursor c=db.rawQuery(q,a); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String t=c.getString(1),desc=c.getString(2),dl=c.getString(3),pr=c.getString(5); int dn=c.getInt(6); long pid=c.getLong(7);
            String sub=pr+((desc!=null&&!desc.isEmpty())?" • "+desc:"")+((pid>0)?" • پروژه #"+pid:"");
            taskRow(id,t,sub,dl==null?"":Jalali.formatGregorian(dl),dl,dn,v-> new AlertDialog.Builder(this).setTitle(t).setItems(new String[]{"ویرایش","حذف"},(d,w)->{ if(w==0) editTask(id,t,desc,dl,pr,dn,pid); else confirmDelete("tasks",id,()->showTasks()); }).show(),()->showTasks());
        } c.close(); if(!any) emptyState("✓","وظیفه‌ای در این فهرست نیست — با دکمه + وظیفه جدید بسازید");
    }
    void editTask(long id,String title,String desc,String dl,String pr,int dn,long pid){ editTask(id,title,desc,dl,pr,dn,pid,()->showTasks()); }
    void editTask(long id,String title,String desc,String dl,String pr,int dn,long pid,Runnable after){
        LinearLayout l=dialogForm();
        EditText et=field(l,"عنوان",title); EditText ed=field(l,"توضیحات",desc); EditText edl=field(l,"سررسید (شمسی: سال/ماه/روز)",dateForDisplay(dl==null?today():dl)); addDatePickerRow(l,"سررسید",edl); EditText ep=field(l,"اولویت Critical/High/Medium/Low",pr); EditText epid=field(l,"شناسه پروژه (0=بدون پروژه)",""+pid);
        new AlertDialog.Builder(this).setTitle("وظیفه").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("title",et.getText().toString()); cv.put("description",ed.getText().toString()); cv.put("deadline",dateForStorage(edl.getText().toString())); cv.put("priority",ep.getText().toString()); try{cv.put("project_id",Long.parseLong(normDigitsStrict(epid.getText().toString())));}catch(Exception e){cv.put("project_id",0);} if(id==0){cv.put("is_done",0); cv.put("created_at",today()); db.insert("tasks",null,cv);} else db.update("tasks",cv,"id=?",new String[]{""+id}); after.run(); }).setNegativeButton("لغو",null).show();
    }
    // ===== PROJECTS =====
    void showProjects(){ currentSection=2; updateNav(tabFor(currentSection)); setFab(true); clear();
        quickAddRow("پروژه جدید…",s->{ ContentValues cv=new ContentValues(); cv.put("title",s); cv.put("description",""); cv.put("status","Active"); cv.put("created_at",today()); db.insert("projects",null,cv); showProjects(); });
        Cursor c=db.rawQuery("SELECT * FROM projects ORDER BY id DESC",null); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String t=c.getString(1),desc=c.getString(2),st=c.getString(3); int tot=count("SELECT COUNT(*) FROM tasks WHERE project_id=?",new String[]{""+id}); int dn=count("SELECT COUNT(*) FROM tasks WHERE project_id=? AND is_done=1",new String[]{""+id}); int prog=tot==0?0:dn*100/tot;
            chatRow(t,st+" • "+dn+" از "+tot+" وظیفه • شناسه "+id,prog+"٪",v-> new AlertDialog.Builder(this).setTitle(t).setItems(new String[]{"ویرایش","حذف"},(d,w)->{ if(w==0) editProject(id,t,desc,st); else confirmDelete("projects",id,()->showProjects()); }).show());
        } c.close(); if(!any) emptyState("◆","پروژه‌ای ثبت نشده است — با دکمه + پروژه جدید بسازید");
    }
    void editProject(long id,String title,String desc,String st){ LinearLayout l=dialogForm(); EditText et=field(l,"عنوان",title); EditText ed=field(l,"توضیحات",desc); EditText es=field(l,"وضعیت Planning/Active/On Hold/Completed/Archived",st);
        new AlertDialog.Builder(this).setTitle("پروژه").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("title",et.getText().toString()); cv.put("description",ed.getText().toString()); cv.put("status",es.getText().toString()); if(id==0){cv.put("created_at",today()); db.insert("projects",null,cv);} else db.update("projects",cv,"id=?",new String[]{""+id}); showProjects(); }).setNegativeButton("لغو",null).show(); }
    // ===== DAILY PLAN =====
    void showDaily(){ currentSection=3; updateNav(tabFor(currentSection)); setFab(true); clear();
        if(selMode==SEL_DAILY) selectionBar(SEL_DAILY,()->showDaily());
        if(dailyFocus!=null){ LinearLayout fc=card(); cardTv(fc,"نمایش برنامه روز "+weekdayNameOf(dailyFocus)+" "+Jalali.formatGregorian(dailyFocus),14,INK,true); styledBtn("نمایش همه روزها",false,v->{ dailyFocus=null; showDaily(); }); }
        quickAddRow("برنامه جدید…",s->{ ContentValues cv=new ContentValues(); cv.put("date",dailyFocus!=null?dailyFocus:today()); cv.put("start_time","08:00"); cv.put("end_time","09:00"); cv.put("title",s); cv.put("is_done",0); db.insert("daily_plan",null,cv); showDaily(); });
        Cursor c= dailyFocus!=null? db.rawQuery("SELECT * FROM daily_plan WHERE date=? ORDER BY start_time",new String[]{dailyFocus}) : db.rawQuery("SELECT * FROM daily_plan ORDER BY date,start_time",null); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String date=c.getString(1),s=c.getString(2),e=c.getString(3),t=c.getString(4); int dn=c.getInt(5);
            LinearLayout drow=chatRow((dn==1?"✓ ":"")+t,Jalali.formatGregorian(date)+" • "+s+" تا "+e,dn==1?"انجام شد":"",v-> new AlertDialog.Builder(this).setTitle(t).setItems(new String[]{"ویرایش","حذف","تغییر وضعیت"},(d,w)->{ if(w==0) editDaily(id,date,s,e,t); else if(w==1) confirmDelete("daily_plan",id,()->showDaily()); else {ContentValues cv=new ContentValues(); cv.put("is_done",dn==1?0:1); db.update("daily_plan",cv,"id=?",new String[]{""+id}); showDaily();} }).show());
            applyDoneToChatRow(drow,dn==1);
            // v2.0: bulk-select wiring for plan rows (long-press enters, tap toggles).
            final long fid2=id;
            if(selMode==SEL_DAILY){
                boolean sel=selPlanIds.contains(fid2);
                try{ LinearLayout srow=(LinearLayout)drow.getChildAt(0); srow.addView(selCircle(sel),0); }catch(Exception ex){}
                if(sel) drow.setBackground(rounded(accentTint(0.20f),16));
                drow.setOnClickListener(v->{ toggleSelPlan(fid2); showDaily(); });
                drow.setOnLongClickListener(v->{ toggleSelPlan(fid2); showDaily(); return true; });
            } else {
                drow.setOnLongClickListener(v->{ selMode=SEL_DAILY; selPlanIds.clear(); selTaskIds.clear(); selPlanIds.add(fid2); showDaily(); return true; });
            }
            // v1.7: past-due, not-done blocks get a quick «move to tomorrow» button.
            if(selMode!=SEL_DAILY&&dn==0&&date.compareTo(today())<0){ final long fid=id;
                TextView mv=new TextView(this); mv.setText("⏭ انتقال به فردا"); mv.setTextSize(13); mv.setTextColor(BLUE_DARK); mv.setPadding(dp(14),dp(2),dp(14),dp(8));
                mv.setOnClickListener(v->movePlanToTomorrow(fid,()->showDaily()));
                content.addView(mv);
            }
        } c.close(); if(!any) emptyState("☰","برنامه‌ای ثبت نشده است — با دکمه + برنامه جدید بسازید"); }
    void editDaily(long id,String date,String s,String e,String t){ LinearLayout l=dialogForm(); EditText ed=field(l,"تاریخ شمسی سال/ماه/روز",dateForDisplay(date)); addDatePickerRow(l,"تاریخ",ed); EditText es=field(l,"شروع HH:mm",s); addTimePickerRow(l,es); EditText ee=field(l,"پایان HH:mm",e); addTimePickerRow(l,ee); EditText et=field(l,"عنوان",t);
        AlertDialog.Builder eb=new AlertDialog.Builder(this).setTitle("برنامه روزانه").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("date",dateForStorage(ed.getText().toString())); cv.put("start_time",normDigitsStrict(es.getText().toString())); cv.put("end_time",normDigitsStrict(ee.getText().toString())); cv.put("title",et.getText().toString()); if(id==0) db.insert("daily_plan",null,cv); else db.update("daily_plan",cv,"id=?",new String[]{""+id}); showDaily(); }).setNegativeButton("لغو",null);
        if(id>0) eb.setNeutralButton("انتقال به فردا",(d,w)->movePlanToTomorrow(id,()->showDaily()));
        eb.show(); }
    /** v1.7: moves a daily-plan block to the next day at the same times: deletes the row,
        deactivates + cancels its pending reminder (the one 15 min before its start, matched
        by title+trigger), inserts an undone copy for tomorrow and schedules a fresh reminder. */
    void movePlanToTomorrow(long planId,Runnable after){
        Cursor c=db.rawQuery("SELECT date,start_time,end_time,title,task_id,category FROM daily_plan WHERE id=?",new String[]{""+planId});
        if(!c.moveToFirst()){ c.close(); return; }
        String date=c.getString(0), s=c.getString(1), e=c.getString(2), t=c.getString(3);
        long tid=0; String cat=""; try{ tid=c.getLong(4); }catch(Exception ex){} try{ cat=c.getString(5); if(cat==null) cat=""; }catch(Exception ex){}
        c.close();
        cancelBlockReminder(date,s,t);
        db.delete("daily_plan","id=?",new String[]{""+planId});
        String nd=addDays(date,1);
        ContentValues cv=new ContentValues(); cv.put("date",nd); cv.put("start_time",s); cv.put("end_time",e); cv.put("title",t); cv.put("is_done",0); cv.put("task_id",tid); cv.put("category",cat);
        db.insert("daily_plan",null,cv);
        createBlockReminder(nd,s,t);
        Toast.makeText(this,"«"+t+"» به فردا ("+Jalali.formatGregorian(nd)+") منتقل شد",Toast.LENGTH_LONG).show();
        if(after!=null) after.run();
    }
    /** Creates + schedules the standard 15-minutes-before reminder for one daily-plan block. */
    void createBlockReminder(String date,String start,String title){
        try{ String[] dp2=date.split("-"); String[] tp=start.split(":"); Calendar cal=Calendar.getInstance(); cal.set(Integer.parseInt(dp2[0]),Integer.parseInt(dp2[1])-1,Integer.parseInt(dp2[2]),Integer.parseInt(tp[0]),Integer.parseInt(tp[1]),0); long when=cal.getTimeInMillis()-15L*60*1000;
            ContentValues rv=new ContentValues(); rv.put("title",title); rv.put("trigger_millis",when); Calendar rc=Calendar.getInstance(); rc.setTimeInMillis(when);
            rv.put("trigger_text",String.format("%04d-%02d-%02d %02d:%02d",rc.get(Calendar.YEAR),rc.get(Calendar.MONTH)+1,rc.get(Calendar.DAY_OF_MONTH),rc.get(Calendar.HOUR_OF_DAY),rc.get(Calendar.MINUTE))); rv.put("is_active",1); rv.put("mode","notif"); rv.put("kind","normal");
            long rid=db.insert("reminders",null,rv); ReminderReceiver.schedule(this,rid,title,when);
        }catch(Exception e){}
    }
    // ===== EVENTS =====
    void showEvents(){ currentSection=4; updateNav(tabFor(currentSection)); setFab(true); clear();
        quickAddRow("رویداد جدید برای امروز…",s->{ ContentValues cv=new ContentValues(); cv.put("title",s); cv.put("description",""); cv.put("date",today()); cv.put("time","10:00"); db.insert("events",null,cv); showEvents(); });
        Cursor c=db.rawQuery("SELECT * FROM events ORDER BY date,time",null); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String t=c.getString(1),desc=c.getString(2),date=c.getString(3),time=c.getString(4);
            String evRing=""; try{ evRing=c.getString(5); }catch(Exception e){}
            final String fRing=evRing;
            chatRow(t,(desc==null?"":desc),Jalali.formatGregorian(date)+" "+time,v-> new AlertDialog.Builder(this).setTitle(t).setItems(new String[]{"ویرایش","حذف"},(d,w)->{ if(w==0) editEvent(id,t,desc,date,time,fRing,()->showEvents()); else confirmDelete("events",id,()->showEvents()); }).show());
        } c.close(); if(!any) emptyState("◉","رویدادی ثبت نشده است — با دکمه + رویداد جدید بسازید"); }
    void editEvent(long id,String t,String desc,String date,String time){ editEvent(id,t,desc,date,time,()->showEvents()); }
    void editEvent(long id,String t,String desc,String date,String time,Runnable after){ editEvent(id,t,desc,date,time,"",after); }
    void editEvent(long id,String t,String desc,String date,String time,String ringUri,Runnable after){ LinearLayout l=dialogForm(); EditText et=field(l,"عنوان",t); EditText ed=field(l,"توضیحات",desc); EditText eda=field(l,"تاریخ شمسی سال/ماه/روز",dateForDisplay(date)); addDatePickerRow(l,"تاریخ",eda); EditText eti=field(l,"ساعت HH:mm",time); addTimePickerRow(l,eti);
        final String[] ringHolder={ringUri==null?"":ringUri};
        Button ringBtn=new Button(this); ringBtn.setText("صدای زنگ: "+ringName(ringHolder[0])); ringBtn.setAllCaps(false);
        ringBtn.setOnClickListener(v->pickRingtone(ringHolder[0],u->{ ringHolder[0]=u; ringBtn.setText("صدای زنگ: "+ringName(u)); }));
        l.addView(ringBtn);
        new AlertDialog.Builder(this).setTitle("رویداد").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("title",et.getText().toString()); cv.put("description",ed.getText().toString()); cv.put("date",dateForStorage(eda.getText().toString())); cv.put("time",normDigitsStrict(eti.getText().toString())); cv.put("ringtone_uri",ringHolder[0]); if(id==0) db.insert("events",null,cv); else db.update("events",cv,"id=?",new String[]{""+id}); after.run(); }).setNegativeButton("لغو",null).show(); }
    // ===== STUDY =====
    void showStudy(){ currentSection=5; updateNav(tabFor(currentSection)); setFab(true); clear();
        int totalMin=count("SELECT COALESCE(SUM(minutes),0) FROM study_sessions",null);
        int todayMin=count("SELECT COALESCE(SUM(minutes),0) FROM study_sessions WHERE date=?",new String[]{today()});
        LinearLayout hero=card(); cardTv(hero,"مجموع مطالعه: "+totalMin+" دقیقه",16,INK,true); cardTv(hero,"مطالعه امروز: "+todayMin+" دقیقه",13,SUB,false);
        styledBtn("ثبت جلسه مطالعه",true,v->editSession()); styledBtn("افزودن درس",false,v->editSubject(0,null));
        sectionLabel("درس‌ها");
        Cursor c=db.rawQuery("SELECT * FROM subjects ORDER BY name",null); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String name=c.getString(1); int mins=count("SELECT COALESCE(SUM(minutes),0) FROM study_sessions WHERE subject_id=?",new String[]{""+id});
            chatRow(name,"شناسه "+id,mins+" دقیقه",v-> new AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"ثبت جلسه برای این درس","ویرایش درس","حذف درس"},(d,w)->{ if(w==0){ editSessionFor(id,name); } else if(w==1) editSubject(id,name); else confirmDelete("subjects",id,()->showStudy()); }).show());
        } c.close(); if(!any) emptyState("◔","درسی ثبت نشده است — از دکمه «افزودن درس» شروع کنید");
        sectionLabel("جلسه‌های اخیر");
        Cursor s=db.rawQuery("SELECT subject_name,minutes,date FROM study_sessions ORDER BY date DESC LIMIT 20",null);
        while(s.moveToNext()) chatRow(s.getString(0),"جلسه مطالعه",s.getInt(1)+" د • "+Jalali.formatGregorian(s.getString(2)),null); s.close();
    }
    void editSubject(long id,String name){ LinearLayout l=dialogForm(); EditText en=field(l,"نام درس",name);
        new AlertDialog.Builder(this).setTitle("درس").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("name",en.getText().toString()); if(id==0){cv.put("created_at",today()); db.insert("subjects",null,cv);} else db.update("subjects",cv,"id=?",new String[]{""+id}); showStudy(); }).setNegativeButton("لغو",null).show(); }
    void editSessionFor(long sid,String sname){ LinearLayout l=dialogForm(); EditText emin=field(l,"دقیقه","30"); EditText edate=field(l,"تاریخ شمسی سال/ماه/روز",dateForDisplay(today())); addDatePickerRow(l,"تاریخ",edate);
        new AlertDialog.Builder(this).setTitle("جلسه مطالعه — "+sname).setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("subject_id",sid); cv.put("subject_name",sname); try{cv.put("minutes",Integer.parseInt(normDigitsStrict(emin.getText().toString())));}catch(Exception e){cv.put("minutes",0);} cv.put("date",dateForStorage(edate.getText().toString())); db.insert("study_sessions",null,cv); showStudy(); }).setNegativeButton("لغو",null).show(); }
    void editSession(){ LinearLayout l=dialogForm(); EditText eid=field(l,"شناسه درس",""); EditText ename=field(l,"نام درس",""); EditText emin=field(l,"دقیقه","30"); EditText edate=field(l,"تاریخ شمسی سال/ماه/روز",dateForDisplay(today())); addDatePickerRow(l,"تاریخ",edate);
        new AlertDialog.Builder(this).setTitle("جلسه مطالعه").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); try{cv.put("subject_id",Long.parseLong(normDigitsStrict(eid.getText().toString())));}catch(Exception e){cv.put("subject_id",0);} cv.put("subject_name",ename.getText().toString()); try{cv.put("minutes",Integer.parseInt(normDigitsStrict(emin.getText().toString())));}catch(Exception e){cv.put("minutes",0);} cv.put("date",dateForStorage(edate.getText().toString())); db.insert("study_sessions",null,cv); showStudy(); }).setNegativeButton("لغو",null).show(); }
    // ===== NOTES =====
    void showNotes(String query){ currentSection=6; updateNav(tabFor(currentSection)); setFab(true); clear();
        sectionLabel("دفترچه شخصی");
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        EditText search=quickField("جستجو در یادداشت‌ها…"); if(query!=null&&!query.isEmpty()) search.setText(query);
        row.addView(search,new LinearLayout.LayoutParams(0,-2,1));
        TextView go=new TextView(this); go.setText("جستجو"); go.setTextSize(14); go.setTextColor(Color.WHITE); go.setGravity(Gravity.CENTER); go.setBackground(rounded(BLUE,20)); go.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout.LayoutParams glp=new LinearLayout.LayoutParams(-2,-2); glp.setMargins(dp(8),0,0,0); go.setLayoutParams(glp);
        go.setOnClickListener(v->showNotes(search.getText().toString())); row.addView(go); content.addView(row);
        tv("",6,INK,false);
        quickAddRow("یادداشت جدید…",s->{ ContentValues cv=new ContentValues(); cv.put("title",s); cv.put("body",""); cv.put("created_at",today()); db.insert("notes",null,cv); showNotes(""); });
        String q="SELECT * FROM notes ORDER BY id DESC"; String[] a=null; if(query!=null&&!query.isEmpty()){q="SELECT * FROM notes WHERE title LIKE ? OR body LIKE ? ORDER BY id DESC"; a=new String[]{"%"+query+"%","%"+query+"%"};}
        Cursor c=db.rawQuery(q,a); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String t=c.getString(1),body=c.getString(2);
            chatRow(t,body==null?"":body,"",v-> new AlertDialog.Builder(this).setTitle(t).setMessage(body).setPositiveButton("ویرایش",(d,w)->editNote(id,t,body)).setNegativeButton("حذف",(d,w)->confirmDelete("notes",id,()->showNotes(""))).setNeutralButton("بستن",null).show());
        } c.close(); if(!any) emptyState("✎","یادداشتی نیست — با کادر بالا یادداشت جدید بنویسید"); }
    void editNote(long id,String t,String body){ LinearLayout l=dialogForm(); EditText et=field(l,"عنوان",t); EditText eb=field(l,"متن",body);
        new AlertDialog.Builder(this).setTitle("یادداشت").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("title",et.getText().toString()); cv.put("body",eb.getText().toString()); if(id==0){cv.put("created_at",today()); db.insert("notes",null,cv);} else db.update("notes",cv,"id=?",new String[]{""+id}); showNotes(""); }).setNegativeButton("لغو",null).show(); }
    // ===== HABITS =====
    void showHabits(){ currentSection=7; updateNav(tabFor(currentSection)); setFab(true); clear();
        quickAddRow("عادت جدید…",s->{ ContentValues cv=new ContentValues(); cv.put("name",s); cv.put("created_at",today()); db.insert("habits",null,cv); showHabits(); });
        Cursor c=db.rawQuery("SELECT * FROM habits ORDER BY id DESC",null); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String name=c.getString(1); int logs=count("SELECT COUNT(*) FROM habit_logs WHERE habit_id=?",new String[]{""+id}); int todayLog=count("SELECT COUNT(*) FROM habit_logs WHERE habit_id=? AND date=?",new String[]{""+id,today()});
            chatRow(name,"مجموع ثبت‌ها: "+logs,todayLog>0?"امروز ✓":"",v-> new AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"ثبت انجام امروز","ویرایش","حذف"},(d,w)->{ if(w==0){ if(todayLog==0){ ContentValues cv=new ContentValues(); cv.put("habit_id",id); cv.put("date",today()); db.insert("habit_logs",null,cv);} showHabits(); } else if(w==1) editHabit(id,name); else confirmDelete("habits",id,()->showHabits()); }).show());
        } c.close(); if(!any) emptyState("↻","عادتی ثبت نشده است — با دکمه + عادت جدید بسازید"); }
    void editHabit(long id,String name){ LinearLayout l=dialogForm(); EditText en=field(l,"نام عادت",name);
        new AlertDialog.Builder(this).setTitle("عادت").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("name",en.getText().toString()); if(id==0){cv.put("created_at",today()); db.insert("habits",null,cv);} else db.update("habits",cv,"id=?",new String[]{""+id}); showHabits(); }).setNegativeButton("لغو",null).show(); }
    // ===== GOALS =====
    void showGoals(){ currentSection=8; updateNav(tabFor(currentSection)); setFab(true); clear();
        quickAddRow("هدف جدید…",s->{ ContentValues cv=new ContentValues(); cv.put("title",s); cv.put("description",""); cv.put("deadline",today()); cv.put("progress",0); cv.put("status","Active"); db.insert("goals",null,cv); showGoals(); });
        Cursor c=db.rawQuery("SELECT * FROM goals ORDER BY id DESC",null); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String t=c.getString(1),desc=c.getString(2),dl=c.getString(3); int prog=c.getInt(4); String st=c.getString(5);
            chatRow(t,st+((desc!=null&&!desc.isEmpty())?" • "+desc:""),prog+"٪",v-> new AlertDialog.Builder(this).setTitle(t).setItems(new String[]{"ویرایش","حذف"},(d,w)->{ if(w==0) editGoal(id,t,desc,dl,prog,st); else confirmDelete("goals",id,()->showGoals()); }).show());
        } c.close(); if(!any) emptyState("◎","هدفی ثبت نشده است — با دکمه + هدف جدید بسازید"); }
    void editGoal(long id,String t,String desc,String dl,int prog,String st){ LinearLayout l=dialogForm(); EditText et=field(l,"عنوان",t); EditText ed=field(l,"توضیحات",desc); EditText edl=field(l,"مهلت (شمسی: سال/ماه/روز)",dateForDisplay(dl)); addDatePickerRow(l,"مهلت",edl); EditText ep=field(l,"پیشرفت ٪",""+prog); EditText es=field(l,"وضعیت",st);
        new AlertDialog.Builder(this).setTitle("هدف").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("title",et.getText().toString()); cv.put("description",ed.getText().toString()); cv.put("deadline",dateForStorage(edl.getText().toString())); try{cv.put("progress",Integer.parseInt(normDigitsStrict(ep.getText().toString())));}catch(Exception e){cv.put("progress",0);} cv.put("status",es.getText().toString()); if(id==0) db.insert("goals",null,cv); else db.update("goals",cv,"id=?",new String[]{""+id}); showGoals(); }).setNegativeButton("لغو",null).show(); }
    // ===== REMINDERS =====
    void showReminders(){ currentSection=9; updateNav(tabFor(currentSection)); setFab(true); clear();
        Cursor c=db.rawQuery("SELECT * FROM reminders ORDER BY trigger_millis",null); boolean any=false;
        while(c.moveToNext()){ any=true; long id=c.getLong(0); String t=c.getString(1); String tt=c.getString(3);
            String md="notif"; try{ md=c.getString(6); }catch(Exception e){}
            chatRow(t,"alarm".equals(md)?"یادآوری — حالت آلارم (زنگ تمام‌صفحه)":"یادآوری زمان‌دار",tt,v->confirmDelete("reminders",id,()->showReminders()));
        } c.close(); if(!any) emptyState("◕","یادآوری‌ای ثبت نشده است — با دکمه + اضافه کنید"); }
    void editReminder(){ editReminder(today(),null); }
    void editReminder(String prefillDate, Runnable after){ LinearLayout l=dialogForm(); EditText et=field(l,"عنوان",null); EditText edate=field(l,"تاریخ شمسی (سال/ماه/روز)",dateForDisplay(prefillDate)); addDatePickerRow(l,"تاریخ",edate); EditText etime=field(l,"ساعت HH:mm","18:00"); addTimePickerRow(l,etime);
        final String[] ringHolder={""};
        Button ringBtn=new Button(this); ringBtn.setText("صدای زنگ: پیش‌فرض"); ringBtn.setAllCaps(false);
        ringBtn.setOnClickListener(v->pickRingtone(ringHolder[0],u->{ ringHolder[0]=u; ringBtn.setText("صدای زنگ: "+ringName(u)); }));
        l.addView(ringBtn);
        CheckBox cbAlarm=new CheckBox(this); cbAlarm.setText("حالت آلارم (زنگ تمام‌صفحه، حتی با صفحه خاموش)"); l.addView(cbAlarm);
        new AlertDialog.Builder(this).setTitle("یادآوری").setView(l).setPositiveButton("ذخیره",(d,w)->{ try{
                if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},2);
                if(Build.VERSION.SDK_INT>=31){ AlarmManager am0=(AlarmManager)getSystemService(ALARM_SERVICE); if(am0!=null && !am0.canScheduleExactAlarms()){ Toast.makeText(this,"برای اعلان دقیق در لحظه، از تنظیمات گوشی «هشدارهای دقیق» (Alarms & reminders) را برای مدیرا مجاز کنید؛ یادآوری با حالت جایگزین ذخیره شد.",Toast.LENGTH_LONG).show(); try{ startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:"+getPackageName()))); }catch(Exception ex){} } }
                if(Build.VERSION.SDK_INT>=34){ try{ NotificationManager nmx=(NotificationManager)getSystemService(NOTIFICATION_SERVICE); if(nmx!=null&&!nmx.canUseFullScreenIntent()){ Toast.makeText(this,"برای نمایش زنگ تمام‌صفحه، مجوز تمام‌صفحه مدیرا را در تنظیمات فعال کنید.",Toast.LENGTH_LONG).show(); startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,android.net.Uri.parse("package:"+getPackageName()))); } }catch(Exception ignored){} }
                String dStr=dateForStorage(edate.getText().toString()); String tStr=normDigitsStrict(etime.getText().toString());
                String[] dp2=dStr.split("-"); String[] tp=tStr.split(":"); Calendar cal=Calendar.getInstance(); cal.set(Integer.parseInt(dp2[0]),Integer.parseInt(dp2[1])-1,Integer.parseInt(dp2[2]),Integer.parseInt(tp[0]),Integer.parseInt(tp[1]),0); long when=cal.getTimeInMillis();
                String mode=cbAlarm.isChecked()?"alarm":"notif";
                ContentValues cv=new ContentValues(); cv.put("title",et.getText().toString()); cv.put("trigger_millis",when); cv.put("trigger_text",dStr+" "+tStr); cv.put("is_active",1); cv.put("ringtone_uri",ringHolder[0]); cv.put("mode",mode);
                long id=db.insert("reminders",null,cv); ReminderReceiver.schedule(this,id,et.getText().toString(),when,ringHolder[0],mode); Toast.makeText(this,"یادآوری ذخیره شد",Toast.LENGTH_SHORT).show(); }catch(Exception e){ Toast.makeText(this,"خطا: "+e.getMessage(),Toast.LENGTH_LONG).show(); } if(after!=null) after.run(); else showReminders(); }).setNegativeButton("لغو",null).show(); }
    // ===== ANALYTICS =====
    void showAnalytics(){ currentSection=10; updateNav(tabFor(currentSection)); setFab(false); clear();
        LinearLayout hero=card(); cardTv(hero,"تحلیل عملکرد",17,INK,true);
        int tot=count("SELECT COUNT(*) FROM tasks",null); int dn=count("SELECT COUNT(*) FROM tasks WHERE is_done=1",null);
        cardTv(hero,"نرخ تکمیل وظایف: "+(tot==0?0:dn*100/tot)+"٪  ("+dn+" از "+tot+")",14,INK,false);
        int study=count("SELECT COALESCE(SUM(minutes),0) FROM study_sessions",null); cardTv(hero,"مجموع مطالعه: "+study+" دقیقه",14,INK,false);
        int habits=count("SELECT COUNT(*) FROM habit_logs",null); cardTv(hero,"مجموع ثبت عادت‌ها: "+habits,14,INK,false);
        sectionLabel("پیشنهادهای هوشمند (آفلاین، قانون‌محور)");
        Cursor c=db.rawQuery("SELECT title,priority,deadline FROM tasks WHERE deadline<? AND is_done=0 ORDER BY deadline",new String[]{today()}); boolean any=false;
        while(c.moveToNext()){ any=true; String pr=c.getString(1); boolean hp="Critical".equals(pr)||"High".equals(pr);
            chatRow(c.getString(0),"عقب‌افتاده • "+pr+(hp?" • اولویت بالا — امروز انجام دهید":" • پیشنهاد: انتقال به فردا"),Jalali.formatGregorian(c.getString(2)),null);
        } c.close(); if(!any) tv("وظیفه عقب‌افتاده‌ای نیست. آفرین!",13,SUB,false);
        Cursor p=db.rawQuery("SELECT start_time,end_time FROM daily_plan WHERE date=?",new String[]{today()}); int planned=0; while(p.moveToNext()){ try{ String[] s=p.getString(0).split(":"), e=p.getString(1).split(":"); planned+=(Integer.parseInt(e[0])*60+Integer.parseInt(e[1]))-(Integer.parseInt(s[0])*60+Integer.parseInt(s[1])); }catch(Exception ex){} } p.close();
        LinearLayout load=card(); cardTv(load,"حجم برنامه امروز: "+planned+" دقیقه",15,INK,true);
        cardTv(load,planned>480?"هشدار: امروز بیش از حد شلوغ است (بیش از ۴۸۰ دقیقه) — بخشی را جابه‌جا کنید.":"حجم امروز متعادل است.",13,planned>480?RED:SUB,false);
        tv("پیشنهادها فقط نمایشی‌اند و هیچ تغییری بدون تأیید شما اعمال نمی‌شود.",12,SUB,false);
    }
    // ===== BACKUP =====
    void showBackup(){ currentSection=11; updateNav(tabFor(currentSection)); setFab(false); clear();
        LinearLayout hero=card(); cardTv(hero,"پشتیبان‌گیری رمزنگاری‌شده",17,INK,true);
        cardTv(hero,"الگوریتم AES-GCM با کلید مشتق‌شده از رمز شما (PBKDF2).\nفایل با نام modira_backup_YYYYMMDD_HHMMSS.modira در پوشه فایل‌های برنامه ذخیره می‌شود.",13,SUB,false);
        cardTv(hero,"بکاپ شامل حساب‌ها و همه داده‌هاست؛ فایل را نگه دارید تا با بازیابی، حسابتان برگردد (روی نصب تازه هم می‌توانید وارد حسابتان شوید).",13,BLUE_DARK,false);
        styledBtn("ساختن پشتیبان",true,v->{ LinearLayout l=dialogForm(); EditText ep=field(l,"رمز پشتیبان",null); new AlertDialog.Builder(this).setTitle("رمز پشتیبان").setView(l).setPositiveButton("ساختن",(d,w)->{ try{ File dir=getExternalFilesDir(null); String bpw=normDigitsStrict(ep.getText().toString()); File f=BackupUtil.exportEncrypted(db,dir,bpw); String bsalt=newSalt(); setSetting("backup_pw_salt",bsalt); setSetting("backup_pw_hash",hashPw(bsalt,bpw)); new AlertDialog.Builder(this).setTitle("پشتیبان ساخته شد").setMessage(f.getAbsolutePath()).setPositiveButton("باشه",null).show(); }catch(Exception e){ Toast.makeText(this,"خطا: "+e.getMessage(),Toast.LENGTH_LONG).show(); } }).setNegativeButton("لغو",null).show(); });
        styledBtn("انتخاب فایل و بازیابی پشتیبان",true,v->{ Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT); pick.addCategory(Intent.CATEGORY_OPENABLE); pick.setType("*/*"); startActivityForResult(pick,REQ_BACKUP_RESTORE); });
        styledBtn("بازیابی آخرین پشتیبان داخلی",false,v->{ File dir=getExternalFilesDir(null); File f=BackupUtil.latestBackup(dir); if(f==null){ Toast.makeText(this,"پشتیبانی پیدا نشد",Toast.LENGTH_LONG).show(); return; } promptRestorePassword(f); });
        styledBtn("📤 ارسال بکاپ به ربات تلگرام",false,v->shareLatestBackup());
        styledBtn("باز کردن ربات",false,v->openBot());
        LinearLayout botCard=card(); cardTv(botCard,"ذخیره بکاپ در ربات تلگرام",15,INK,true);
        cardTv(botCard,"ربات رسمی مدیرا: ‎"+botDisplay(botUsername())+" — مراحل: ۱) بکاپ را با یک رمز بسازید ۲) دکمه «ارسال بکاپ به ربات تلگرام» را بزنید ۳) در تلگرام، گفت‌وگو با ربات مدیرا را انتخاب و فایل را ارسال کنید (ایمیل حسابتان خودکار همراه فایل می‌رود) ۴) در ربات فقط رمز بازیابی را تعیین کنید. برای بازیابی، در ربات «جستجو دیتابیس» را بزنید.",13,SUB,false);
    }
    // ===== v1.6/v1.8: Telegram-bot backup sharing (official bot built in by default) =====
    static final String DEFAULT_BOT_USERNAME="Ai_Modira_bot";
    static final int REQ_BACKUP_RESTORE=7702;
    static final int REQ_AI_FILE=7703;
    /** Official bot identity is immutable in the UI and never read from user-editable settings. */
    String botUsername(){ return DEFAULT_BOT_USERNAME; }
    /** v1.8: email of the logged-in account (empty for guest / no session). */
    String sessionEmail(){
        long sid=sessionId(); if(sid<=0) return "";
        try{ Cursor c=db.rawQuery("SELECT email FROM accounts WHERE id=?",new String[]{""+sid}); String e=c.moveToFirst()?c.getString(0):""; c.close(); return e==null?"":e.trim(); }catch(Exception e){ return ""; }
    }
    void shareLatestBackup(){
        File dir=getExternalFilesDir(null); File f=dir==null?null:BackupUtil.latestBackup(dir);
        if(f==null){ Toast.makeText(this,"اول یک بکاپ بسازید",Toast.LENGTH_LONG).show(); return; }
        try{
            android.net.Uri uri=ShareProvider.uriFor(f);
            Intent i=new Intent(Intent.ACTION_SEND); i.setType("application/octet-stream");
            i.putExtra(Intent.EXTRA_STREAM,uri); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            // v1.8: caption carries the account email — the bot reads it and skips asking for the email.
            String email=sessionEmail();
            i.putExtra(Intent.EXTRA_TEXT, email.isEmpty()? "بکاپ مدیرا" : "بکاپ مدیرا — ایمیل حساب: "+email);
            boolean sent=false;
            try{ // v1.8: go straight to Telegram when it is installed.
                Intent tg=(Intent)i.clone(); tg.setPackage("org.telegram.messenger");
                startActivity(tg); sent=true;
            }catch(android.content.ActivityNotFoundException e){ sent=false; }
            if(!sent) startActivity(Intent.createChooser(i,"ارسال بکاپ به ربات تلگرام ("+botDisplay(botUsername())+")"));
            new AlertDialog.Builder(this).setTitle("ارسال به ربات مدیرا")
                .setMessage("در تلگرام، گفت‌وگو با ربات مدیرا ("+botDisplay(botUsername())+") را انتخاب و فایل را ارسال کنید؛ بعد در ربات فقط رمز بازیابی را تعیین می‌کنید.")
                .setPositiveButton("باشه",null).show();
        }catch(Exception e){ Toast.makeText(this,"خطای اشتراک‌گذاری: "+e.getMessage(),Toast.LENGTH_LONG).show(); }
    }
    static String botDisplay(String u){ String x=u==null?"":u.trim(); while(x.startsWith("@")) x=x.substring(1); return "@"+x; }
    void openBot(){
        // v1.8: deep link into the bot's backup-upload flow; works out of the box via the default bot.
        try{ startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me/Ai_Modira_bot?start=backup"))); }
        catch(Exception e){ Toast.makeText(this,"تلگرام یا مرورگر پیدا نشد",Toast.LENGTH_SHORT).show(); }
    }
    // ===== SETTINGS =====
    void showSettings(){ currentSection=12; updateNav(tabFor(currentSection)); setFab(false); clear();
        showProfileHeader();
        showAdminPanel();
        String theme=getProfileSetting("theme"); if(theme==null) theme="light";
        sectionLabel("ظاهر");
        String themeLabel="dark".equals(theme)?"تیره (شب)":("auto".equals(theme)?"خودکار — مطابق گوشی ("+(darkTheme?"الان: تیره":"الان: روشن")+")":"روشن (روز)");
        menuRow("◐","تم برنامه","تم فعلی: "+themeLabel,v-> new AlertDialog.Builder(this).setTitle("تم").setItems(new String[]{"روشن","تیره","خودکار (مطابق گوشی)"},(d,w)->{ setProfileSetting("theme",w==1?"dark":(w==2?"auto":"light")); recreate(); }).show());
        // v1.7: accent color picker (personal theme color)
        LinearLayout accCard=card(); cardTv(accCard,"رنگ اصلی (Accent)",15,INK,true);
        cardTv(accCard,"رنگ دکمه‌ها، سربرگ، دکمه + و ناوبری فعال",12,SUB,false);
        LinearLayout accRow=new LinearLayout(this); accRow.setOrientation(LinearLayout.HORIZONTAL); accRow.setPadding(0,dp(6),0,dp(2));
        String curAcc=getProfileSetting("accent"); if(curAcc==null||curAcc.isEmpty()) curAcc="blue";
        for(int i=0;i<ACCENT_KEYS.length;i++){ final String key=ACCENT_KEYS[i]; final String nm=ACCENT_NAMES[i];
            LinearLayout col=new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER);
            TextView dot=new TextView(this); dot.setText(key.equals(curAcc)?"✓":""); dot.setTextSize(15); dot.setTextColor(Color.WHITE); dot.setTypeface(Typeface.DEFAULT_BOLD); dot.setGravity(Gravity.CENTER);
            GradientDrawable cd=circleBg(accentColorFor(key)); if(key.equals(curAcc)) cd.setStroke(dp(3),INK);
            dot.setBackground(cd); col.addView(dot,new LinearLayout.LayoutParams(dp(40),dp(40)));
            TextView lb=new TextView(this); lb.setText(nm); lb.setTextSize(10); lb.setTextColor(SUB); lb.setGravity(Gravity.CENTER); col.addView(lb);
            col.setOnClickListener(v->{ setProfileSetting("accent",key); setProfileSetting("accent_hex",""); recreate(); });
            accRow.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        }
        accCard.addView(accRow);
        styledBtn("انتخاب رنگ دلخواه (HEX)",false,v->{ LinearLayout colorForm=dialogForm(); EditText color=fieldInk(colorForm,"مثلاً #229ED9",getProfileSetting("accent_hex")); new AlertDialog.Builder(this).setTitle("رنگ اختصاصی").setView(colorForm).setPositiveButton("ذخیره",(d,w)->{ try{ int parsed=Color.parseColor(color.getText().toString().trim()); setProfileSetting("accent_hex",String.format(java.util.Locale.US,"#%06X",(0xFFFFFF&parsed))); recreate(); }catch(Exception ex){ Toast.makeText(this,"کد رنگ معتبر نیست.",Toast.LENGTH_LONG).show(); } }).setNegativeButton("لغو",null).show(); });
        // v1.7: bottom-navigation customization (max 3 middle sections)
        int[] curChosen=chosenTabs(); StringBuilder chosenNames=new StringBuilder();
        for(int id: curChosen){ for(int i=0;i<TAB_CANDIDATES.length;i++) if(TAB_CANDIDATES[i]==id){ if(chosenNames.length()>0) chosenNames.append("، "); chosenNames.append(TAB_CANDIDATE_NAMES[i]); } }
        menuRow("☰","بخش‌های ناوبری پایین","فعلی: خانه، "+chosenNames+"، بیشتر — حداکثر ۳ بخش میانی را خودتان انتخاب کنید",v->showBottomTabsDialog());
        Cursor c2=db.rawQuery("SELECT value FROM settings WHERE key='backup_note'",null); String note=c2.moveToFirst()?c2.getString(0):""; c2.close();
        sectionLabel("پشتیبان");
        menuRow("✎","یادداشت پشتیبان",note==null||note.isEmpty()?"یادداشتی ثبت نشده":note,v->{ LinearLayout l=dialogForm(); EditText en=field(l,"یادداشت",note); new AlertDialog.Builder(this).setTitle("یادداشت پشتیبان").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("value",en.getText().toString()); db.update("settings",cv,"key='backup_note'",null); showSettings(); }).setNegativeButton("لغو",null).show(); });
        menuRow("✦","ربات رسمی مدیرا","@Ai_Modira_bot — شناسه رسمی و غیرقابل‌تغییر از داخل برنامه",v->openBot());
        menuRow("◉","مدل هوش مصنوعی آفلاین", "انتخاب دانلود اختیاری مدل زبانی؛ دستیار پایه همیشه آفلاین است",v->showAiModelPreferenceDialog());
        sectionLabel("مدیریت داده‌ها");
        menuRow("⌫","حذف اطلاعات بازه‌ای","حذف اطلاعات یک روز، هفته یا ماه با انتخاب تاریخ",v->showRangeDeleteDialog());
        menuRow("⚠","بازنشانی کامل برنامه","حذف همه اطلاعات پس از تأیید چندمرحله‌ای",v->showFactoryResetDialog());
        sectionLabel("درباره");
        LinearLayout about=card(); cardTv(about,"مدیرا MODIRA — نسخه ۲.۳",15,INK,true); cardTv(about,"com.modira.app • آفلاین‌اول • پایگاه داده محلی SQLite",13,SUB,false);
    }

    /** v1.7: multi-choice dialog for the bottom bar's middle sections (max 3). */
    void showBottomTabsDialog(){
        int[] cur=chosenTabs();
        final boolean[] checked=new boolean[TAB_CANDIDATES.length];
        for(int i=0;i<TAB_CANDIDATES.length;i++){ checked[i]=false; for(int id: cur) if(id==TAB_CANDIDATES[i]) checked[i]=true; }
        new AlertDialog.Builder(this).setTitle("بخش‌های ناوبری پایین (حداکثر ۳)")
            .setMultiChoiceItems(TAB_CANDIDATE_NAMES,checked,(d,which,isChecked)->{
                if(isChecked){ int cnt=0; for(boolean b: checked) if(b) cnt++; if(cnt>3){ checked[which]=false; ((AlertDialog)d).getListView().setItemChecked(which,false); Toast.makeText(this,"حداکثر ۳ بخش میانی می‌توانید انتخاب کنید",Toast.LENGTH_SHORT).show(); return; } }
                checked[which]=isChecked;
            })
            .setPositiveButton("ذخیره",(d,w)->{ StringBuilder csv=new StringBuilder(); for(int i=0;i<TAB_CANDIDATES.length;i++) if(checked[i]){ if(csv.length()>0) csv.append(","); csv.append(TAB_CANDIDATES[i]); } setSetting("bottom_tabs",csv.toString()); recreate(); })
            .setNegativeButton("لغو",null).show();
    }

    // ===== ABOUT =====
    void showAbout(){ currentSection=13; updateNav(tabFor(currentSection)); setFab(false); clear();
        LinearLayout hero=card();
        ImageView iv=new ImageView(this); iv.setImageResource(getResources().getIdentifier("ic_launcher","mipmap",getPackageName()));
        LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(96),dp(96)); ilp.gravity=Gravity.CENTER_HORIZONTAL; ilp.setMargins(0,dp(8),0,dp(10)); hero.addView(iv,ilp);
        TextView appName=new TextView(this); appName.setText("مدیرا (MODIRA)"); appName.setTextSize(19); appName.setTextColor(INK); appName.setTypeface(Typeface.DEFAULT_BOLD); appName.setGravity(Gravity.CENTER); hero.addView(appName);
        TextView ver=new TextView(this); ver.setText("نسخه ۲.۳"); ver.setTextSize(13); ver.setTextColor(SUB); ver.setGravity(Gravity.CENTER); hero.addView(ver);
        TextView desc=new TextView(this); desc.setText("سامانه مدیریت زندگی، تحصیل و پروژه‌ها — تیم ElectrooVibe"); desc.setTextSize(14); desc.setTextColor(SUB); desc.setGravity(Gravity.CENTER); desc.setPadding(0,dp(6),0,dp(4)); hero.addView(desc);
        LinearLayout info=card();
        cardTv(info,"توسعه‌دهنده: جواد حمیدی‌راد (Javad Hamidi-Rad)",15,INK,false);
        info.addView(hairline());
        TextView email=cardTv(info,"ایمیل: javad.hamidi13990@gmail.com",15,BLUE_DARK,false);
        email.setOnClickListener(v->{ try{ Intent i=new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("mailto:javad.hamidi13990@gmail.com")); startActivity(i); }catch(Exception e){ Toast.makeText(this,"برنامه ایمیل پیدا نشد",Toast.LENGTH_SHORT).show(); } });
        info.addView(hairline());
        cardTv(info,"تیم / دپارتمان: ElectrooVibe (الکترووایب)",15,INK,false);
    }

    // ===== ACCOUNT / AUTH (Telegram-style, fully local) =====
    void enterApp(){ authShowing=false; authStep=0; if(navWrap!=null) navWrap.setVisibility(View.VISIBLE); history.clear(); showSection(0); }
    void showAuth(){ authShowing=true; currentSection=100; if(navWrap!=null) navWrap.setVisibility(View.GONE); setFab(false); clear();
        LinearLayout hero=card();
        // v1.7: if a signed-in account with a profile photo exists, show it here too.
        Bitmap sessAv=loadCircularAvatar(avatarPathOf(sessionId()),256);
        if(sessAv!=null){
            ImageView av=new ImageView(this); av.setImageBitmap(sessAv); av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams alp=new LinearLayout.LayoutParams(dp(84),dp(84)); alp.gravity=Gravity.CENTER_HORIZONTAL; alp.setMargins(0,dp(6),0,dp(8)); hero.addView(av,alp);
        } else {
            ImageView iv=new ImageView(this); iv.setImageResource(getResources().getIdentifier("ic_launcher","mipmap",getPackageName()));
            LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(dp(84),dp(84)); ilp.gravity=Gravity.CENTER_HORIZONTAL; ilp.setMargins(0,dp(6),0,dp(8)); hero.addView(iv,ilp);
        }
        TextView wt=new TextView(this); wt.setText("به مدیرا خوش آمدید"); wt.setTextSize(19); wt.setTextColor(INK); wt.setTypeface(Typeface.DEFAULT_BOLD); wt.setGravity(Gravity.CENTER); hero.addView(wt);
        TextView ws=new TextView(this); ws.setText("سامانه مدیریت زندگی، تحصیل و پروژه‌ها"); ws.setTextSize(13); ws.setTextColor(SUB); ws.setGravity(Gravity.CENTER); hero.addView(ws);
        if(forgotStep>0){ showForgotStep(); return; }
        if(authStep==1){ showVerifyStep(); return; }
        LinearLayout tabs=new LinearLayout(this); tabs.setOrientation(LinearLayout.HORIZONTAL); tabs.setPadding(0,dp(4),0,dp(8));
        tabs.addView(chip("ورود",authTab==0,v->{authTab=0; showAuth();}));
        TextView sp=new TextView(this); sp.setText(" "); tabs.addView(sp);
        tabs.addView(chip("ساخت حساب",authTab==1,v->{authTab=1; showAuth();}));
        content.addView(tabs);
        if(authTab==0){
            LinearLayout form=card();
            EditText ec=field(form,"ایمیل یا شماره تلفن",null); ec.setTextColor(INK); ec.setHintTextColor(SUB);
            EditText ep=field(form,"رمز عبور",null); ep.setTextColor(INK); ep.setHintTextColor(SUB); ep.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            styledBtn("ورود",true,v->{ doLogin(ec.getText().toString().trim(),ep.getText().toString()); });
            TextView forgot=new TextView(this); forgot.setText("رمز عبور را فراموش کرده‌ام"); forgot.setTextSize(13); forgot.setTextColor(BLUE_DARK); forgot.setGravity(Gravity.CENTER); forgot.setPadding(0,dp(10),0,dp(2));
            forgot.setOnClickListener(v->{ forgotStep=1; forgotAccountId=-1; forgotContact=""; showAuth(); });
            content.addView(forgot);
        } else {
            LinearLayout form=card();
            EditText en=field(form,"نام و نام خانوادگی",null); en.setTextColor(INK); en.setHintTextColor(SUB);
            EditText eu=field(form,"نام کاربری (اختیاری)",null); eu.setTextColor(INK); eu.setHintTextColor(SUB);
            EditText ec=field(form,"ایمیل یا شماره تلفن",null); ec.setTextColor(INK); ec.setHintTextColor(SUB);
            EditText ep=field(form,"رمز عبور (حداقل ۴ نویسه)",null); ep.setTextColor(INK); ep.setHintTextColor(SUB); ep.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            styledBtn("دریافت کد تأیید",true,v->{ startRegister(en.getText().toString().trim(),eu.getText().toString().trim(),ec.getText().toString().trim(),ep.getText().toString()); });
        }
        TextView guest=new TextView(this); guest.setText("ورود به‌عنوان مهمان"); guest.setTextSize(14); guest.setTextColor(BLUE_DARK); guest.setGravity(Gravity.CENTER); guest.setPadding(0,dp(14),0,dp(6));
        guest.setOnClickListener(v->{ setSetting("session_account_id","0"); Toast.makeText(this,"به‌عنوان مهمان وارد شدید؛ اطلاعات شما روی همین گوشی می‌ماند.",Toast.LENGTH_LONG).show(); enterApp(); });
        content.addView(guest);
        tv("حساب‌ها کاملاً روی همین گوشی ساخته و نگه‌داری می‌شوند و رمز عبور فقط به‌صورت هش‌شده ذخیره می‌شود.",12,SUB,false);
    }
    void startRegister(String name,String username,String contact,String pw){
        contact=normDigitsStrict(contact); pw=normDigitsStrict(pw);
        if(name.isEmpty()){ Toast.makeText(this,"نام را وارد کنید",Toast.LENGTH_SHORT).show(); return; }
        if(contact.isEmpty()||(!contact.contains("@")&&contact.replaceAll("[^0-9]","").length()<10)){ Toast.makeText(this,"ایمیل یا شماره تلفن معتبر وارد کنید",Toast.LENGTH_SHORT).show(); return; }
        if(pw.length()<4){ Toast.makeText(this,"رمز عبور باید حداقل ۴ نویسه باشد",Toast.LENGTH_SHORT).show(); return; }
        Cursor c=db.rawQuery("SELECT id FROM accounts WHERE email=? OR phone=?",new String[]{contact,contact});
        boolean exists=c.moveToFirst(); c.close();
        if(exists){ Toast.makeText(this,"این حساب قبلاً ساخته شده است؛ از بخش ورود استفاده کنید",Toast.LENGTH_LONG).show(); return; }
        String salt=newSalt();
        setSetting("pending_name",name); setSetting("pending_username",username); setSetting("pending_contact",contact);
        setSetting("pending_salt",salt); setSetting("pending_hash",hashPw(salt,pw));
        sendVerifyCode(contact);
        authStep=1; showAuth();
    }
    void sendVerifyCode(String contact){
        String code=String.format("%06d",new java.security.SecureRandom().nextInt(1000000));
        setSetting("verify_code",code); setSetting("verify_expiry",""+(System.currentTimeMillis()+10*60*1000));
        VerificationSender.current().send(this,contact,code);
        Toast.makeText(this,"کد تأیید با اعلان روی همین گوشی ارسال شد",Toast.LENGTH_LONG).show();
    }
    void showVerifyStep(){
        String contact=getSetting("pending_contact");
        LinearLayout form=card();
        cardTv(form,"کد تأیید را وارد کنید",16,INK,true);
        cardTv(form,"یک کد ۶ رقمی برای «"+contact+"» ارسال شد. در این نسخه کد با اعلان روی همین گوشی نمایش داده می‌شود و ۱۰ دقیقه اعتبار دارد. ارقام فارسی و انگلیسی هر دو پذیرفته می‌شوند.",13,SUB,false);
        EditText ecode=field(form,"کد ۶ رقمی",null); ecode.setTextColor(INK); ecode.setHintTextColor(SUB); ecode.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        styledBtn("تأیید و ساخت حساب",true,v->{ finishRegister(ecode.getText().toString().trim()); });
        TextView reveal=new TextView(this); reveal.setText("نمایش کد روی این گوشی (حالت محلی)"); reveal.setTextSize(13); reveal.setTextColor(BLUE_DARK); reveal.setGravity(Gravity.CENTER); reveal.setPadding(0,dp(10),0,dp(4));
        reveal.setOnClickListener(v->{ String cd=getSetting("verify_code"); reveal.setText(cd==null||cd.isEmpty()?"کدی در حال حاضر فعال نیست؛ «ارسال مجدد کد» را بزنید":"کد تأیید فعلی (حالت محلی): "+cd); });
        content.addView(reveal);
        styledBtn("ارسال مجدد کد",false,v->{ String ct=getSetting("pending_contact"); if(ct!=null) sendVerifyCode(ct); showAuth(); });
        styledBtn("بازگشت",false,v->{ authStep=0; showAuth(); });
    }
    void finishRegister(String code){
        String saved=getSetting("verify_code"); String exp=getSetting("verify_expiry");
        if(saved==null||exp==null||System.currentTimeMillis()>Long.parseLong(exp)){ Toast.makeText(this,"کد منقضی شده است؛ ارسال مجدد را بزنید",Toast.LENGTH_LONG).show(); return; }
        if(!normDigitsStrict(saved).equals(normDigitsStrict(code))){ Toast.makeText(this,"کد واردشده اشتباه است",Toast.LENGTH_SHORT).show(); return; }
        String contact=getSetting("pending_contact"); boolean isEmail=contact!=null&&contact.contains("@");
        ContentValues cv=new ContentValues();
        cv.put("name",getSetting("pending_name")); cv.put("username",getSetting("pending_username"));
        cv.put("email",isEmail?contact:""); cv.put("phone",isEmail?"":contact);
        cv.put("password_hash",getSetting("pending_hash")); cv.put("salt",getSetting("pending_salt"));
        cv.put("bio",""); cv.put("created_at",today()); cv.put("is_verified",1);
        cv.put("role",(isEmail&&ADMIN_EMAIL.equalsIgnoreCase(contact.trim()))?"admin":"user");
        long id=db.insert("accounts",null,cv);
        setSetting("verify_code",""); setSetting("pending_hash",""); setSetting("pending_salt","");
        setSetting("session_account_id",""+id);
        Toast.makeText(this,"حساب شما ساخته شد. خوش آمدید!",Toast.LENGTH_LONG).show();
        enterApp();
    }
    // ===== v1.6: FORGOT PASSWORD (ownership proof = password of the latest backup) =====
    void showForgotStep(){
        LinearLayout form=card();
        if(forgotStep==1){
            cardTv(form,"بازیابی رمز عبور",16,INK,true);
            cardTv(form,"ایمیل یا شماره تلفنی را که با آن حساب ساخته‌اید وارد کنید. برای اثبات مالکیت حساب، در مرحله بعد «رمز بکاپ آخر» از شما خواسته می‌شود؛ چون فایل بکاپ فقط با همان رمز باز می‌شود، داشتن آن رمز یعنی دیتابیس متعلق به شماست.",13,SUB,false);
            EditText ec=field(form,"ایمیل یا شماره تلفن",forgotContact.isEmpty()?null:forgotContact); ec.setTextColor(INK); ec.setHintTextColor(SUB);
            styledBtn("ادامه",true,v->{
                String contact=normDigitsStrict(ec.getText().toString().trim());
                if(contact.isEmpty()){ Toast.makeText(this,"ایمیل یا شماره تلفن را وارد کنید",Toast.LENGTH_SHORT).show(); return; }
                Cursor c=db.rawQuery("SELECT id FROM accounts WHERE email=? OR phone=?",new String[]{contact,contact});
                if(!c.moveToFirst()){ c.close(); Toast.makeText(this,"حسابی با این ایمیل/شماره پیدا نشد",Toast.LENGTH_LONG).show(); return; }
                long aid=c.getLong(0); c.close();
                String bh=getSetting("backup_pw_hash"), bs=getSetting("backup_pw_salt");
                if(bh==null||bh.isEmpty()||bs==null||bs.isEmpty()){
                    new AlertDialog.Builder(this).setTitle("بازیابی ممکن نیست").setMessage("بازیابی رمز به «رمز بکاپ آخر» نیاز دارد، اما روی این گوشی هنوز بکاپی ساخته نشده است تا رمزش ذخیره شده باشد.\n\nراه دیگر: اگر فایل بکاپ را دارید، با «ورود به‌عنوان مهمان» وارد شوید و از بخش پشتیبان‌گیری همان فایل را بازیابی کنید؛ بعد از بازیابی، حساب و رمز قبلی‌تان برمی‌گردد.").setPositiveButton("باشه",null).show(); return; }
                forgotContact=contact; forgotAccountId=aid; forgotStep=2; showAuth();
            });
            styledBtn("بازگشت",false,v->{ forgotStep=0; showAuth(); });
        } else if(forgotStep==2){
            cardTv(form,"رمز بکاپ آخر را وارد کنید",16,INK,true);
            cardTv(form,"همان رمزی که هنگام ساختن آخرین بکاپ روی این گوشی انتخاب کردید. ارقام فارسی و انگلیسی هر دو پذیرفته می‌شوند.",13,SUB,false);
            EditText eb=field(form,"رمز بکاپ آخر",null); eb.setTextColor(INK); eb.setHintTextColor(SUB); eb.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            styledBtn("بررسی رمز بکاپ",true,v->{
                String bh=getSetting("backup_pw_hash"), bs=getSetting("backup_pw_salt");
                if(bh==null||bs==null||!hashPw(bs,normDigitsStrict(eb.getText().toString())).equals(bh)){ Toast.makeText(this,"رمز بکاپ اشتباه است؛ بازیابی فقط با رمز بکاپ آخر ممکن است، یا فایل بکاپ را بازیابی کنید",Toast.LENGTH_LONG).show(); return; }
                forgotStep=3; showAuth();
            });
            styledBtn("بازگشت",false,v->{ forgotStep=1; showAuth(); });
        } else {
            cardTv(form,"رمز عبور جدید",16,INK,true);
            cardTv(form,"رمز بکاپ درست بود و مالکیت حساب تأیید شد. حالا یک رمز عبور جدید برای حساب «"+forgotContact+"» انتخاب کنید.",13,SUB,false);
            EditText en=field(form,"رمز عبور جدید (حداقل ۴ نویسه)",null); en.setTextColor(INK); en.setHintTextColor(SUB); en.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            styledBtn("تغییر رمز عبور",true,v->{
                String np=normDigitsStrict(en.getText().toString());
                if(np.length()<4){ Toast.makeText(this,"رمز عبور باید حداقل ۴ نویسه باشد",Toast.LENGTH_SHORT).show(); return; }
                String salt=newSalt(); ContentValues cv=new ContentValues(); cv.put("password_hash",hashPw(salt,np)); cv.put("salt",salt);
                db.update("accounts",cv,"id=?",new String[]{""+forgotAccountId});
                forgotStep=0; forgotAccountId=-1; authTab=0;
                Toast.makeText(this,"رمز عبور با موفقیت تغییر کرد؛ با رمز جدید وارد شوید",Toast.LENGTH_LONG).show();
                showAuth();
            });
            styledBtn("انصراف",false,v->{ forgotStep=0; showAuth(); });
        }
    }
    void doLogin(String contact,String pw){
        contact=normDigitsStrict(contact); pw=normDigitsStrict(pw);
        if(contact.isEmpty()||pw.isEmpty()){ Toast.makeText(this,"ایمیل/شماره و رمز عبور را وارد کنید",Toast.LENGTH_SHORT).show(); return; }
        Cursor c=db.rawQuery("SELECT id,password_hash,salt FROM accounts WHERE email=? OR phone=?",new String[]{contact,contact});
        if(!c.moveToFirst()){ c.close(); Toast.makeText(this,"حسابی با این ایمیل/شماره پیدا نشد",Toast.LENGTH_LONG).show(); return; }
        long id=c.getLong(0); String hash=c.getString(1), salt=c.getString(2); c.close();
        if(!hashPw(salt,pw).equals(hash)){ Toast.makeText(this,"رمز عبور اشتباه است",Toast.LENGTH_SHORT).show(); return; }
        setSetting("session_account_id",""+id);
        Toast.makeText(this,"خوش آمدید!",Toast.LENGTH_SHORT).show();
        enterApp();
    }
    // ===== PROFILE (Telegram-style header in Settings) =====
    void showProfileHeader(){
        long sid=sessionId();
        sectionLabel("حساب کاربری");
        if(sid<=0){
            chatRow("مهمان","بدون حساب وارد شده‌اید؛ اطلاعات روی همین گوشی است","",v->{ showAuth(); });
            styledBtn("ساخت حساب / ورود",true,v->showAuth());
            return;
        }
        Cursor c=db.rawQuery("SELECT name,username,email,phone,bio,avatar FROM accounts WHERE id=?",new String[]{""+sid});
        if(!c.moveToFirst()){ c.close(); return; }
        final String name=c.getString(0), username=c.getString(1), email=c.getString(2), phone=c.getString(3), bio=c.getString(4);
        String avatarPath=""; try{ avatarPath=c.getString(5); }catch(Exception e){} c.close();
        LinearLayout card=card();
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        // v1.7: profile photo — tap to pick/change. Falls back to the letter avatar.
        Bitmap avBmp=loadCircularAvatar(avatarPath,256);
        if(avBmp!=null){
            ImageView av=new ImageView(this); av.setImageBitmap(avBmp); av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            av.setOnClickListener(v->pickAvatar());
            row.addView(av,new LinearLayout.LayoutParams(dp(64),dp(64)));
        } else {
            TextView av=new TextView(this); av.setText(name==null||name.trim().isEmpty()?"؟":name.trim().substring(0,1)); av.setTextSize(26); av.setTextColor(Color.WHITE); av.setTypeface(Typeface.DEFAULT_BOLD); av.setGravity(Gravity.CENTER); av.setBackground(circleBg(BLUE));
            av.setOnClickListener(v->pickAvatar());
            row.addView(av,new LinearLayout.LayoutParams(dp(64),dp(64)));
        }
        LinearLayout mid=new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL); mid.setPadding(dp(12),0,0,0);
        TextView tn=new TextView(this); tn.setText(name); tn.setTextSize(17); tn.setTextColor(INK); tn.setTypeface(Typeface.DEFAULT_BOLD); mid.addView(tn);
        String sub=(username!=null&&!username.isEmpty())?"@"+username+" • ":"";
        sub+=(email!=null&&!email.isEmpty())?email:(phone==null?"":phone);
        TextView ts=new TextView(this); ts.setText(sub); ts.setTextSize(13); ts.setTextColor(SUB); mid.addView(ts);
        if(bio!=null&&!bio.isEmpty()){ TextView tb=new TextView(this); tb.setText(bio); tb.setTextSize(13); tb.setTextColor(SUB); mid.addView(tb); }
        row.addView(mid); card.addView(row);
        styledBtn("ویرایش پروفایل",false,v->{ LinearLayout l=dialogForm();
            EditText en=field(l,"نام و نام خانوادگی",name); EditText eu=field(l,"نام کاربری",username); EditText eb=field(l,"درباره من (بیو)",bio);
            new AlertDialog.Builder(this).setTitle("ویرایش پروفایل").setView(l).setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("name",en.getText().toString()); cv.put("username",eu.getText().toString()); cv.put("bio",eb.getText().toString()); db.update("accounts",cv,"id=?",new String[]{""+sid}); showSettings(); }).setNegativeButton("لغو",null).show(); });
        styledBtn("خروج از حساب",false,v->{ new AlertDialog.Builder(this).setTitle("خروج از حساب").setMessage("از حساب خارج می‌شوید؛ اطلاعات شما روی گوشی باقی می‌ماند.").setPositiveButton("خروج",(d,w)->{ setSetting("session_account_id",""); history.clear(); showAuth(); }).setNegativeButton("انصراف",null).show(); });
    }

    // ===== v1.7: PROFILE AVATAR (image picker -> center-crop -> 256x256 JPEG) =====
    void showRangeDeleteDialog(){
        LinearLayout form=dialogForm(); Spinner period=new Spinner(this); String[] choices={"یک روز","یک هفته","یک ماه","بازه دلخواه"}; period.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,choices)); form.addView(period);
        EditText from=field(form,"از تاریخ شمسی (سال/ماه/روز)",dateForDisplay(today())); addDatePickerRow(form,"از",from); EditText to=field(form,"تا تاریخ شمسی (سال/ماه/روز)",dateForDisplay(today())); addDatePickerRow(form,"تا",to);
        period.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){ public void onNothingSelected(android.widget.AdapterView<?> a){} public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){ String f=today(),e=today(); if(pos==1){ int dow=Calendar.getInstance().get(Calendar.DAY_OF_WEEK); int back=dow%7; f=addDays(today(),-back); e=addDays(f,6); } else if(pos==2){ int[] jy=Jalali.fromGregorian(today()); f=Jalali.gregorianOf(jy[0],jy[1],1); e=Jalali.gregorianOf(jy[0],jy[1],Jalali.daysInJalaliMonth(jy[0],jy[1])); } from.setText(dateForDisplay(f)); to.setText(dateForDisplay(e)); }});
        new AlertDialog.Builder(this).setTitle("حذف گروهی اطلاعات").setMessage("اطلاعات تاریخ‌های انتخاب‌شده از بخش‌های وظایف، رویدادها، مطالعه، عادت‌ها، برنامه روزانه و یادآوری‌ها حذف می‌شود. این عملیات قابل بازگشت نیست.").setView(form).setPositiveButton("ادامه",(d,w)->{ String a,b; try{ a=dateForStorage(from.getText().toString()); b=dateForStorage(to.getText().toString()); }catch(Exception bad){ Toast.makeText(this,bad.getMessage(),Toast.LENGTH_LONG).show(); return; } if(a.compareTo(b)>0){ Toast.makeText(this,"بازه تاریخ معتبر نیست.",Toast.LENGTH_LONG).show(); return; } confirmRangeDelete(a,b); }).setNegativeButton("انصراف",null).show();
    }
    void confirmRangeDelete(String from,String to){
        EditText confirm=new EditText(this); confirm.setSingleLine(true); confirm.setHint("برای تأیید بنویسید: حذف");
        new AlertDialog.Builder(this).setTitle("تأیید نهایی حذف").setMessage("از "+from+" تا "+to+"\nبرای ادامه، کلمه حذف را وارد کنید.").setView(confirm).setPositiveButton("حذف اطلاعات",(d,w)->{ if(!"حذف".equals(confirm.getText().toString().trim())){ Toast.makeText(this,"تأیید انجام نشد.",Toast.LENGTH_LONG).show(); return; } deleteRange(from,to); }).setNegativeButton("لغو",null).show();
    }
    void deleteRange(String from,String to){
        db.beginTransaction(); int total=0; java.util.ArrayList<Long> reminderIds=new java.util.ArrayList<>();
        try{
            String[][] specs={{"tasks","deadline"},{"projects","deadline"},{"events","date"},{"study_sessions","date"},{"habit_logs","date"},{"daily_plan","date"},{"goals","deadline"}};
            for(String[] spec:specs) total+=db.delete(spec[0],"substr("+spec[1]+",1,10)>=? AND substr("+spec[1]+",1,10)<=?",new String[]{from,to});
            // Notes may store either YYYY-MM-DD or an ISO timestamp.
            total+=db.delete("notes","substr(created_at,1,10)>=? AND substr(created_at,1,10)<=?",new String[]{from,to});
            java.text.SimpleDateFormat iso=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US); iso.setLenient(false);
            Calendar lo=Calendar.getInstance(), hi=Calendar.getInstance(); lo.setTime(iso.parse(from)); hi.setTime(iso.parse(to)); hi.add(Calendar.DAY_OF_MONTH,1);
            Cursor r=db.rawQuery("SELECT id FROM reminders WHERE trigger_millis>=? AND trigger_millis<?",new String[]{String.valueOf(lo.getTimeInMillis()),String.valueOf(hi.getTimeInMillis())});
            while(r.moveToNext()) reminderIds.add(r.getLong(0)); r.close();
            total+=db.delete("reminders","trigger_millis>=? AND trigger_millis<?",new String[]{String.valueOf(lo.getTimeInMillis()),String.valueOf(hi.getTimeInMillis())});
            db.setTransactionSuccessful();
        }catch(Exception ex){ Toast.makeText(this,"حذف انجام نشد: "+ex.getMessage(),Toast.LENGTH_LONG).show(); return; }
        finally{ db.endTransaction(); }
        for(Long id:reminderIds) ReminderReceiver.cancel(this,id);
        Toast.makeText(this,"تعداد "+total+" رکورد در بازه انتخاب‌شده حذف شد.",Toast.LENGTH_LONG).show(); showSettings();
    }
    void showFactoryResetDialog(){
        LinearLayout form=dialogForm(); EditText phrase=field(form,"برای تأیید بنویسید: RESET MODIRA",null); EditText password=field(form,"رمز حساب (در حالت مهمان خالی بگذارید)",null); password.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("بازنشانی کامل MODIRA").setMessage("تمام حساب‌ها، وظایف، پروژه‌ها، برنامه‌ها، یادداشت‌ها، تنظیمات و اطلاعات محلی حذف خواهند شد. این عملیات برگشت‌ناپذیر است.").setView(form).setPositiveButton("حذف همه‌چیز",(d,w)->{ if(!"RESET MODIRA".equals(phrase.getText().toString().trim())){ Toast.makeText(this,"عبارت تأیید صحیح نیست.",Toast.LENGTH_LONG).show(); return; } long sid=sessionId(); if(sid>0){ Cursor c=db.rawQuery("SELECT salt,password_hash FROM accounts WHERE id=?",new String[]{String.valueOf(sid)}); boolean ok=false; if(c.moveToFirst()){ String salt=c.getString(0), hash=c.getString(1); ok=hash!=null&&hash.equals(hashPw(salt,password.getText().toString())); } c.close(); if(!ok){ Toast.makeText(this,"رمز حساب صحیح نیست.",Toast.LENGTH_LONG).show(); return; } }
            try{ for(String table:DBHelper.TABLES) db.delete(table,null,null); getSharedPreferences(getPackageName()+"_preferences",MODE_PRIVATE).edit().clear().apply(); deleteDir(getFilesDir()); deleteDir(getCacheDir()); File ext=getExternalFilesDir(null); if(ext!=null) deleteDir(ext); Toast.makeText(this,"برنامه بازنشانی شد.",Toast.LENGTH_LONG).show(); Intent i=getPackageManager().getLaunchIntentForPackage(getPackageName()); if(i!=null){ i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK); startActivity(i); } finish(); }catch(Exception e){ Toast.makeText(this,"خطا در بازنشانی: "+e.getMessage(),Toast.LENGTH_LONG).show(); } }).setNegativeButton("انصراف",null).show();
    }
    boolean deleteDir(File f){ if(f==null||!f.exists()) return true; if(f.isDirectory()){ File[] children=f.listFiles(); if(children!=null) for(File child:children) deleteDir(child); } return f.delete(); }

    static final int REQ_AVATAR=7701;
    String avatarPathOf(long sid){ if(sid<=0) return ""; try{ Cursor c=db.rawQuery("SELECT avatar FROM accounts WHERE id=?",new String[]{""+sid}); String p=c.moveToFirst()?c.getString(0):""; c.close(); return p==null?"":p; }catch(Exception e){ return ""; } }
    /** Center-crops to a square, scales to px, and returns a circular-clipped bitmap. */
    static Bitmap circularBitmap(Bitmap src,int px){
        if(src==null) return null;
        int s=Math.min(src.getWidth(),src.getHeight());
        Bitmap sq=Bitmap.createBitmap(src,(src.getWidth()-s)/2,(src.getHeight()-s)/2,s,s);
        Bitmap sc=Bitmap.createScaledBitmap(sq,px,px,true);
        Bitmap out=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);
        Canvas cv=new Canvas(out); Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new BitmapShader(sc,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
        cv.drawCircle(px/2f,px/2f,px/2f,p);
        return out;
    }
    Bitmap loadCircularAvatar(String path,int px){
        if(path==null||path.isEmpty()) return null;
        try{ File f=new File(path); if(!f.exists()) return null; Bitmap b=BitmapFactory.decodeFile(path); return circularBitmap(b,px); }catch(Exception e){ return null; }
    }
    void pickAvatar(){
        try{ Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("image/*"); startActivityForResult(i,REQ_AVATAR); }
        catch(Exception e){ Toast.makeText(this,"انتخاب‌گر تصویر پیدا نشد",Toast.LENGTH_SHORT).show(); }
    }
    void promptRestorePassword(File file){
        LinearLayout form=dialogForm(); EditText password=field(form,"رمز فایل پشتیبان (حداقل ۸ نویسه)",null); password.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("بازیابی پشتیبان").setMessage("پیش از بازیابی، فایل رمزگشایی و ساختار آن اعتبارسنجی می‌شود. در صورت خطا، تراکنش دیتابیس بازگردانی خواهد شد.").setView(form).setPositiveButton("بازیابی",(d,w)->{ try{ String raw=password.getText().toString(); try{ BackupUtil.importEncrypted(db,file,normDigitsStrict(raw),getFilesDir()); }catch(Exception first){ if(normDigitsStrict(raw).equals(raw)) throw first; BackupUtil.importEncrypted(db,file,raw,getFilesDir()); } Toast.makeText(this,"بازیابی کامل شد. برنامه را یک‌بار بازبینی کنید.",Toast.LENGTH_LONG).show(); recreate(); }catch(Exception e){ new AlertDialog.Builder(this).setTitle("خطای بازیابی").setMessage(e.getMessage()==null?"فایل قابل بازیابی نیست.":e.getMessage()).setPositiveButton("باشه",null).show(); } }).setNegativeButton("انصراف",null).show();
    }
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req==REQ_AI_FILE){ if(res==RESULT_OK&&data!=null&&data.getData()!=null){ try{ String mime=getContentResolver().getType(data.getData()); String extracted=OfficeTextExtractor.extract(getContentResolver().openInputStream(data.getData()),data.getData().toString()+" "+mime); extracted=normalizeImportedSchedule(extracted); if(extracted.trim().isEmpty()) throw new java.io.IOException("متن قابل‌خواندن در فایل پیدا نشد."); chatLog.add(new String[]{"ai","فایل دریافت شد. متن استخراج‌شده برای پردازش برنامه‌ریزی به دستیار داده شد."}); handleChatMessage(extracted); showAiChat(); }catch(Exception ex){ Toast.makeText(this,"خواندن فایل ناموفق بود: "+ex.getMessage(),Toast.LENGTH_LONG).show(); } } return; }
        if(req==REQ_BACKUP_RESTORE){ if(res==RESULT_OK&&data!=null&&data.getData()!=null){ android.net.Uri uri=data.getData(); try{ File temp=File.createTempFile("modira_import_",".modira",getCacheDir()); try(java.io.InputStream in=getContentResolver().openInputStream(uri); java.io.FileOutputStream out=new java.io.FileOutputStream(temp)){ if(in==null) throw new java.io.IOException("فایل انتخاب‌شده قابل خواندن نیست."); byte[] buf=new byte[8192]; int n; while((n=in.read(buf))!=-1) out.write(buf,0,n); } promptRestorePassword(temp); }catch(Exception e){ Toast.makeText(this,"خطا در خواندن فایل: "+e.getMessage(),Toast.LENGTH_LONG).show(); } } return; }
        if(req!=REQ_AVATAR||res!=RESULT_OK||data==null||data.getData()==null) return;
        long sid=sessionId(); if(sid<=0) return;
        try{
            java.io.InputStream in=getContentResolver().openInputStream(data.getData());
            Bitmap src=BitmapFactory.decodeStream(in); if(in!=null) in.close();
            if(src==null){ Toast.makeText(this,"تصویر خوانده نشد",Toast.LENGTH_SHORT).show(); return; }
            int s=Math.min(src.getWidth(),src.getHeight());
            Bitmap sq=Bitmap.createBitmap(src,(src.getWidth()-s)/2,(src.getHeight()-s)/2,s,s);
            Bitmap sc=Bitmap.createScaledBitmap(sq,256,256,true);
            File dir=new File(getFilesDir(),"avatars"); if(!dir.exists()) dir.mkdirs();
            File out=new File(dir,"acct_"+sid+".jpg");
            java.io.FileOutputStream fos=new java.io.FileOutputStream(out);
            sc.compress(Bitmap.CompressFormat.JPEG,90,fos); fos.flush(); fos.close();
            ContentValues cv=new ContentValues(); cv.put("avatar",out.getAbsolutePath());
            db.update("accounts",cv,"id=?",new String[]{""+sid});
            Toast.makeText(this,"عکس پروفایل ذخیره شد",Toast.LENGTH_SHORT).show();
            showSettings();
        }catch(Exception e){ Toast.makeText(this,"خطا در ذخیره عکس: "+e.getMessage(),Toast.LENGTH_LONG).show(); }
    }

    // ===== CALENDAR (BadSaba-style, dual Jalali/Gregorian) =====
    void ensureCal(){ if(calJy<0){ int[] t=Jalali.fromGregorian(today()); calJy=t[0]; calJm=t[1]; calSel=today(); }
        if(calGy<0){ String[] p=today().split("-"); calGy=Integer.parseInt(p[0]); calGm=Integer.parseInt(p[1]); } }
    void syncCalFromSel(){ int[] j=Jalali.fromGregorian(calSel); calJy=j[0]; calJm=j[1]; String[] p=calSel.split("-"); calGy=Integer.parseInt(p[0]); calGm=Integer.parseInt(p[1]); }
    java.util.HashMap<String,int[]> calFlags(String first,String last){
        java.util.HashMap<String,int[]> flags=new java.util.HashMap<>();
        Cursor tc=db.rawQuery("SELECT deadline,is_done FROM tasks WHERE deadline>=? AND deadline<=?",new String[]{first,last});
        while(tc.moveToNext()){ String d=tc.getString(0); int[] f=flags.get(d); if(f==null){f=new int[2]; flags.put(d,f);} f[0]=1; if(tc.getInt(1)==0&&d.compareTo(today())<0) f[1]=1; } tc.close();
        Cursor ec=db.rawQuery("SELECT date FROM events WHERE date>=? AND date<=?",new String[]{first,last});
        while(ec.moveToNext()){ String d=ec.getString(0); int[] f=flags.get(d); if(f==null){f=new int[2]; flags.put(d,f);} f[0]=1; } ec.close();
        Cursor dc=db.rawQuery("SELECT date FROM daily_plan WHERE date>=? AND date<=?",new String[]{first,last});
        while(dc.moveToNext()){ String d=dc.getString(0); int[] f=flags.get(d); if(f==null){f=new int[2]; flags.put(d,f);} f[0]=1; } dc.close();
        Cursor rc=db.rawQuery("SELECT trigger_text FROM reminders WHERE is_active=1",null);
        while(rc.moveToNext()){ String tt=rc.getString(0); if(tt!=null&&tt.length()>=10){ String d=tt.substring(0,10); if(d.compareTo(first)>=0&&d.compareTo(last)<=0){ int[] f=flags.get(d); if(f==null){f=new int[2]; flags.put(d,f);} f[0]=1; } } } rc.close();
        return flags;
    }
    void showCalendar(){ currentSection=14; updateNav(tabFor(currentSection)); setFab(true); clear(); ensureCal();
        // dual-calendar toggle
        LinearLayout chips=new LinearLayout(this); chips.setOrientation(LinearLayout.HORIZONTAL); chips.setPadding(0,dp(2),0,dp(8));
        chips.addView(chip("شمسی",!calGreg,v->{ calGreg=false; syncCalFromSel(); showCalendar(); }));
        TextView spc=new TextView(this); spc.setText(" "); chips.addView(spc);
        chips.addView(chip("میلادی",calGreg,v->{ calGreg=true; syncCalFromSel(); showCalendar(); }));
        content.addView(chips);
        if(!calGreg) renderJalaliMonth(); else renderGregMonth();
        rowSelContext=SEL_AGENDA;
        showCalAgenda();
    }
    void calMonthSummary(String first,String last,String label){
        int mTot=count("SELECT COUNT(*) FROM tasks WHERE deadline>=? AND deadline<=?",new String[]{first,last});
        int mDone=count("SELECT COUNT(*) FROM tasks WHERE deadline>=? AND deadline<=? AND is_done=1",new String[]{first,last});
        int mOver=count("SELECT COUNT(*) FROM tasks WHERE deadline>=? AND deadline<=? AND deadline<? AND is_done=0",new String[]{first,last,today()});
        LinearLayout sum=card(); cardTv(sum,"خلاصه "+label,15,INK,true);
        cardTv(sum,"کل وظایف: "+mTot+"   •   انجام‌شده: "+mDone+"   •   باقی‌مانده: "+(mTot-mDone),13,SUB,false);
        cardTv(sum,mOver+" کار عقب‌افتاده",13,mOver>0?RED:SUB,mOver>0);
    }
    void renderJalaliMonth(){
        LinearLayout nav=new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setGravity(Gravity.CENTER_VERTICAL);
        Button prev=new Button(this); prev.setText("‹ ماه قبل"); prev.setAllCaps(false); prev.setOnClickListener(v->{ calJm--; if(calJm<1){calJm=12; calJy--;} showCalendar(); });
        Button next=new Button(this); next.setText("ماه بعد ›"); next.setAllCaps(false); next.setOnClickListener(v->{ calJm++; if(calJm>12){calJm=1; calJy++;} showCalendar(); });
        TextView title=new TextView(this); title.setText(faDigits(JMONTHS[calJm-1]+" "+calJy)); title.setTextSize(17); title.setTextColor(INK); title.setTypeface(Typeface.DEFAULT_BOLD); title.setGravity(Gravity.CENTER);
        nav.addView(prev); nav.addView(title,new LinearLayout.LayoutParams(0,-2,1)); nav.addView(next); content.addView(nav);
        Button todayBtn=new Button(this); todayBtn.setText("امروز"); todayBtn.setAllCaps(false); todayBtn.setOnClickListener(v->{ int[] t=Jalali.fromGregorian(today()); calJy=t[0]; calJm=t[1]; calSel=today(); showCalendar(); });
        content.addView(todayBtn);
        String first=Jalali.gregorianOf(calJy,calJm,1); String last=Jalali.gregorianOf(calJy,calJm,Jalali.daysInJalaliMonth(calJy,calJm));
        calMonthSummary(first,last,JMONTHS[calJm-1]+" "+calJy);
        java.util.HashMap<String,int[]> flags=calFlags(first,last);
        String[] wd={"شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه"};
        LinearLayout hdr=new LinearLayout(this); hdr.setOrientation(LinearLayout.HORIZONTAL);
        for(String w: wd){ TextView t=new TextView(this); t.setText(w); t.setTextSize(10); t.setTextColor(SUB); t.setGravity(Gravity.CENTER); hdr.addView(t,new LinearLayout.LayoutParams(0,-2,1)); }
        content.addView(hdr);
        LinearLayout grid=card();
        int firstCol=Jalali.weekdayColOfJalali(calJy,calJm,1); int dim=Jalali.daysInJalaliMonth(calJy,calJm);
        int rows=(firstCol+dim+6)/7;
        for(int r=0;r<rows;r++){ LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            for(int col=0;col<7;col++){ int idx=r*7+col; int day=idx-firstCol+1;
                if(day<1||day>dim){ row.addView(new View(this),new LinearLayout.LayoutParams(0,dp(54),1)); continue; }
                final String g=Jalali.gregorianOf(calJy,calJm,day); final boolean isToday=g.equals(today()); final boolean isSel=g.equals(calSel);
                LinearLayout cell=new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER);
                TextView num=new TextView(this); num.setText(faDigits(""+day)); num.setTextSize(15); num.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(dp(34),dp(34));
                if(isToday){ num.setBackground(circleBg(BLUE)); num.setTextColor(Color.WHITE); num.setTypeface(Typeface.DEFAULT_BOLD); }
                else if(isSel){ GradientDrawable o=new GradientDrawable(); o.setShape(GradientDrawable.OVAL); o.setColor(Color.TRANSPARENT); o.setStroke(dp(2),BLUE); num.setBackground(o); num.setTextColor(BLUE_DARK); num.setTypeface(Typeface.DEFAULT_BOLD); }
                else num.setTextColor(INK);
                cell.addView(num,nlp);
                LinearLayout dots=new LinearLayout(this); dots.setOrientation(LinearLayout.HORIZONTAL); dots.setGravity(Gravity.CENTER);
                int[] f=flags.get(g);
                if(f!=null&&f[0]==1){ View dot=new View(this); dot.setBackground(circleBg(f[1]==1?RED:BLUE)); dots.addView(dot,new LinearLayout.LayoutParams(dp(6),dp(6))); }
                cell.addView(dots,new LinearLayout.LayoutParams(-1,dp(8)));
                cell.setOnClickListener(v->{ calSel=g; showCalendar(); });
                row.addView(cell,new LinearLayout.LayoutParams(0,dp(54),1));
            }
            grid.addView(row);
        }
    }
    void renderGregMonth(){
        LinearLayout nav=new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setGravity(Gravity.CENTER_VERTICAL);
        Button prev=new Button(this); prev.setText("‹ Prev"); prev.setAllCaps(false); prev.setOnClickListener(v->{ calGm--; if(calGm<1){calGm=12; calGy--;} showCalendar(); });
        Button next=new Button(this); next.setText("Next ›"); next.setAllCaps(false); next.setOnClickListener(v->{ calGm++; if(calGm>12){calGm=1; calGy++;} showCalendar(); });
        TextView title=new TextView(this); title.setText(GMONTHS[calGm-1]+" "+calGy); title.setTextSize(17); title.setTextColor(INK); title.setTypeface(Typeface.DEFAULT_BOLD); title.setGravity(Gravity.CENTER);
        nav.addView(prev); nav.addView(title,new LinearLayout.LayoutParams(0,-2,1)); nav.addView(next); content.addView(nav);
        Button todayBtn=new Button(this); todayBtn.setText("Today — امروز"); todayBtn.setAllCaps(false); todayBtn.setOnClickListener(v->{ String[] p=today().split("-"); calGy=Integer.parseInt(p[0]); calGm=Integer.parseInt(p[1]); calSel=today(); showCalendar(); });
        content.addView(todayBtn);
        java.util.Calendar gc=java.util.Calendar.getInstance(); gc.set(calGy,calGm-1,1);
        int dim=gc.getActualMaximum(java.util.Calendar.DAY_OF_MONTH);
        int firstCol=gc.get(java.util.Calendar.DAY_OF_WEEK)%7; // Saturday-first columns: Sat(7)->0, Sun(1)->1, ... Fri(6)->6
        String first=String.format("%04d-%02d-%02d",calGy,calGm,1); String last=String.format("%04d-%02d-%02d",calGy,calGm,dim);
        calMonthSummary(first,last,GMONTHS[calGm-1]+" "+calGy);
        java.util.HashMap<String,int[]> flags=calFlags(first,last);
        String[] wd={"Sat","Sun","Mon","Tue","Wed","Thu","Fri"};
        LinearLayout hdr=new LinearLayout(this); hdr.setOrientation(LinearLayout.HORIZONTAL);
        for(String w: wd){ TextView t=new TextView(this); t.setText(w); t.setTextSize(10); t.setTextColor(SUB); t.setGravity(Gravity.CENTER); hdr.addView(t,new LinearLayout.LayoutParams(0,-2,1)); }
        content.addView(hdr);
        LinearLayout grid=card();
        int rows=(firstCol+dim+6)/7;
        for(int r=0;r<rows;r++){ LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            for(int col=0;col<7;col++){ int idx=r*7+col; int day=idx-firstCol+1;
                if(day<1||day>dim){ row.addView(new View(this),new LinearLayout.LayoutParams(0,dp(54),1)); continue; }
                final String g=String.format("%04d-%02d-%02d",calGy,calGm,day); final boolean isToday=g.equals(today()); final boolean isSel=g.equals(calSel);
                LinearLayout cell=new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER);
                TextView num=new TextView(this); num.setText(""+day); num.setTextSize(15); num.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(dp(34),dp(34));
                if(isToday){ num.setBackground(circleBg(BLUE)); num.setTextColor(Color.WHITE); num.setTypeface(Typeface.DEFAULT_BOLD); }
                else if(isSel){ GradientDrawable o=new GradientDrawable(); o.setShape(GradientDrawable.OVAL); o.setColor(Color.TRANSPARENT); o.setStroke(dp(2),BLUE); num.setBackground(o); num.setTextColor(BLUE_DARK); num.setTypeface(Typeface.DEFAULT_BOLD); }
                else num.setTextColor(INK);
                cell.addView(num,nlp);
                LinearLayout dots=new LinearLayout(this); dots.setOrientation(LinearLayout.HORIZONTAL); dots.setGravity(Gravity.CENTER);
                int[] f=flags.get(g);
                if(f!=null&&f[0]==1){ View dot=new View(this); dot.setBackground(circleBg(f[1]==1?RED:BLUE)); dots.addView(dot,new LinearLayout.LayoutParams(dp(6),dp(6))); }
                cell.addView(dots,new LinearLayout.LayoutParams(-1,dp(8)));
                cell.setOnClickListener(v->{ calSel=g; showCalendar(); });
                row.addView(cell,new LinearLayout.LayoutParams(0,dp(54),1));
            }
            grid.addView(row);
        }
    }
    void showCalAgenda(){
        int[] jj=Jalali.fromGregorian(calSel); String[] gp=calSel.split("-");
        String both=weekdayNameOf(calSel)+" "+faDigits(jj[2]+" "+JMONTHS[jj[1]-1]+" "+jj[0])+" — "+Integer.parseInt(gp[2])+" "+GMONTHS[Integer.parseInt(gp[1])-1]+" "+gp[0];
        sectionLabel("برنامه "+both);
        if(selMode==SEL_AGENDA) selectionBar(SEL_AGENDA,()->showCalendar());
        Cursor at=db.rawQuery("SELECT id,title,priority,is_done,deadline FROM tasks WHERE deadline=? ORDER BY is_done",new String[]{calSel}); boolean any=false;
        while(at.moveToNext()){ any=true; final long tid=at.getLong(0); final int dn=at.getInt(3);
            taskRow(tid,at.getString(1),"وظیفه • "+at.getString(2),dn==1?"انجام شد":"",at.getString(4),dn,v->{ ContentValues cv=new ContentValues(); cv.put("is_done",dn==1?0:1); db.update("tasks",cv,"id=?",new String[]{""+tid}); showCalendar(); },()->showCalendar());
        } at.close();
        Cursor ae=db.rawQuery("SELECT title,time FROM events WHERE date=? ORDER BY time",new String[]{calSel});
        while(ae.moveToNext()){ any=true; chatRow(ae.getString(0),"رویداد",ae.getString(1),v->go(4)); } ae.close();
        Cursor ad=db.rawQuery("SELECT id,title,start_time,end_time,is_done FROM daily_plan WHERE date=? ORDER BY start_time",new String[]{calSel});
        while(ad.moveToNext()){ any=true; final long pid=ad.getLong(0); LinearLayout arow=chatRow(ad.getString(1),"برنامه روزانه • "+ad.getString(2)+" تا "+ad.getString(3),ad.getInt(4)==1?"انجام شد":"",v->go(3)); applyDoneToChatRow(arow,ad.getInt(4)==1);
            // v2.0: agenda plan blocks join the same bulk-select mode as agenda tasks.
            if(selMode==SEL_AGENDA){
                boolean sel=selPlanIds.contains(pid);
                try{ LinearLayout srow=(LinearLayout)arow.getChildAt(0); srow.addView(selCircle(sel),0); }catch(Exception ex){}
                if(sel) arow.setBackground(rounded(accentTint(0.20f),16));
                arow.setOnClickListener(v->{ toggleSelPlan(pid); showCalendar(); });
                arow.setOnLongClickListener(v->{ toggleSelPlan(pid); showCalendar(); return true; });
            } else {
                arow.setOnLongClickListener(v->{ selMode=SEL_AGENDA; selPlanIds.clear(); selTaskIds.clear(); selPlanIds.add(pid); showCalendar(); return true; });
            }
        } ad.close();
        Cursor ar=db.rawQuery("SELECT title,trigger_text FROM reminders WHERE is_active=1 AND trigger_text LIKE ?",new String[]{calSel+"%"});
        while(ar.moveToNext()){ any=true; chatRow(ar.getString(0),"یادآوری",ar.getString(1),v->go(9)); } ar.close();
        if(!any) emptyState("▦","برای این روز چیزی ثبت نشده است");
        styledBtn("وظیفه جدید برای این روز",true,v->editTask(0,null,null,calSel,"Medium",0,0,()->showCalendar()));
        styledBtn("رویداد جدید برای این روز",false,v->editEvent(0,null,null,calSel,"10:00",()->showCalendar()));
        styledBtn("یادآوری برای این روز",false,v->editReminder(calSel,()->showCalendar()));
    }


    // ===== v1.4: THEME (central palette, set from saved theme) =====
    // ===== v1.7: accent personalization =====
    static int shade(int c,float f){ int r=Math.min(255,Math.max(0,Math.round(Color.red(c)*f))); int g=Math.min(255,Math.max(0,Math.round(Color.green(c)*f))); int b=Math.min(255,Math.max(0,Math.round(Color.blue(c)*f))); return Color.rgb(r,g,b); }
    static int accentColorFor(String key){ if("green".equals(key)) return 0xFF2EAF6A; if("purple".equals(key)) return 0xFF7C5CD6; if("orange".equals(key)) return 0xFFF07D2B; if("red".equals(key)) return 0xFFE05252; if("teal".equals(key)) return 0xFF12A5A5; return 0xFF229ED9; }
    static final String[] ACCENT_KEYS={"blue","green","purple","orange","red","teal"};
    static final String[] ACCENT_NAMES={"آبی","سبز","بنفش","نارنجی","قرمز","فیروزه‌ای"};
    int accent(){ String hex=getProfileSetting("accent_hex"); if(hex!=null&&!hex.trim().isEmpty()){ try{ return Color.parseColor(hex.trim()); }catch(Exception ignored){} } String a=null; try{ a=getProfileSetting("accent"); }catch(Exception e){} return accentColorFor(a); }
    void applyTheme(){ String t=null; try{ t=getProfileSetting("theme"); }catch(Exception e){}
        if("auto".equals(t)){ int nm=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK; darkTheme=(nm==android.content.res.Configuration.UI_MODE_NIGHT_YES); }
        else darkTheme="dark".equals(t);
        BLUE=accent();
        if(darkTheme){ BG=0xFF0E1621; CARD=0xFF17212B; SURF2=0xFF242F3D; INK=0xFFFFFFFF; SUB=0xFF7F91A4; DIV=0xFF242F3D; APPBAR=0xFF17212B; NAV=0xFF17212B; BLUE_DARK=shade(BLUE,1.35f); STATUSBAR=0xFF0E1621; }
        else { BG=0xFFEDEDED; CARD=0xFFFFFFFF; SURF2=0xFFF1F1F1; INK=0xFF222222; SUB=0xFF707579; DIV=0xFFE3E3E3; APPBAR=BLUE; NAV=0xFFFFFFFF; BLUE_DARK=shade(BLUE,0.78f); STATUSBAR=shade(BLUE,0.78f); }
    }
    void refreshChrome(){ if(frameLayout!=null) frameLayout.setBackgroundColor(BG); if(rootLayout!=null) rootLayout.setBackgroundColor(BG); if(appBarLayout!=null) appBarLayout.setBackground(appBarGradient()); if(navBarLayout!=null) navBarLayout.setBackgroundColor(NAV); if(navDividerView!=null) navDividerView.setBackgroundColor(DIV); if(Build.VERSION.SDK_INT>=21) getWindow().setStatusBarColor(STATUSBAR); if(fab!=null) fab.setBackground(fabGradient()); }
    EditText fieldInk(LinearLayout l,String hint,String val){ EditText e=field(l,hint,val); e.setTextColor(INK); e.setHintTextColor(SUB); return e; }

    // ===== v1.4 helpers =====
    static final String[] WDAYS={"شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه"};
    static int toMin(String hhmm){ try{ String[] p=hhmm.trim().split(":"); return Integer.parseInt(p[0])*60+Integer.parseInt(p[1]); }catch(Exception e){ return 0; } }
    static String toTime(int m){ m=((m%1440)+1440)%1440; return String.format("%02d:%02d",m/60,m%60); }
    static String addDays(String iso,int n){ try{ String[] p=iso.split("-"); Calendar c=Calendar.getInstance(); c.set(Integer.parseInt(p[0]),Integer.parseInt(p[1])-1,Integer.parseInt(p[2])); c.add(Calendar.DAY_OF_YEAR,n); return String.format("%04d-%02d-%02d",c.get(Calendar.YEAR),c.get(Calendar.MONTH)+1,c.get(Calendar.DAY_OF_MONTH)); }catch(Exception e){ return iso; } }
    static int dayDiff(String a,String b){ try{ String[] pa=a.split("-"), pb=b.split("-"); Calendar ca=Calendar.getInstance(); ca.set(Integer.parseInt(pa[0]),Integer.parseInt(pa[1])-1,Integer.parseInt(pa[2]),0,0,0); ca.set(Calendar.MILLISECOND,0); Calendar cb=Calendar.getInstance(); cb.set(Integer.parseInt(pb[0]),Integer.parseInt(pb[1])-1,Integer.parseInt(pb[2]),0,0,0); cb.set(Calendar.MILLISECOND,0); return (int)((cb.getTimeInMillis()-ca.getTimeInMillis())/86400000L); }catch(Exception e){ return -1; } }
    String weekSaturday(){ int[] j=Jalali.fromGregorian(today()); int col=Jalali.weekdayColOfJalali(j[0],j[1],j[2]); return addDays(today(),-col); }
    String weekdayNameOf(String iso){ int[] j=Jalali.fromGregorian(iso); return WDAYS[Jalali.weekdayColOfJalali(j[0],j[1],j[2])]; }
    static int prioRank(String p){ if("Critical".equals(p)) return 0; if("High".equals(p)) return 1; if("Medium".equals(p)) return 2; return 3; }

    // ===== v1.4: AI SCHEDULE BUILDER (offline, rule-based, confirm-before-apply) =====
    static class AiBlock{ String date,title,start,end; long taskId; String category=""; boolean overlap=false, past=false; }
    final ArrayList<AiBlock> aiPreview=new ArrayList<>();
    int aiLeftover=0;
    void showAiBuilder(){ currentSection=15; updateNav(tabFor(currentSection)); setFab(false); clear();
        sectionLabel("دستیار هوشمند — ساخت برنامه");
        LinearLayout form=card();
        cardTv(form,"زمان‌های آزاد و تنظیمات برنامه‌ریزی",15,INK,true);
        EditText eStart=fieldInk(form,"ساعت شروع روزانه HH:mm","16:00");
        EditText eBudget=fieldInk(form,"بودجه مطالعه/کار روزانه (دقیقه)","180");
        EditText eBlock=fieldInk(form,"مدت هر بلوک (دقیقه)","50");
        EditText eBreak=fieldInk(form,"استراحت بین بلوک‌ها (دقیقه)","10");
        CheckBox cbTasks=new CheckBox(this); cbTasks.setText("وظایف انجام‌نشده"); cbTasks.setChecked(true); cbTasks.setTextColor(INK); form.addView(cbTasks);
        CheckBox cbStudy=new CheckBox(this); cbStudy.setText("دروس (مطالعه چرخشی)"); cbStudy.setChecked(true); cbStudy.setTextColor(INK); form.addView(cbStudy);
        cardTv(form,"برنامه فقط به‌صورت پیشنهاد ساخته می‌شود و بدون تأیید شما چیزی ذخیره نمی‌شود.",12,SUB,false);
        styledBtn("ساخت پیشنهاد برنامه",true,v->{
            int budget=180, block=50, brk=10;
            try{ budget=Integer.parseInt(normDigitsStrict(eBudget.getText().toString())); }catch(Exception e){}
            try{ block=Integer.parseInt(normDigitsStrict(eBlock.getText().toString())); }catch(Exception e){}
            try{ brk=Integer.parseInt(normDigitsStrict(eBreak.getText().toString())); }catch(Exception e){}
            buildAiPreview(normDigitsStrict(eStart.getText().toString()),budget,block,brk,cbTasks.isChecked(),cbStudy.isChecked());
        });
    }
    void buildAiPreview(String startStr,int budget,int block,int brk,boolean incTasks,boolean incStudy){
        if(!incTasks&&!incStudy){ Toast.makeText(this,"حداقل یکی از گزینه‌های وظایف یا دروس را فعال کنید",Toast.LENGTH_LONG).show(); return; }
        if(block<=0) block=50; if(budget<=0) budget=180; if(brk<0) brk=0;
        ArrayList<String[]> tq=new ArrayList<>();
        if(incTasks){ Cursor c=db.rawQuery("SELECT id,title,deadline,priority FROM tasks WHERE is_done=0",null);
            ArrayList<String[]> rows=new ArrayList<>();
            while(c.moveToNext()) rows.add(new String[]{""+c.getLong(0),c.getString(1),c.getString(2),c.getString(3)});
            c.close();
            final String td=today();
            rows.sort((a,b)->{ boolean oa=a[2]!=null&&!a[2].isEmpty()&&a[2].compareTo(td)<0; boolean ob=b[2]!=null&&!b[2].isEmpty()&&b[2].compareTo(td)<0;
                if(oa!=ob) return oa?-1:1; int pa=prioRank(a[3]), pb=prioRank(b[3]); if(pa!=pb) return pa-pb;
                String da=(a[2]==null||a[2].isEmpty())?"9999-99-99":a[2]; String dbq=(b[2]==null||b[2].isEmpty())?"9999-99-99":b[2]; return da.compareTo(dbq); });
            tq.addAll(rows);
        }
        ArrayList<String> sq=new ArrayList<>();
        if(incStudy){ Cursor c=db.rawQuery("SELECT name FROM subjects ORDER BY name",null); ArrayList<String> subs=new ArrayList<>(); while(c.moveToNext()) subs.add(c.getString(0)); c.close();
            for(int rep=0;rep<2;rep++) for(String s: subs) sq.add("مطالعه: "+s); }
        ArrayList<AiBlock> proto=new ArrayList<>();
        int ti=0, si=0; boolean turnTask=!tq.isEmpty();
        while(ti<tq.size()||si<sq.size()){
            boolean did=false;
            if(turnTask){ if(ti<tq.size()){ AiBlock b=new AiBlock(); b.taskId=Long.parseLong(tq.get(ti)[0]); b.title=tq.get(ti)[1]; proto.add(b); ti++; did=true; } }
            else { if(si<sq.size()){ AiBlock b=new AiBlock(); b.taskId=0; b.title=sq.get(si); proto.add(b); si++; did=true; } }
            if(!did){ if(ti<tq.size()){ AiBlock b=new AiBlock(); b.taskId=Long.parseLong(tq.get(ti)[0]); b.title=tq.get(ti)[1]; proto.add(b); ti++; } else if(si<sq.size()){ AiBlock b=new AiBlock(); b.taskId=0; b.title=sq.get(si); proto.add(b); si++; } }
            turnTask=!turnTask;
        }
        aiPreview.clear();
        int startMin=toMin(startStr);
        Calendar now=Calendar.getInstance(); int nowMin=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);
        String day=(nowMin<=startMin)? today() : addDays(today(),1);
        int idx=0, daysUsed=0;
        while(idx<proto.size()&&daysUsed<14){
            int cursor=startMin, left=budget;
            while(idx<proto.size()&&left>=block&&cursor+block<=1439){
                AiBlock b=proto.get(idx++); b.date=day; b.start=toTime(cursor); b.end=toTime(cursor+block); aiPreview.add(b);
                cursor+=block+brk; left-=block;
            }
            day=addDays(day,1); daysUsed++;
        }
        aiLeftover=proto.size()-aiPreview.size();
        if(aiPreview.isEmpty()){ Toast.makeText(this,"بلوکی برای پیشنهاد ساخته نشد؛ بودجه یا ساعت شروع را بررسی کنید",Toast.LENGTH_LONG).show(); return; }
        showAiPreview();
    }
    void showAiPreview(){ currentSection=15; updateNav(tabFor(currentSection)); setFab(false); clear();
        sectionLabel("پیش‌نمایش پیشنهاد برنامه");
        String curDay="";
        for(AiBlock b: aiPreview){ if(!b.date.equals(curDay)){ curDay=b.date; sectionLabel(weekdayNameOf(b.date)+" "+Jalali.formatGregorian(b.date)); }
            chatRow(b.title,"بلوک "+(b.taskId>0?"وظیفه":"مطالعه"),b.start+"–"+b.end,null); }
        if(aiLeftover>0) tv(aiLeftover+" مورد به‌علت سقف ۱۴ روز در این پیشنهاد جا نشد.",12,SUB,false);
        tv("با تأیید، این بلوک‌ها در «برنامه روزانه» ساخته می‌شوند و برای هرکدام ۱۵ دقیقه زودتر یک یادآوری ساخته می‌شود. بعداً می‌توانید همه را ویرایش یا حذف کنید.",12,SUB,false);
        styledBtn("تأیید و ساخت برنامه + یادآوری‌ها",true,v->confirmAi());
        styledBtn("انصراف",false,v->{ aiPreview.clear(); showAiBuilder(); });
    }
    int applyBlocks(java.util.List<AiBlock> blocks){
        int n=0;
        java.util.HashMap<String,Integer> lastEndByDate=new java.util.HashMap<>();
        for(AiBlock b: blocks){
            ContentValues cv=new ContentValues(); cv.put("date",b.date); cv.put("start_time",b.start); cv.put("end_time",b.end); cv.put("title",b.title); cv.put("is_done",0); cv.put("task_id",b.taskId); cv.put("category",b.category==null?"":b.category); db.insert("daily_plan",null,cv);
            createBlockReminder(b.date,b.start,b.title);
            int em=toMin(b.end); Integer cur=lastEndByDate.get(b.date); if(cur==null||em>cur) lastEndByDate.put(b.date,em);
            n++;
        }
        // v1.7: ONE end-of-day report reminder (kind='report') per date — at the latest
        // block end + 15 min, but not earlier than 22:30. ReminderReceiver turns it into
        // «گزارش امروز: X از Y برنامه انجام شد (Z٪)» when it fires.
        for(java.util.Map.Entry<String,Integer> en: lastEndByDate.entrySet()){
            try{ int repMin=Math.min(1439,Math.max(en.getValue()+15,22*60+30));
                String[] dp2=en.getKey().split("-"); Calendar cal=Calendar.getInstance(); cal.set(Integer.parseInt(dp2[0]),Integer.parseInt(dp2[1])-1,Integer.parseInt(dp2[2]),repMin/60,repMin%60,0); long when=cal.getTimeInMillis();
                ContentValues rv=new ContentValues(); rv.put("title","گزارش عملکرد روز"); rv.put("trigger_millis",when);
                rv.put("trigger_text",String.format("%04d-%02d-%02d %02d:%02d",cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1,cal.get(Calendar.DAY_OF_MONTH),cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE))); rv.put("is_active",1); rv.put("mode","notif"); rv.put("kind","report");
                long rid=db.insert("reminders",null,rv); ReminderReceiver.schedule(this,rid,"گزارش عملکرد روز",when,null,"notif","report");
            }catch(Exception e){}
        }
        return n;
    }
    void confirmAi(){
        int n=applyBlocks(aiPreview);
        aiPreview.clear();
        Toast.makeText(this,n+" بلوک و "+n+" یادآوری ساخته شد",Toast.LENGTH_LONG).show();
        go(16);
    }

    // ===== WEEKLY TIMETABLE (class-schedule chart, full week on one screen) =====
    void showTimetable(){ currentSection=16; updateNav(tabFor(currentSection)); setFab(false); clear();
        String sat=weekSaturday(); String fri=addDays(sat,6);
        int tot=count("SELECT COUNT(*) FROM daily_plan WHERE date>=? AND date<=?",new String[]{sat,fri});
        int dn=count("SELECT COUNT(*) FROM daily_plan WHERE date>=? AND date<=? AND is_done=1",new String[]{sat,fri});
        int pct=tot==0?0:dn*100/tot;
        LinearLayout hero=card(); cardTv(hero,"برنامه هفتگی — "+Jalali.formatGregorian(sat)+" تا "+Jalali.formatGregorian(fri),16,INK,true);
        cardTv(hero,"پیشرفت هفته: "+dn+" از "+tot+" بلوک ("+pct+"٪)",14,SUB,false);
        ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); pb.setMax(100); pb.setProgress(pct);
        if(Build.VERSION.SDK_INT>=21){ pb.setProgressTintList(ColorStateList.valueOf(BLUE)); pb.setProgressBackgroundTintList(ColorStateList.valueOf(DIV)); }
        LinearLayout.LayoutParams plp=new LinearLayout.LayoutParams(-1,dp(10)); plp.setMargins(0,dp(8),0,dp(2)); hero.addView(pb,plp);
        // cellMap value: {id, title, done, count, start, end, date}
        HashMap<String,Object[]> cellMap=new HashMap<>();
        int[] totD=new int[7]; int[] dnD=new int[7];
        Cursor c=db.rawQuery("SELECT id,date,start_time,end_time,title,is_done,category FROM daily_plan WHERE date>=? AND date<=? ORDER BY date,start_time",new String[]{sat,fri});
        while(c.moveToNext()){ String d=c.getString(1); int di=dayDiff(sat,d); if(di<0||di>6) continue; totD[di]++; boolean isDn=c.getInt(5)==1; if(isDn) dnD[di]++;
            String cat=""; try{ cat=c.getString(6); if(cat==null) cat=""; }catch(Exception e){}
            int hr=toMin(c.getString(2))/60; String key=d+"|"+hr; Object[] cur=cellMap.get(key);
            if(cur==null) cellMap.put(key,new Object[]{c.getLong(0),c.getString(4),isDn?"1":"0",1,c.getString(2),c.getString(3),d,cat});
            else cur[3]=(Integer)cur[3]+1;
        } c.close();
        LinearLayout table=new LinearLayout(this); table.setOrientation(LinearLayout.VERTICAL); table.setBackground(rounded(CARD,16)); table.setElevation(dp(2)); table.setPadding(dp(4),dp(6),dp(4),dp(6));
        LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(-1,-2); tlp.setMargins(0,dp(4),0,dp(8)); table.setLayoutParams(tlp);
        content.addView(table);
        LinearLayout hr2=new LinearLayout(this); hr2.setOrientation(LinearLayout.HORIZONTAL); hr2.setGravity(Gravity.CENTER_VERTICAL);
        TextView corner=new TextView(this); corner.setText("ساعت"); corner.setTextSize(9); corner.setTextColor(SUB); corner.setGravity(Gravity.CENTER); hr2.addView(corner,new LinearLayout.LayoutParams(0,-2,0.7f));
        for(int i=0;i<7;i++){ final String fdate=addDays(sat,i); int[] jj=Jalali.fromGregorian(fdate);
            LinearLayout hc=new LinearLayout(this); hc.setOrientation(LinearLayout.VERTICAL); hc.setGravity(Gravity.CENTER); hc.setBackground(rounded(SURF2,10)); hc.setPadding(dp(1),dp(5),dp(1),dp(5));
            TextView w1=new TextView(this); w1.setText(WDAYS[i]); w1.setTextSize(10); w1.setTextColor(INK); w1.setTypeface(Typeface.DEFAULT_BOLD); w1.setGravity(Gravity.CENTER); hc.addView(w1);
            TextView w2=new TextView(this); w2.setText(faDigits(jj[2]+" "+JMONTHS[jj[1]-1])); w2.setTextSize(8); w2.setTextColor(SUB); w2.setGravity(Gravity.CENTER); hc.addView(w2);
            TextView w3=new TextView(this); w3.setText(dnD[i]+"/"+totD[i]); w3.setTextSize(9); w3.setTextColor(BLUE_DARK); w3.setGravity(Gravity.CENTER); hc.addView(w3);
            hc.setOnClickListener(v->{ dailyFocus=fdate; go(3); });
            LinearLayout.LayoutParams hlp=new LinearLayout.LayoutParams(0,-2,1); hlp.setMargins(dp(1),0,dp(1),0); hr2.addView(hc,hlp);
        }
        table.addView(hr2);
        for(int h=6;h<=23;h++){ LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView hl=new TextView(this); hl.setText(toTime(h*60)); hl.setTextSize(9); hl.setTextColor(SUB); hl.setGravity(Gravity.CENTER); row.addView(hl,new LinearLayout.LayoutParams(0,dp(40),0.7f));
            for(int i=0;i<7;i++){ String d=addDays(sat,i); final Object[] cur=cellMap.get(d+"|"+h);
                TextView cell=new TextView(this); cell.setTextSize(9); cell.setGravity(Gravity.CENTER); cell.setMaxLines(2); cell.setEllipsize(android.text.TextUtils.TruncateAt.END); cell.setPadding(dp(1),dp(2),dp(1),dp(2));
                int bgc;
                boolean cellDone=false;
                if(cur==null){ bgc=darkTheme?0xFF101A26:0xFFF7F7F7; cell.setText(""); }
                else { boolean isDn="1".equals(cur[2]); cellDone=isDn; bgc=isDn?(darkTheme?0xFF21402A:0xFFDFF2E0):(darkTheme?0xFF1D3A4A:0xFFD9EEFA);
                    String txt=(isDn?"✓ ":"")+cur[1]; if(txt.length()>7) txt=txt.substring(0,6)+"…"; int cnt=(Integer)cur[3]; if(cnt>1) txt+="+"+(cnt-1);
                    String cat=cur.length>7?(String)cur[7]:""; if(cat!=null&&!cat.isEmpty()) txt+="\n"+cat;
                    cell.setText(txt); cell.setTextColor(INK);
                    if(isDn) cell.setPaintFlags(cell.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
                    cell.setOnClickListener(v->editPlanBlock((Long)cur[0],(String)cur[6],(String)cur[4],(String)cur[5],(String)cur[1],"1".equals(cur[2]),(Integer)cur[3]));
                }
                if(cellDone) cell.setBackground(hatchBg()); else cell.setBackground(rounded(bgc,8));
                LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,dp(40),1); clp.setMargins(dp(1),dp(1),dp(1),dp(1)); row.addView(cell,clp);
            }
            table.addView(row);
        }
        tv("کل هفته در یک صفحه جا می‌شود. روی هر بلوک بزنید تا همان‌جا ویرایشش کنید (عنوان، ساعت، تیک انجام، حذف)؛ روی نام روز بزنید تا برنامه کامل آن روز باز شود.",12,SUB,false);
    }
    void editPlanBlock(long id,String date,String start,String end,String title,boolean done,int cellCount){
        LinearLayout l=dialogForm();
        EditText et=field(l,"عنوان",title); EditText es=field(l,"شروع HH:mm",start); EditText ee=field(l,"پایان HH:mm",end);
        CheckBox cb=new CheckBox(this); cb.setText("انجام شده"); cb.setChecked(done); l.addView(cb);
        if(cellCount>1){ TextView note=new TextView(this); note.setText("در این ساعت "+cellCount+" بلوک هست؛ این‌جا بلوک اول ویرایش می‌شود، بقیه در «برنامه روزانه» این روز هستند."); note.setTextSize(12); l.addView(note); }
        new AlertDialog.Builder(this).setTitle("ویرایش بلوک — "+Jalali.formatGregorian(date)).setView(l)
            .setPositiveButton("ذخیره",(d,w)->{ ContentValues cv=new ContentValues(); cv.put("title",et.getText().toString()); cv.put("start_time",normDigitsStrict(es.getText().toString())); cv.put("end_time",normDigitsStrict(ee.getText().toString())); cv.put("is_done",cb.isChecked()?1:0); db.update("daily_plan",cv,"id=?",new String[]{""+id}); showTimetable(); })
            .setNegativeButton("حذف",(d,w)->{ db.delete("daily_plan","id=?",new String[]{""+id}); showTimetable(); })
            .setNeutralButton("انتقال به فردا",(d,w)->movePlanToTomorrow(id,()->showTimetable())).show();
    }

    // ===== v1.4: EISENHOWER MATRIX =====
    void showEisenhower(){ currentSection=17; updateNav(tabFor(currentSection)); setFab(false); clear();
        sectionLabel("ماتریس آیزنهاور");
        tv("مهم = اولویت Critical یا High • فوری = سررسید امروز، فردا یا عقب‌افتاده. با لمس مربع وضعیت یا خود وظیفه، وضعیت انجام آن عوض می‌شود.",12,SUB,false);
        styledBtn("+ وظیفه جدید",true,v->newEisenhowerTask());
        String tomorrow=addDays(today(),1);
        ArrayList<ArrayList<Object[]>> quads=new ArrayList<>();
        for(int i=0;i<4;i++) quads.add(new ArrayList<>());
        Cursor c=db.rawQuery("SELECT id,title,deadline,priority,is_done FROM tasks",null);
        while(c.moveToNext()){ String pr=c.getString(3); boolean imp="Critical".equals(pr)||"High".equals(pr);
            String dl=c.getString(2); boolean urg=dl!=null&&!dl.isEmpty()&&dl.compareTo(tomorrow)<=0;
            int q=imp?(urg?0:1):(urg?2:3);
            quads.get(q).add(new Object[]{c.getLong(0),c.getString(1),dl,pr,c.getInt(4)});
        } c.close();
        for(ArrayList<Object[]> qq: quads) qq.sort((a,b)->{ int da=(Integer)a[4], dbv=(Integer)b[4]; if(da!=dbv) return da-dbv; String la=(a[2]==null||((String)a[2]).isEmpty())?"9999-99-99":(String)a[2]; String lb=(b[2]==null||((String)b[2]).isEmpty())?"9999-99-99":(String)b[2]; return la.compareTo(lb); });
        String[] qTitles={"مهم و فوری — انجام بده","مهم، غیرفوری — برنامه‌ریزی کن","فوری، غیرمهم — واگذار / سریع انجام بده","نه مهم، نه فوری — حذف / به تعویق"};
        int[] qColors={RED,BLUE,0xFFFF9800,0xFF9E9E9E};
        int[][] pairs={{0,1},{2,3}};
        for(int[] pair: pairs){ LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            for(int q: pair){ final int fq=q;
                LinearLayout quad=new LinearLayout(this); quad.setOrientation(LinearLayout.VERTICAL); GradientDrawable qbg=rounded(CARD,16); qbg.setStroke(dp(1),blend(CARD,qColors[q],0.45f)); quad.setBackground(qbg); quad.setElevation(dp(2)); quad.setPadding(dp(8),dp(8),dp(8),dp(8));
                TextView hd=new TextView(this); hd.setText(qTitles[q]+" ("+quads.get(q).size()+")"); hd.setTextSize(12); hd.setTextColor(Color.WHITE); hd.setTypeface(Typeface.DEFAULT_BOLD); hd.setGravity(Gravity.CENTER); hd.setBackground(rounded(qColors[q],10)); hd.setPadding(dp(4),dp(7),dp(4),dp(7)); quad.addView(hd);
                if(quads.get(q).isEmpty()){ TextView em=new TextView(this); em.setText("—"); em.setTextSize(11); em.setTextColor(SUB); em.setGravity(Gravity.CENTER); em.setPadding(0,dp(8),0,dp(4)); quad.addView(em); }
                int tix=0; for(Object[] t: quads.get(q)){ final long tid=(Long)t[0]; final int tdn=(Integer)t[4]; final String tdl=(String)t[2];
                    LinearLayout trow=new LinearLayout(this); trow.setOrientation(LinearLayout.HORIZONTAL); trow.setGravity(Gravity.CENTER_VERTICAL); trow.setPadding(0,dp(3),0,dp(3));
                    trow.addView(statusBox(tdn==1,tdl,v->{ ContentValues cv=new ContentValues(); cv.put("is_done",tdn==1?0:1); db.update("tasks",cv,"id=?",new String[]{""+tid}); showEisenhower(); }));
                    TextView tt=new TextView(this); tt.setText(""+t[1]); tt.setTextSize(12); tt.setTextColor(tdn==1?SUB:INK); tt.setMaxLines(2); tt.setEllipsize(android.text.TextUtils.TruncateAt.END); tt.setPadding(dp(2),dp(4),dp(2),dp(4));
                    doneStyle(tt,trow,tdn==1);
                    tt.setOnClickListener(v->{ ContentValues cv=new ContentValues(); cv.put("is_done",tdn==1?0:1); db.update("tasks",cv,"id=?",new String[]{""+tid}); showEisenhower(); });
                    trow.addView(tt,new LinearLayout.LayoutParams(0,-2,1));
                    if(tix>0) quad.addView(hairline());
                    tix++;
                    quad.addView(trow);
                }
                LinearLayout.LayoutParams qlp=new LinearLayout.LayoutParams(0,-2,1); qlp.setMargins(dp(3),dp(4),dp(3),dp(4)); row.addView(quad,qlp);
            }
            content.addView(row);
        }
    }


    // ===== v1.5: RINGTONE PICKER =====
    void collectRingtones(java.util.ArrayList<String> names, java.util.ArrayList<String> uris, int type){
        try{ android.media.RingtoneManager rm=new android.media.RingtoneManager(this); rm.setType(type); Cursor rc=rm.getCursor();
            for(int i=0;i<rc.getCount();i++){ try{ android.media.Ringtone r=rm.getRingtone(i); String u=rm.getRingtoneUri(i).toString(); if(!uris.contains(u)){ uris.add(u); names.add(r.getTitle(this)); } }catch(Exception e){} }
            rc.close(); }catch(Exception e){}
    }
    void pickRingtone(String currentUri, java.util.function.Consumer<String> cb){
        java.util.ArrayList<String> names=new java.util.ArrayList<>(); java.util.ArrayList<String> uris=new java.util.ArrayList<>();
        names.add("پیش‌فرض"); uris.add("");
        collectRingtones(names,uris,android.media.RingtoneManager.TYPE_ALARM);
        collectRingtones(names,uris,android.media.RingtoneManager.TYPE_NOTIFICATION);
        int sel=0; if(currentUri!=null&&!currentUri.isEmpty()){ int ix=uris.indexOf(currentUri); if(ix>=0) sel=ix; }
        new AlertDialog.Builder(this).setTitle("صدای زنگ").setSingleChoiceItems(names.toArray(new String[0]),sel,(d,w)->{ cb.accept(uris.get(w)); d.dismiss(); }).setNegativeButton("لغو",null).show();
    }
    String ringName(String uri){ if(uri==null||uri.isEmpty()) return "پیش‌فرض"; try{ return android.media.RingtoneManager.getRingtone(this,android.net.Uri.parse(uri)).getTitle(this); }catch(Exception e){ return "صدای انتخاب‌شده"; } }

    // ===== v1.5: ADMIN PANEL (on-device stats) =====
    void showAdminPanel(){
        long sid=sessionId(); if(sid<=0) return;
        try{ db.execSQL("UPDATE accounts SET role='admin' WHERE lower(email)=lower(?)",new Object[]{ADMIN_EMAIL}); }catch(Exception e){}
        Cursor c=db.rawQuery("SELECT role FROM accounts WHERE id=?",new String[]{""+sid});
        if(!c.moveToFirst()){ c.close(); return; }
        String role=c.getString(0); c.close();
        if(!"admin".equals(role)) return;
        sectionLabel("پنل ادمین — آمار روی این دستگاه");
        LinearLayout card=card();
        cardTv(card,"حساب‌های روی این دستگاه: "+count("SELECT COUNT(*) FROM accounts",null),14,INK,false);
        card.addView(hairline());
        cardTv(card,"وظایف: "+count("SELECT COUNT(*) FROM tasks",null)+"   •   یادآوری‌های فعال: "+count("SELECT COUNT(*) FROM reminders WHERE is_active=1",null),14,INK,false);
        card.addView(hairline());
        cardTv(card,"مجموع مطالعه: "+count("SELECT COALESCE(SUM(minutes),0) FROM study_sessions",null)+" دقیقه",14,INK,false);
        Cursor a=db.rawQuery("SELECT name,email,phone,role,created_at FROM accounts ORDER BY id",null);
        while(a.moveToNext()){ String contact=(a.getString(1)!=null&&!a.getString(1).isEmpty())?a.getString(1):(a.getString(2)==null?"":a.getString(2));
            chatRow(a.getString(0),contact+" • "+("admin".equals(a.getString(3))?"ادمین":"کاربر"),a.getString(4)==null?"":a.getString(4),null); }
        a.close();
    }

    // ===== v1.5: EISENHOWER quick add =====
    void newEisenhowerTask(){
        LinearLayout l=dialogForm();
        EditText et=field(l,"عنوان وظیفه",null);
        final String[] prHolder={"Medium"};
        Button prBtn=new Button(this); prBtn.setText("اولویت: Medium"); prBtn.setAllCaps(false);
        prBtn.setOnClickListener(v->{ String[] opts={"Critical","High","Medium","Low"}; new AlertDialog.Builder(this).setTitle("اولویت").setItems(opts,(d,w)->{ prHolder[0]=opts[w]; prBtn.setText("اولویت: "+opts[w]); }).show(); });
        l.addView(prBtn);
        new AlertDialog.Builder(this).setTitle("وظیفه جدید — سررسید: امروز").setView(l).setPositiveButton("ذخیره",(d,w)->{ String t=et.getText().toString().trim(); if(t.isEmpty()){ Toast.makeText(this,"عنوان را وارد کنید",Toast.LENGTH_SHORT).show(); return; }
            ContentValues cv=new ContentValues(); cv.put("title",t); cv.put("description",""); cv.put("deadline",today()); cv.put("priority",prHolder[0]); cv.put("project_id",0); cv.put("is_done",0); cv.put("created_at",today()); db.insert("tasks",null,cv); showEisenhower(); }).setNegativeButton("لغو",null).show();
    }

    // ===== v2.4: optional, real on-device LiteRT-LM model =====
    void maybeAskAiModelPreference(){
        if("chosen".equals(getSetting("ai_model_setup_state"))) return;
        new AlertDialog.Builder(this)
            .setTitle("دستیار هوشمند آفلاین")
            .setMessage("می‌خواهید مدل زبانی هوش مصنوعی (حدود ۵۸۵ مگابایت) را دانلود کنید؟\n\nدر صورت رد کردن، برنامه و دستیار پایه بدون اینترنت کار می‌کنند. مدل زبانی اختیاری است و بعداً از تنظیمات نیز قابل دانلود خواهد بود. برای دانلود، اینترنت و پذیرش شرایط مجوز Gemma لازم است.")
            .setPositiveButton("فعلاً بدون دانلود",(d,w)->{ setSetting("ai_model_setup_state","chosen"); setSetting("ai_model_preference","offline_only"); })
            .setNegativeButton("دانلود مدل آفلاین",(d,w)->{ setSetting("ai_model_setup_state","chosen"); beginAiModelDownload(); })
            .setCancelable(false).show();
    }

    void showAiModelPreferenceDialog(){
        boolean ready=AiModelDownloader.isModelReady(this);
        String status=ready?"مدل زبانی آفلاین نصب و آماده بررسی است.":"مدل زبانی نصب نیست. دستیار پایه همچنان آفلاین و قابل استفاده است.";
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle("مدل هوش مصنوعی آفلاین").setMessage(status+"\n\nمدل Gemma 3 1B با حجم تقریبی ۵۸۵ مگابایت دانلود می‌شود. دانلود اختیاری است و فایل در فضای خصوصی برنامه ذخیره می‌شود.");
        if(ready) b.setPositiveButton("حذف مدل دانلودشده",(d,w)->{ LocalLlm.close(); AiModelDownloader.deleteModel(this); setSetting("ai_model_preference","offline_only"); Toast.makeText(this,"مدل آفلاین حذف شد.",Toast.LENGTH_SHORT).show(); });
        else b.setPositiveButton("دانلود مدل",(d,w)->beginAiModelDownload());
        b.setNegativeButton("فقط حالت پایه آفلاین",(d,w)->setSetting("ai_model_preference","offline_only"));
        b.setNeutralButton("بستن",null).show();
    }

    void beginAiModelDownload(){
        new AlertDialog.Builder(this).setTitle("شرایط استفاده از مدل Gemma")
            .setMessage("مدل از مخزن عمومی Hugging Face دریافت می‌شود. با دانلود، شرایط مجوز Gemma و سیاست استفاده ممنوع آن را می‌پذیرید. حجم تقریبی ۵۸۵ مگابایت است. فضای خالی کافی و اتصال پایدار اینترنت لازم است. فایل پس از دانلود با SHA-256 اعتبارسنجی می‌شود.")
            .setNegativeButton("انصراف",(d,w)->setSetting("ai_model_preference","offline_only"))
            .setPositiveButton("می‌پذیرم و دانلود کن",(d,w)->startAiModelDownload()).show();
    }

    void startAiModelDownload(){
        android.app.ProgressDialog progress=new android.app.ProgressDialog(this);
        progress.setTitle("دانلود مدل هوش مصنوعی"); progress.setMessage("در حال اتصال..."); progress.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        progress.setMax(100); progress.setProgress(0); progress.setCancelable(false); progress.setButton(android.app.ProgressDialog.BUTTON_NEGATIVE,"بستن",(d,w)->{}); progress.show();
        AiModelDownloader.download(this,new AiModelDownloader.Listener(){
            @Override public void onProgress(int percent,long downloaded,long total){
                if(isFinishing()) return; progress.setProgress(percent);
                progress.setMessage(String.format(Locale.US,"%d%%  •  %.1f / %.1f MB",percent,downloaded/1048576.0,total/1048576.0));
            }
            @Override public void onComplete(File model){
                if(progress.isShowing()) progress.dismiss(); setSetting("ai_model_preference","offline_llm"); setSetting("ai_model_setup_state","chosen");
                Toast.makeText(MainActivity.this,"مدل با موفقیت دانلود و اعتبارسنجی شد.",Toast.LENGTH_LONG).show();
            }
            @Override public void onError(String message){
                if(progress.isShowing()) progress.dismiss(); setSetting("ai_model_preference","offline_only");
                new AlertDialog.Builder(MainActivity.this).setTitle("دانلود ناموفق بود").setMessage(message+"\n\nفایل ناقص برای اجرا پذیرفته نمی‌شود. می‌توانید دوباره تلاش کنید؛ دانلود ناقص در صورت پشتیبانی سرور ادامه داده می‌شود.")
                    .setPositiveButton("تلاش دوباره",(d,w)->startAiModelDownload()).setNegativeButton("فعلاً نه",null).show();
            }
        });
    }

    void sendToLocalAi(String userMessage){
        final StringBuilder answer=new StringBuilder();
        chatLog.add(new String[]{"ai","در حال پردازش روی گوشی…"});
        final int placeholder=chatLog.size()-1;
        String modelPrompt = "Interpret the user's request. Follow the MODIRA protocol. Current Jalali date is " + Jalali.todayJalali() + ". User message: \"" + userMessage + "\"";
        LocalLlm.generate(this,modelPrompt,new AiResponseCallback(){
            @Override public void onToken(String token){
                runOnUiThread(()->{
                    answer.append(token);
                    if(placeholder>=0&&placeholder<chatLog.size()) chatLog.set(placeholder,new String[]{"ai",answer.toString()});
                    if(currentSection==15) showAiChat();
                });
            }
            @Override public void onComplete(){
                runOnUiThread(()->{
                    String result=answer.toString().trim();
                    if(placeholder>=0&&placeholder<chatLog.size()) chatLog.remove(placeholder);
                    if(result.startsWith("DELETE_RANGE:")){
                        String[] parts=result.substring("DELETE_RANGE:".length()).trim().split("\\|");
                        if(parts.length==2){
                            try{
                                pendingChatDeleteFrom=dateForStorage(parts[0].trim());
                                pendingChatDeleteTo=dateForStorage(parts[1].trim());
                                chatLog.add(new String[]{"ai","بازه حذف تشخیص داده شد: "+Jalali.formatGregorian(pendingChatDeleteFrom)+" تا "+Jalali.formatGregorian(pendingChatDeleteTo)+". برای اجرای حذف، دکمه تأیید را بزن."});
                            } catch(Exception ex){ chatLog.add(new String[]{"ai","تاریخ‌های درخواست حذف معتبر نیستند؛ لطفاً بازه را دقیق‌تر بنویس."}); }
                        } else chatLog.add(new String[]{"ai","بازه حذف کامل تشخیص داده نشد؛ لطفاً تاریخ شروع و پایان را مشخص کن."});
                    } else if(result.startsWith("CREATE_PLAN")){
                        String schedule=result.substring("CREATE_PLAN".length()).trim();
                        if(schedule.isEmpty()) chatLog.add(new String[]{"ai","برای ساخت برنامه، تاریخ و ساعت شروع و پایان هر فعالیت را مشخص کن."});
                        else handleChatMessage(normalizeImportedSchedule(schedule));
                    } else if(result.startsWith("QUESTION:")) chatLog.add(new String[]{"ai",result.substring("QUESTION:".length()).trim()});
                    else if(result.startsWith("CHAT:")) chatLog.add(new String[]{"ai",result.substring("CHAT:".length()).trim()});
                    else chatLog.add(new String[]{"ai",result.isEmpty()?"پاسخی دریافت نشد.":result});
                    if(currentSection==15) showAiChat();
                });
            }
            @Override public void onError(String message){
                runOnUiThread(()->{
                    if(placeholder>=0&&placeholder<chatLog.size()) chatLog.set(placeholder,new String[]{"ai","اجرای مدل آفلاین ناموفق بود: "+message+"\nدستیار پایه همچنان در دسترس است."});
                    if(currentSection==15) showAiChat();
                });
            }
        });
    }

    // ===== v1.5: AI CHAT (prompt-style, offline rule-based parser) =====
    final java.util.ArrayList<String[]> chatLog=new java.util.ArrayList<>();
    final java.util.ArrayList<AiBlock> chatPending=new java.util.ArrayList<>();
    String pendingChatDeleteFrom=null, pendingChatDeleteTo=null;
    boolean chatGreeted=false;
    void showAiChat(){ currentSection=15; updateNav(tabFor(currentSection)); setFab(false); clear();
        maybeAskAiModelPreference();
        sectionLabel("گفت‌وگو با دستیار");
        styledBtn("ساخت خودکار از وظایف و درس‌ها",false,v->showAiBuilder());
        styledBtn("مشاهده در برنامه هفتگی",false,v->go(16));
        styledBtn("واردکردن برنامه از Word / Excel / متن",false,v->{ Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT); pick.addCategory(Intent.CATEGORY_OPENABLE); pick.setType("*/*"); pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/vnd.openxmlformats-officedocument.wordprocessingml.document","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","application/msword","application/vnd.ms-excel","text/plain","text/csv"}); startActivityForResult(pick,REQ_AI_FILE); });
        if(!chatGreeted){ chatGreeted=true;
            chatLog.add(new String[]{"ai","سلام! من دستیار مدیرا هستم. برنامه یک یا چند روز را برایم بنویس تا بلوک‌ها و یادآوری‌هایش را بسازم.\nقالب قابل قبول:\n• بالای هر گروه یک خط تاریخ: «چهارشنبه ۱۸ آذر ۱۴۰۵» (یا «فردا» یا «شنبه»)\n• هر کار در یک خط جدا با بازه زمانی: «۱. ساعت ۰۸:۰۰ تا ۱۱:۰۰ — مطالعه کنترل خطی و حل تمرین.»\n• یا ساعت شروع + مدت: «امروز ساعت ۲۰ به مدت ۱ ساعت ورزش»\nخط‌هایی که ساعت ندارند (توضیح، سلام، تنظیمات و…) خوانده نمی‌شوند و در جواب بهت می‌گویم کدام خط‌ها رد شدند. عنوان هر کار دقیقاً با همان کلمات و فاصله‌های خودت ذخیره می‌شود."});
        }
        for(String[] m: chatLog) addBubble(m[0],m[1]);
        if(!chatPending.isEmpty()){
            styledBtn("تأیید و ساخت ("+chatPending.size()+" بلوک)",true,v->confirmChat());
            styledBtn("لغو",false,v->{ chatPending.clear(); chatLog.add(new String[]{"ai","باشه، لغو شد. هر وقت خواستی دوباره بنویس."}); showAiChat(); });
        }
        if(pendingChatDeleteFrom!=null){
            styledBtn("بررسی و تأیید حذف اطلاعات",true,v->{ String f=pendingChatDeleteFrom,t=pendingChatDeleteTo; pendingChatDeleteFrom=null; pendingChatDeleteTo=null; confirmRangeDelete(f,t); });
            styledBtn("لغو درخواست حذف",false,v->{ pendingChatDeleteFrom=null; pendingChatDeleteTo=null; chatLog.add(new String[]{"ai","درخواست حذف لغو شد."}); showAiChat(); });
        }
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2); rlp.setMargins(0,dp(10),0,dp(4)); row.setLayoutParams(rlp);
        EditText input=quickField("پیام خود را بنویسید…"); input.setSingleLine(false);
        row.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        TextView send=new TextView(this); send.setText("ارسال"); send.setTextSize(14); send.setTextColor(Color.WHITE); send.setGravity(Gravity.CENTER); send.setBackground(rounded(BLUE,20)); send.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-2,-2); slp.setMargins(dp(8),0,0,0); send.setLayoutParams(slp);
        send.setOnClickListener(v->{ String msg=input.getText().toString().trim(); if(msg.isEmpty()) return; chatLog.add(new String[]{"user",msg});
            boolean destructive=msg.contains("حذف")||msg.contains("پاک کن")||msg.contains("پاک‌کن")||msg.contains("ریست");
            if(destructive && !AiModelDownloader.isModelReady(this)){ handleChatMessage(msg); showAiChat(); }
            else if(AiModelDownloader.isModelReady(this)) sendToLocalAi(msg);
            else { handleChatMessage(msg); showAiChat(); }
        });
        row.addView(send); content.addView(row);
    }
    void addBubble(String role,String text){
        boolean user="user".equals(role);
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp=new LinearLayout.LayoutParams(-1,-2); rlp.setMargins(0,dp(3),0,dp(3)); row.setLayoutParams(rlp);
        TextView b=new TextView(this); b.setText(text); b.setTextSize(14); b.setTextColor(user?Color.WHITE:INK); b.setBackground(rounded(user?BLUE:CARD,14)); b.setPadding(dp(12),dp(9),dp(12),dp(9)); b.setElevation(dp(1));
        LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(0,-2,3);
        View spacer=new View(this); LinearLayout.LayoutParams spl=new LinearLayout.LayoutParams(0,1,1);
        if(user){ row.addView(b,blp); row.addView(spacer,spl); } else { row.addView(spacer,spl); row.addView(b,blp); }
        content.addView(row);
    }
    String normalizeImportedSchedule(String source){
        StringBuilder out=new StringBuilder();
        for(String row:source.split("\\r?\\n")){
            String line=row.trim(); if(line.isEmpty()) continue;
            if(!line.contains("|")){ out.append(line).append('\n'); continue; }
            String[] cells=line.split("\\s*\\|\\s*"); String date=null,start=null,end=null; java.util.ArrayList<String> title=new java.util.ArrayList<>();
            for(String cell:cells){ String n=normDigitsText(cell).trim();
                if(date==null){ String found=findLineDate(n); if(found!=null){ date=found; continue; } }
                java.util.regex.Matcher tm=java.util.regex.Pattern.compile("^(?:ساعت\\s*)?(\\d{1,2})(?::(\\d{2}))?$").matcher(n);
                if(tm.matches()){ String t=String.format(Locale.US,"%02d:%02d",Integer.parseInt(tm.group(1)),tm.group(2)==null?0:Integer.parseInt(tm.group(2))); if(start==null) start=t; else if(end==null) end=t; else title.add(cell); continue; }
                if(n.matches("\\d{1,2}:\\d{2}")){ if(start==null) start=n; else if(end==null) end=n; else title.add(cell); continue; }
                if(!n.matches("(?i)(date|تاریخ|start|شروع|end|پایان|title|عنوان|task|وظیفه|activity|فعالیت)")) title.add(cell);
            }
            if(start!=null&&end!=null&&!title.isEmpty()){
                if(date!=null) out.append(Jalali.formatGregorian(date)).append('\n');
                out.append(start).append(" تا ").append(end).append(" — ").append(android.text.TextUtils.join(" ",title)).append('\n');
            }else out.append(line).append('\n');
        }
        return out.toString();
    }
    // ===== v1.7: AI CHAT PARSER (whole-message, context-aware) =====
    // Rules: a DATE HEADER line sets the current date for the items that follow and is
    // never a task. A TASK line MUST contain a time range (H:MM تا H:MM) or a single time
    // plus «به مدت N ساعت/دقیقه». Lines without a time are NOT tasks (greetings,
    // instructions, settings bullets, closing paragraphs) — they are counted and reported.
    // A line containing «تنظیمات» or ending with ':' switches ignore-mode ON for the rest
    // of the message. Matching runs on normDigitsText (digits only), while titles are cut
    // out of the ORIGINAL line so the user's exact words, spaces and ZWNJ are preserved.
    final java.util.ArrayList<String> chatSkipped=new java.util.ArrayList<>();
    static final String[] WEEKDAY_NAMES={"شنبه","یکشنبه","دوشنبه","سه‌شنبه","سهشنبه","چهارشنبه","پنجشنبه","جمعه"};
    static int weekdayCol(String name){ if("شنبه".equals(name)) return 0; if("یکشنبه".equals(name)) return 1; if("دوشنبه".equals(name)) return 2; if("سه‌شنبه".equals(name)||"سهشنبه".equals(name)) return 3; if("چهارشنبه".equals(name)) return 4; if("پنجشنبه".equals(name)) return 5; return 6; }
    void handleChatMessage(String msg){
        chatPending.clear(); chatSkipped.clear();
        if(msg.contains("حذف")||msg.contains("پاک کن")||msg.contains("پاک‌کن")){
            String normalized=normDigitsText(msg); String from=null,to=null;
            if(normalized.contains("امروز")){ from=today(); to=today(); }
            else if(normalized.contains("فردا")){ from=addDays(today(),1); to=from; }
            else if(normalized.contains("هفته")){ from=weekSaturday(); to=addDays(from,6); }
            else if(normalized.contains("ماه")){ int[] jy=Jalali.fromGregorian(today()); from=Jalali.gregorianOf(jy[0],jy[1],1); to=Jalali.gregorianOf(jy[0],jy[1],Jalali.daysInJalaliMonth(jy[0],jy[1])); }
            if(from!=null){ pendingChatDeleteFrom=from; pendingChatDeleteTo=to; chatLog.add(new String[]{"ai","درخواست حذف اطلاعات از "+from+" تا "+to+" تشخیص داده شد. برای جلوگیری از حذف اشتباهی، دکمه بررسی و تأیید حذف را بزن."}); return; }
        }
        String currentDate=today();
        boolean ignoreMode=false;
        for(String rawLine: msg.split("\n")){
            String line=rawLine.trim();
            if(line.isEmpty()) continue;
            String norm=normDigitsText(line).trim();
            if(!ignoreMode&&(norm.contains("تنظیمات")||norm.endsWith(":")||norm.endsWith("："))){ ignoreMode=true; chatSkipped.add(line); continue; }
            if(ignoreMode){ chatSkipped.add(line); continue; }
            String headerDate=parseDateHeader(norm);
            if(headerDate!=null){ currentDate=headerDate; continue; }
            AiBlock b=parseTaskLine(line,norm,currentDate);
            if(b==null){ chatSkipped.add(line); continue; }
            b.overlap=hasOverlap(b);
            chatPending.add(b);
        }
        if(chatPending.isEmpty()){
            StringBuilder sb=new StringBuilder("بلوکی پیدا نکردم. هر کار باید یک بازه زمانی داشته باشد؛ مثلاً: «ساعت ۹ تا ۱۱ — مطالعه کنترل خطی». می‌توانی بالای هر گروه از کارها یک خط تاریخ بنویسی، مثل: «چهارشنبه ۱۸ آذر ۱۴۰۵» تا همه کارهای زیرش برای همان روز ثبت شوند.\n");
            appendSkipped(sb);
            chatLog.add(new String[]{"ai",sb.toString()});
            return;
        }
        StringBuilder sb=new StringBuilder("متوجه شدم:\n");
        String curDay="";
        for(AiBlock b: chatPending){ if(!b.date.equals(curDay)){ curDay=b.date; sb.append("📅 ").append(weekdayNameOf(b.date)).append(" ").append(Jalali.formatGregorian(b.date)).append("\n"); }
            sb.append("• ").append(b.title).append(" — ").append(b.start).append(" تا ").append(b.end).append(" [").append(b.category).append("]");
            if(b.overlap) sb.append(" ⚠️ تداخل زمانی");
            if(b.past) sb.append(" (گذشته)");
            sb.append("\n");
        }
        appendSkipped(sb);
        sb.append("اگر درست است «تأیید و ساخت» را بزن تا برنامه و یادآوری‌ها (۱۵ دقیقه زودتر) ساخته شوند؛ بلوک‌های دارای ⚠️ تداخل ساخته نمی‌شوند.");
        chatLog.add(new String[]{"ai",sb.toString()});
    }
    void appendSkipped(StringBuilder sb){
        if(chatSkipped.isEmpty()) return;
        sb.append(chatSkipped.size()).append(" خط خوانده نشد و رد شد (خط بدون ساعت، دستور یا متن توضیحی):\n");
        int n=Math.min(6,chatSkipped.size());
        for(int i=0;i<n;i++){ String l=chatSkipped.get(i); if(l.length()>50) l=l.substring(0,50)+"…"; sb.append("✗ ").append(l).append("\n"); }
        if(chatSkipped.size()>n) sb.append("… و ").append(chatSkipped.size()-n).append(" خط دیگر\n");
    }
    void confirmChat(){
        int overlap=0; java.util.ArrayList<AiBlock> ok=new java.util.ArrayList<>();
        for(AiBlock b: chatPending){ if(b.overlap) overlap++; else ok.add(b); }
        int n=applyBlocks(ok);
        chatPending.clear();
        String text="انجام شد! "+n+" بلوک در برنامه روزانه ساخته شد و برای هرکدام یادآوری ۱۵ دقیقه زودتر ساخته شد.";
        if(overlap>0) text+="\n"+overlap+" مورد به‌علت تداخل زمانی ساخته نشد.";
        text+=" برای هر روز هم یک یادآوری «گزارش عملکرد روز» در پایان روز ساخته شد. می‌توانی از «مشاهده در برنامه هفتگی» ببینی‌شان و در «برنامه روزانه» ویرایششان کنی.";
        chatLog.add(new String[]{"ai",text});
        showAiChat();
    }
    /** Finds an explicit date inside a line (normalized digits): numeric Jalali date,
        «weekday day MONTHNAME year?», امروز/فردا/پس‌فردا, or a weekday name. Null if none. */
    String findLineDate(String norm){
        java.util.regex.Matcher mn=java.util.regex.Pattern.compile("(\\d{4})/(\\d{1,2})/(\\d{1,2})").matcher(norm);
        if(mn.find()){ try{ return Jalali.gregorianOf(Integer.parseInt(mn.group(1)),Integer.parseInt(mn.group(2)),Integer.parseInt(mn.group(3))); }catch(Exception e){} }
        for(int m=0;m<12;m++){ int ix=norm.indexOf(JMONTHS[m]); if(ix<0) continue;
            String before=norm.substring(0,ix); String after=norm.substring(ix+JMONTHS[m].length());
            java.util.regex.Matcher md=java.util.regex.Pattern.compile("(\\d{1,2})\\D*$").matcher(before);
            if(!md.find()) return null;
            int day=Integer.parseInt(md.group(1)); int year;
            java.util.regex.Matcher my=java.util.regex.Pattern.compile("^\\D*(\\d{4})").matcher(after);
            if(my.find()) year=Integer.parseInt(my.group(1)); else { int[] tj=Jalali.fromGregorian(today()); year=tj[0]; }
            try{ return Jalali.gregorianOf(year,m+1,day); }catch(Exception e){ return null; }
        }
        if(norm.contains("پس‌فردا")||norm.contains("پسفردا")) return addDays(today(),2);
        if(norm.contains("فردا")) return addDays(today(),1);
        if(norm.contains("امروز")) return today();
        for(int i=0;i<WEEKDAY_NAMES.length;i++){ if(norm.contains(WEEKDAY_NAMES[i])){ int[] tj=Jalali.fromGregorian(today()); int tc=Jalali.weekdayColOfJalali(tj[0],tj[1],tj[2]); return addDays(today(),(weekdayCol(WEEKDAY_NAMES[i])-tc+7)%7); } }
        return null;
    }
    /** A line is a DATE HEADER only if, after removing weekday/month names, digits and
        punctuation, nothing is left — e.g. «چهارشنبه ۱۸ آذر ۱۴۰۵», «پنجشنبه ۱۹ آذر», a bare
        «1405/9/18», «فردا» alone, or a weekday name alone. Returns its Gregorian date. */
    String parseDateHeader(String norm){
        String s=norm.trim();
        if(s.isEmpty()) return null;
        if(s.equals("امروز")) return today();
        if(s.equals("فردا")) return addDays(today(),1);
        if(s.equals("پس‌فردا")||s.equals("پسفردا")) return addDays(today(),2);
        for(int i=0;i<WEEKDAY_NAMES.length;i++) if(s.equals(WEEKDAY_NAMES[i])){ int[] tj=Jalali.fromGregorian(today()); int tc=Jalali.weekdayColOfJalali(tj[0],tj[1],tj[2]); return addDays(today(),(weekdayCol(WEEKDAY_NAMES[i])-tc+7)%7); }
        String d=findLineDate(s); if(d==null) return null;
        String stripped=s;
        // Longest names first: «شنبه» is a substring of چهارشنبه/پنجشنبه/سه‌شنبه, so it
        // must be stripped only after those have been removed.
        for(String w: new String[]{"سه‌شنبه","چهارشنبه","پنجشنبه","یکشنبه","دوشنبه","سهشنبه","شنبه","جمعه"}) stripped=stripped.replace(w," ");
        for(String mn2: JMONTHS) stripped=stripped.replace(mn2," ");
        stripped=stripped.replaceAll("[0-9/\\s.:：،,\\-—–]","").trim();
        return stripped.isEmpty()? d : null;
    }
    static String categoryOf(String title){
        if(title.contains("ورزش")) return "ورزش";
        if(title.contains("زبان")||title.contains("لغت")) return "زبان";
        if(title.contains("پروژه")||title.contains("کار روی")||title.contains("توسعه")||title.contains("بررسی مشکلات")) return "پروژه";
        if(title.contains("مطالعه")||title.contains("درس")||title.contains("مرور")||title.contains("آزمون")||title.contains("کنکور")||title.contains("حل تمرین")) return "مطالعه";
        return "عمومی";
    }
    boolean hasOverlap(AiBlock b){
        int s=toMin(b.start), e=toMin(b.end);
        for(AiBlock o: chatPending){ if(!o.date.equals(b.date)) continue; if(s<toMin(o.end)&&toMin(o.start)<e) return true; }
        Cursor c=db.rawQuery("SELECT start_time,end_time FROM daily_plan WHERE date=?",new String[]{b.date});
        boolean ov=false; while(c.moveToNext()){ if(s<toMin(c.getString(1))&&toMin(c.getString(0))<e){ ov=true; break; } } c.close(); return ov;
    }
    /** Adds spans of any inline date expression in the normalized line to the removal list
        (offsets are valid in the original line because normDigitsText is length-preserving).
        Only spans ending at or before `limit` (the end of the time expression) are added, so
        date-like words inside the title itself (e.g. «برنامه‌ریزی فردا») are never removed. */
    void addDateSpans(String norm,java.util.ArrayList<int[]> spans,int limit){
        java.util.regex.Matcher mn=java.util.regex.Pattern.compile("\\d{4}/\\d{1,2}/\\d{1,2}").matcher(norm);
        if(mn.find()&&mn.end()<=limit) spans.add(new int[]{mn.start(),mn.end()});
        for(String w: new String[]{"پس‌فردا","پسفردا","امروز","فردا"}){ int ix=norm.indexOf(w); if(ix>=0&&ix+w.length()<=limit) spans.add(new int[]{ix,ix+w.length()}); }
        for(int m=0;m<12;m++){ int ix=norm.indexOf(JMONTHS[m]); if(ix<0) continue;
            int st=ix;
            java.util.regex.Matcher mb=java.util.regex.Pattern.compile("(\\d{1,2}|شنبه|یکشنبه|دوشنبه|سه‌شنبه|سهشنبه|چهارشنبه|پنجشنبه|جمعه)[\\s,،]*$").matcher(norm.substring(0,ix));
            if(mb.find()) st=mb.start();
            int en=ix+JMONTHS[m].length();
            java.util.regex.Matcher ma=java.util.regex.Pattern.compile("^\\s*\\d{4}").matcher(norm.substring(en)); if(ma.find()) en+=ma.end();
            if(en<=limit) spans.add(new int[]{st,en}); break; }
    }
    /** Parses ONE task line. Returns null when the line has no usable time (so greetings,
        instructions and paragraphs are never turned into blocks). The title is extracted
        from the ORIGINAL line — only the matched tokens (numbering, date, time, the «—»
        separator, «ساعت» of the time expression) are removed; words are never altered. */
    AiBlock parseTaskLine(String orig,String norm,String currentDate){
        Integer sMin=null, eMin=null; int tStart=-1, tEnd=-1;
        java.util.regex.Matcher mr=java.util.regex.Pattern.compile("(\\d{1,2})(?::(\\d{2}))?\\s*تا\\s*(\\d{1,2})(?::(\\d{2}))?").matcher(norm);
        if(mr.find()){ sMin=Integer.parseInt(mr.group(1))*60+(mr.group(2)==null?0:Integer.parseInt(mr.group(2))); eMin=Integer.parseInt(mr.group(3))*60+(mr.group(4)==null?0:Integer.parseInt(mr.group(4))); tStart=mr.start(); tEnd=mr.end(); }
        if(sMin==null){ java.util.regex.Matcher md2=java.util.regex.Pattern.compile("(\\d{1,2}):(\\d{2})\\s*[-–]\\s*(\\d{1,2}):(\\d{2})").matcher(norm);
            if(md2.find()){ sMin=Integer.parseInt(md2.group(1))*60+Integer.parseInt(md2.group(2)); eMin=Integer.parseInt(md2.group(3))*60+Integer.parseInt(md2.group(4)); tStart=md2.start(); tEnd=md2.end(); } }
        Integer dur=null; int durStart=-1, durEnd=-1;
        java.util.regex.Matcher mdu=java.util.regex.Pattern.compile("به مدت\\s*(\\d+)\\s*(ساعت|دقیقه)").matcher(norm);
        if(mdu.find()){ int n=Integer.parseInt(mdu.group(1)); dur="ساعت".equals(mdu.group(2))? n*60 : n; durStart=mdu.start(); durEnd=mdu.end(); }
        if(sMin==null){
            java.util.regex.Matcher ms=java.util.regex.Pattern.compile("(\\d{1,2}):(\\d{2})").matcher(norm);
            if(ms.find()){ sMin=Integer.parseInt(ms.group(1))*60+Integer.parseInt(ms.group(2)); tStart=ms.start(); tEnd=ms.end(); }
            if(sMin==null||dur==null) return null; // a single time without a duration is not a task
            eMin=sMin+dur;
        }
        if(eMin==null||eMin<=sMin||sMin<0||sMin>1439) return null;
        if(eMin>1439) eMin=1439;
        // --- title from the ORIGINAL line ---
        String title=null;
        int dashIx=-1;
        for(int i=tEnd;i<orig.length();i++){ char ch=orig.charAt(i); if(ch=='—'||ch=='–'){ dashIx=i; break; } }
        if(dashIx>=0){ title=orig.substring(dashIx+1); }
        else {
            java.util.ArrayList<int[]> spans=new java.util.ArrayList<>();
            spans.add(new int[]{tStart,tEnd});
            if(durStart>=0) spans.add(new int[]{durStart,durEnd});
            java.util.regex.Matcher mnum=java.util.regex.Pattern.compile("^\\s*[0-9\\u06F0-\\u06F9\\u0660-\\u0669]+\\s*[.)\\-]\\s*").matcher(orig);
            if(mnum.find()) spans.add(new int[]{mnum.start(),mnum.end()});
            else { java.util.regex.Matcher mb=java.util.regex.Pattern.compile("^\\s*[•*\\-]\\s*").matcher(orig); if(mb.find()) spans.add(new int[]{mb.start(),mb.end()}); }
            if(tStart>0){ java.util.regex.Matcher msa=java.util.regex.Pattern.compile("ساعت\\s*$").matcher(norm.substring(0,tStart)); if(msa.find()) spans.add(new int[]{msa.start(),tStart}); }
            addDateSpans(norm,spans,tEnd);
            StringBuilder tb=new StringBuilder(orig);
            spans.sort((a,b)->b[0]-a[0]);
            for(int[] sp: spans){ if(sp[0]>=0&&sp[1]<=tb.length()&&sp[0]<sp[1]) tb.delete(sp[0],sp[1]); }
            title=tb.toString();
        }
        title=title.replaceAll("\\s+"," ").trim();
        title=title.replaceAll("[.。]+$","").trim();
        if(title.isEmpty()) return null;
        // An explicit date counts only when it appears BEFORE the end of the time
        // expression — date words inside the title (e.g. «برنامه‌ریزی فردا») must not
        // override the current header date.
        String lineDate=findLineDate(norm.substring(0,Math.min(tEnd,norm.length())));
        AiBlock b=new AiBlock();
        b.date=lineDate!=null? lineDate : currentDate;
        b.title=title; b.start=toTime(sMin); b.end=toTime(eMin); b.taskId=0;
        b.category=categoryOf(title);
        if(b.date.compareTo(today())<0) b.past=true;
        else if(b.date.equals(today())){ Calendar n=Calendar.getInstance(); int nowMin=n.get(Calendar.HOUR_OF_DAY)*60+n.get(Calendar.MINUTE); b.past=eMin<=nowMin; }
        return b;
    }

}
