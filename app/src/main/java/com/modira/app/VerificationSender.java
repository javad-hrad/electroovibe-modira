package com.modira.app;
import android.app.*; import android.content.*; import android.os.Build;

/**
 * Verification-code delivery for MODIRA accounts.
 *
 * PLUG-IN POINT: this build has NO backend, so codes are delivered LOCALLY —
 * on the same device, via a high-importance notification. To deliver codes for
 * real, implement Sender and return it from current():
 *   - SMS:   call a gateway such as Kavenegar from YOUR server (never embed the
 *            gateway API key in the app) and have the app poll/confirm, or send
 *            the request to your server endpoint.
 *   - Email: SMTP / transactional-mail API via your server.
 *   - Telegram: Telegram Bot API (bot token belongs on your server, not in the APK).
 * No credentials are embedded in this build and no external send is faked:
 * the code is shown only in the on-device notification below.
 */
public class VerificationSender {
    public interface Sender { void send(Context c, String destination, String code); }

    public static Sender current(){ return new LocalNotificationSender(); }

    /** Local delivery mode: posts the code as a notification on this device. */
    static class LocalNotificationSender implements Sender {
        public void send(Context c, String destination, String code){
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(Build.VERSION.SDK_INT>=26){
                NotificationChannel ch=new NotificationChannel("modira_verify","MODIRA Verification",NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent open=new Intent(c,MainActivity.class);
            PendingIntent pi=PendingIntent.getActivity(c,7,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b= Build.VERSION.SDK_INT>=26? new Notification.Builder(c,"modira_verify") : new Notification.Builder(c);
            b.setContentTitle("کد تأیید مدیرا")
             .setContentText("کد تأیید شما: "+code)
             .setStyle(new Notification.BigTextStyle().bigText("کد تأیید شما برای ساخت حساب مدیرا: "+code+"\nاین کد ۱۰ دقیقه اعتبار دارد."))
             .setSmallIcon(android.R.drawable.ic_dialog_email)
             .setContentIntent(pi).setAutoCancel(true);
            nm.notify(9001, b.build());
        }
    }
}
