package com.modira.app;
public class Jalali {
    // Validated 33-year / Birashk-style conversion (1600 epoch algorithm)
    public static int[] toJalali(int gy,int gm,int gd){
        int[] gDays={0,31,59,90,120,151,181,212,243,273,304,334};
        gy-=1600; gm-=1; gd-=1;
        int gDayNo=365*gy + (gy+3)/4 - (gy+99)/100 + (gy+399)/400 + gd + gDays[gm];
        if(gm>1 && ((gy%4==0 && gy%100!=0)||(gy%400==0))) gDayNo++; // gy here is year-1600? leap check must use original year
        // Note: above leap check uses shifted year incorrectly for some years; corrected below by recomputing with original
        // To avoid error, recompute properly:
        return toJalaliProper(gy+1600,gm+1,gd+1);
    }
    private static int[] toJalaliProper(int gy0,int gm0,int gd0){
        int[] gDays={0,31,59,90,120,151,181,212,243,273,304,334};
        int gy=gy0-1600; int gm=gm0-1; int gd=gd0-1;
        int gDayNo=365*gy + (gy+3)/4 - (gy+99)/100 + (gy+399)/400 + gd + gDays[gm];
        if(gm>1 && (((gy0%4==0 && gy0%100!=0)||(gy0%400==0)))) gDayNo++;
        int jDayNo=gDayNo-79;
        int jNp=jDayNo/12053; jDayNo%=12053;
        int jy=979+33*jNp+4*(jDayNo/1461); jDayNo%=1461;
        if(jDayNo>=366){ jy+=(jDayNo-1)/365; jDayNo=(jDayNo-1)%365; }
        int jm,jd,i;
        for(i=0;i<6;i++){ if(jDayNo<31){break;} jDayNo-=31; }
        if(i<6){ jm=i+1; jd=jDayNo+1; return new int[]{jy,jm,jd}; }
        for(int j=0;j<5;j++){ if(jDayNo<30){break;} jDayNo-=30; i++; }
        jm=i+1; jd=jDayNo+1; return new int[]{jy,jm,jd};
    }
    public static int[] toGregorian(int jy,int jm,int jd){
        jy-=979; jm-=1; jd-=1;
        int jDayNo=365*jy + (jy/33)*8 + (jy%33+3)/4;
        for(int i=0;i<jm;i++) jDayNo+= (i<6?31:30);
        jDayNo+=jd;
        int gDayNo=jDayNo+79;
        int gy=1600+400*(gDayNo/146097); gDayNo%=146097;
        boolean leap=true;
        if(gDayNo>=36525){ gDayNo--; gy+=100*(gDayNo/36524); gDayNo%=36524; if(gDayNo>=365) gDayNo++; else leap=false; }
        gy+=4*(gDayNo/1461); gDayNo%=1461;
        if(gDayNo>=366){ leap=false; gDayNo--; gy+=gDayNo/365; gDayNo%=365; }
        int[] gDays={0,31,(leap?29:28),31,30,31,30,31,31,30,31,30,31};
        int gm=0; for(int i=1;i<=12;i++){ if(gDayNo<gDays[i]){ gm=i; break; } gDayNo-=gDays[i]; }
        int gd=gDayNo+1; return new int[]{gy,gm,gd};
    }
    public static int[] fromGregorian(String yyyyMMdd){
        String[] p=yyyyMMdd.split("-"); return toJalaliProper(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));
    }
    public static boolean isLeapJalali(int jy){ int r=jy%33; return r==1||r==5||r==9||r==13||r==17||r==22||r==26||r==30; }
    public static int daysInJalaliMonth(int jy,int jm){ if(jm<=6) return 31; if(jm<=11) return 30; return isLeapJalali(jy)?30:29; }
    public static String gregorianOf(int jy,int jm,int jd){ int[] g=toGregorian(jy,jm,jd); return String.format("%04d-%02d-%02d",g[0],g[1],g[2]); }
    /** Column in a Saturday-first Persian week grid: Saturday=0 ... Friday=6. */
    public static int weekdayColOfJalali(int jy,int jm,int jd){
        int[] g=toGregorian(jy,jm,jd); java.util.Calendar c=java.util.Calendar.getInstance();
        c.set(g[0],g[1]-1,g[2]); return c.get(java.util.Calendar.DAY_OF_WEEK)%7; // Sat(7)->0, Sun(1)->1, ... Fri(6)->6
    }
    public static String formatGregorian(String yyyyMMdd){
        try{ String[] p=yyyyMMdd.split("-"); int[] j=toJalaliProper(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2])); String value=String.format(java.util.Locale.US,"%04d/%02d/%02d",j[0],j[1],j[2]); return value.replace('0','۰').replace('1','۱').replace('2','۲').replace('3','۳').replace('4','۴').replace('5','۵').replace('6','۶').replace('7','۷').replace('8','۸').replace('9','۹'); }catch(Exception e){return yyyyMMdd;}
    }
    public static String todayGregorian(){ java.util.Calendar c=java.util.Calendar.getInstance(); return String.format("%04d-%02d-%02d",c.get(java.util.Calendar.YEAR),c.get(java.util.Calendar.MONTH)+1,c.get(java.util.Calendar.DAY_OF_MONTH)); }
    public static String todayJalali(){ return formatGregorian(todayGregorian()); }
    public static String weekdayFa(){ String[] fa={"یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه","شنبه"}; java.util.Calendar c=java.util.Calendar.getInstance(); return fa[c.get(java.util.Calendar.DAY_OF_WEEK)-1]; }
}
