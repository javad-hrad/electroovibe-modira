package com.modira.app;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.content.ContentValues;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Date;
import android.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Encrypted, versioned MODIRA database backup. Legacy v1 files remain readable. */
public final class BackupUtil {
    private static final int SALT_LEN=16, IV_LEN=12, TAG_BITS=128;
    private static final int PBKDF2_ITERATIONS=310000;
    private static final long MAX_BACKUP_BYTES=100L*1024L*1024L;
    private BackupUtil(){}

    private static byte[] randomBytes(int n){ byte[] b=new byte[n]; new SecureRandom().nextBytes(b); return b; }
    private static SecretKey key(String password,byte[] salt) throws Exception {
        if(password==null || password.length()<8) throw new IllegalArgumentException("رمز پشتیبان باید حداقل ۸ نویسه باشد.");
        SecretKeyFactory f=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        KeySpec spec=new PBEKeySpec(password.toCharArray(),salt,PBKDF2_ITERATIONS,256);
        return new SecretKeySpec(f.generateSecret(spec).getEncoded(),"AES");
    }
    public static String exportJson(SQLiteDatabase db) throws Exception {
        JSONObject root=new JSONObject(); root.put("format","MODIRA_BACKUP"); root.put("version",2);
        root.put("created_at",System.currentTimeMillis());
        JSONObject tables=new JSONObject();
        for(String table:DBHelper.TABLES){
            JSONArray rows=new JSONArray();
            try(Cursor c=db.rawQuery("SELECT * FROM "+table,null)){
                while(c.moveToNext()){ JSONObject row=new JSONObject();
                    for(int i=0;i<c.getColumnCount();i++) row.put(c.getColumnName(i),c.isNull(i)?JSONObject.NULL:c.getString(i));
                    rows.put(row);
                }
            }
            tables.put(table,rows);
        }
        root.put("tables",tables);
        JSONArray assets=new JSONArray();
        Cursor accounts=db.rawQuery("SELECT id,avatar FROM accounts WHERE avatar IS NOT NULL AND avatar<>''",null);
        while(accounts.moveToNext()){ String path=accounts.getString(1); File image=new File(path); if(image.isFile()&&image.length()<=8L*1024L*1024L){
            try(FileInputStream in=new FileInputStream(image); ByteArrayOutputStream out=new ByteArrayOutputStream()){ copy(in,out); JSONObject asset=new JSONObject(); asset.put("account_id",accounts.getLong(0)); asset.put("name",image.getName()); asset.put("data",Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)); assets.put(asset); }
        }} accounts.close(); root.put("avatar_assets",assets); return root.toString();
    }
    public static File exportEncrypted(SQLiteDatabase db,File dir,String password) throws Exception {
        if(dir==null) throw new IOException("مسیر ذخیره پشتیبان در دسترس نیست.");
        if(!dir.exists()&&!dir.mkdirs()) throw new IOException("ساخت پوشه پشتیبان ممکن نشد.");
        byte[] salt=randomBytes(SALT_LEN), iv=randomBytes(IV_LEN);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(password,salt),new GCMParameterSpec(TAG_BITS,iv));
        byte[] encrypted=cipher.doFinal(exportJson(db).getBytes("UTF-8"));
        String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",java.util.Locale.US).format(new Date());
        File out=new File(dir,"modira_backup_"+stamp+".modira");
        File temp=new File(dir,out.getName()+".tmp");
        try(FileOutputStream fos=new FileOutputStream(temp)){ fos.write(salt); fos.write(iv); fos.write(encrypted); fos.getFD().sync(); }
        if(out.exists()&&!out.delete()) throw new IOException("جایگزینی فایل پشتیبان ممکن نشد.");
        if(!temp.renameTo(out)){ try(InputStream in=new FileInputStream(temp); OutputStream os=new FileOutputStream(out)){ copy(in,os); } temp.delete(); }
        return out;
    }
    private static void copy(InputStream in,OutputStream out) throws IOException { byte[] b=new byte[8192]; int n; while((n=in.read(b))!=-1) out.write(b,0,n); }
    private static byte[] readAll(File file) throws IOException {
        if(file==null||!file.isFile()) throw new FileNotFoundException("فایل پشتیبان پیدا نشد.");
        long length=file.length(); if(length<SALT_LEN+IV_LEN+16 || length>MAX_BACKUP_BYTES) throw new IOException("اندازه فایل پشتیبان معتبر نیست.");
        try(InputStream in=new BufferedInputStream(new FileInputStream(file)); ByteArrayOutputStream out=new ByteArrayOutputStream((int)length)){ copy(in,out); return out.toByteArray(); }
    }
    public static void importEncrypted(SQLiteDatabase db,File file,String password) throws Exception { importEncrypted(db,file,password,null); }
    public static void importEncrypted(SQLiteDatabase db,File file,String password,File filesDir) throws Exception {
        byte[] all=readAll(file); byte[] salt=Arrays.copyOfRange(all,0,SALT_LEN); byte[] iv=Arrays.copyOfRange(all,SALT_LEN,SALT_LEN+IV_LEN);
        byte[] encrypted=Arrays.copyOfRange(all,SALT_LEN+IV_LEN,all.length);
        // Current and legacy files use the same AES-GCM envelope. Try current KDF, then legacy KDF.
        String json;
        try { json=decrypt(encrypted,salt,iv,password,PBKDF2_ITERATIONS); }
        catch(Exception currentError){ try{ json=decrypt(encrypted,salt,iv,password,100000); }catch(Exception legacyError){ throw new SecurityException("رمز اشتباه است یا فایل پشتیبان آسیب دیده است.",legacyError); } }
        JSONObject root=new JSONObject(json); JSONObject tables=root.optJSONObject("tables");
        if(tables==null) tables=root; // compatibility with previous MODIRA JSON structure
        int found=0; for(String t:DBHelper.TABLES) if(tables.optJSONArray(t)!=null) found++;
        if(found<DBHelper.TABLES.length-1) throw new IOException("ساختار فایل ناقص است؛ همه جدول‌های ضروری در پشتیبان وجود ندارند.");
        db.beginTransaction();
        try {
            // Delete only after full decryption and structural validation. Any insert failure rolls back.
            for(String t:DBHelper.TABLES) db.delete(t,null,null);
            for(String t:DBHelper.TABLES){ JSONArray rows=tables.optJSONArray(t); if(rows==null) continue;
                for(int i=0;i<rows.length();i++){ JSONObject row=rows.getJSONObject(i); ContentValues values=new ContentValues(); Iterator<String> it=row.keys();
                    while(it.hasNext()){ String k=it.next(); if(row.isNull(k)) values.putNull(k); else values.put(k,row.getString(k)); }
                    long id=db.insertOrThrow(t,null,values); if(id==-1) throw new IOException("ثبت اطلاعات جدول "+t+" ناموفق بود.");
                }
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        // Restore profile photos into this installation and rewrite absolute paths.
        JSONArray assets=root.optJSONArray("avatar_assets");
        if(assets!=null&&filesDir!=null){ File dir=new File(filesDir,"avatars"); if(!dir.exists()&&!dir.mkdirs()) throw new IOException("ساخت پوشه تصاویر پروفایل ممکن نشد.");
            for(int i=0;i<assets.length();i++){ JSONObject a=assets.getJSONObject(i); long accountId=a.getLong("account_id"); byte[] bytes=Base64.decode(a.getString("data"),Base64.DEFAULT); if(bytes.length>8*1024*1024) continue; File out=new File(dir,"acct_"+accountId+".jpg"); try(FileOutputStream fos=new FileOutputStream(out)){ fos.write(bytes); fos.getFD().sync(); } ContentValues cv=new ContentValues(); cv.put("avatar",out.getAbsolutePath()); db.update("accounts",cv,"id=?",new String[]{String.valueOf(accountId)}); }
        }
    }
    private static String decrypt(byte[] encrypted,byte[] salt,byte[] iv,String password,int iterations) throws Exception {
        SecretKeyFactory f=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        KeySpec spec=new PBEKeySpec(password.toCharArray(),salt,iterations,256);
        SecretKey k=new SecretKeySpec(f.generateSecret(spec).getEncoded(),"AES");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,k,new GCMParameterSpec(TAG_BITS,iv));
        return new String(c.doFinal(encrypted),"UTF-8");
    }
    public static File latestBackup(File dir){ File[] files=dir==null?null:dir.listFiles((d,n)->n.endsWith(".modira")); if(files==null||files.length==0)return null; java.util.Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified())); return files[0]; }
}
