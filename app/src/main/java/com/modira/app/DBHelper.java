package com.modira.app;
import android.content.*; import android.database.sqlite.*;
public class DBHelper extends SQLiteOpenHelper {
    public DBHelper(Context c){ super(c,"modira.db",null,5); }
    static void createAccounts(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS accounts(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,username TEXT,email TEXT,phone TEXT,password_hash TEXT,salt TEXT,bio TEXT,created_at TEXT,is_verified INTEGER DEFAULT 0,role TEXT DEFAULT 'user',avatar TEXT DEFAULT '')");
    }
    private static void addCol(SQLiteDatabase db,String sql){ try{ db.execSQL(sql); }catch(Exception e){ /* column already exists */ } }
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,description TEXT,deadline TEXT,deadline_time TEXT,priority TEXT DEFAULT 'Medium',is_done INTEGER DEFAULT 0,project_id INTEGER DEFAULT 0,created_at TEXT)");
        db.execSQL("CREATE TABLE projects(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,description TEXT,status TEXT DEFAULT 'Active',created_at TEXT,deadline TEXT)");
        db.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,description TEXT,date TEXT,time TEXT,ringtone_uri TEXT)");
        db.execSQL("CREATE TABLE subjects(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,created_at TEXT)");
        db.execSQL("CREATE TABLE study_sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,subject_id INTEGER,subject_name TEXT,minutes INTEGER,date TEXT)");
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,body TEXT,created_at TEXT)");
        db.execSQL("CREATE TABLE habits(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,target_per_week INTEGER DEFAULT 7,created_at TEXT)");
        db.execSQL("CREATE TABLE habit_logs(id INTEGER PRIMARY KEY AUTOINCREMENT,habit_id INTEGER,date TEXT)");
        db.execSQL("CREATE TABLE goals(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,description TEXT,deadline TEXT,progress INTEGER DEFAULT 0,status TEXT DEFAULT 'Active')");
        db.execSQL("CREATE TABLE settings(key TEXT PRIMARY KEY,value TEXT)");
        db.execSQL("CREATE TABLE reminders(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,trigger_millis INTEGER,trigger_text TEXT,is_active INTEGER DEFAULT 1,ringtone_uri TEXT,mode TEXT DEFAULT 'notif',kind TEXT DEFAULT 'normal')");
        db.execSQL("CREATE TABLE daily_plan(id INTEGER PRIMARY KEY AUTOINCREMENT,date TEXT,start_time TEXT,end_time TEXT,title TEXT,is_done INTEGER DEFAULT 0,task_id INTEGER DEFAULT 0,category TEXT DEFAULT '')");
        createAccounts(db);
        db.execSQL("INSERT OR IGNORE INTO settings(key,value) VALUES('theme','light')");
        db.execSQL("INSERT OR IGNORE INTO settings(key,value) VALUES('backup_note','')");
    }
    public void onUpgrade(SQLiteDatabase db,int o,int n){
        // v1 -> v2: only ADD the accounts table. All existing user data is preserved.
        if(o<2){ createAccounts(db); }
        // v2 -> v3: daily_plan gains task_id (AI-built blocks link back to their task). Additive only.
        if(o<3){ addCol(db,"ALTER TABLE daily_plan ADD COLUMN task_id INTEGER DEFAULT 0"); }
        // v3 -> v4: accounts.role (admin), reminders.ringtone_uri + reminders.mode (alarm),
        // events.ringtone_uri. All additive; nothing is dropped or rewritten.
        if(o<4){
            addCol(db,"ALTER TABLE accounts ADD COLUMN role TEXT DEFAULT 'user'");
            addCol(db,"ALTER TABLE reminders ADD COLUMN ringtone_uri TEXT");
            addCol(db,"ALTER TABLE reminders ADD COLUMN mode TEXT DEFAULT 'notif'");
            addCol(db,"ALTER TABLE events ADD COLUMN ringtone_uri TEXT");
        }
        // v4 -> v5: accounts.avatar (profile photo path), daily_plan.category (chat parser
        // category per block), reminders.kind ('normal' | 'report' end-of-day report).
        // All additive; nothing is dropped or rewritten.
        if(o<5){
            addCol(db,"ALTER TABLE accounts ADD COLUMN avatar TEXT DEFAULT ''");
            addCol(db,"ALTER TABLE daily_plan ADD COLUMN category TEXT DEFAULT ''");
            addCol(db,"ALTER TABLE reminders ADD COLUMN kind TEXT DEFAULT 'normal'");
        }
    }
    // NOTE (v1.5): accounts IS included in TABLES, so an encrypted backup file carries the
    // user's accounts (salted hashes only, never plaintext passwords) together with all data;
    // importing it on a fresh install restores both the data and the ability to log in again.
    public static final String[] TABLES={"tasks","projects","events","subjects","study_sessions","notes","habits","habit_logs","goals","settings","reminders","daily_plan","accounts"};
}
