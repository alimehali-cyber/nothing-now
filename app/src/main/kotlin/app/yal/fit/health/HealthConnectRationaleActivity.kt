package app.yal.fit.health

import android.os.Bundle
import android.widget.TextView
import androidx.activity.ComponentActivity

/**
 * The privacy explanation Health Connect links to from its permission screen.
 * (Play demands this screen; a sideloaded build shows it too, so the promise
 * is the same either way.)
 */
class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val padding = (24 * resources.displayMetrics.density).toInt()
        setContentView(
            TextView(this).apply {
                text = """
                    Why YAL asks for Health Connect access

                    If you turn sync on and grant permission, YAL writes two kinds of records to Health Connect on this phone: your finished workouts (start, duration, type) and your body weight. If you also grant the read permissions, YAL reads exactly two things back, only when you ask: last night's sleep (to pre-fill the daily check-in) and exercise sessions recorded by other apps (to complete your cardio minutes). Nothing is read in the background, and nothing is sent anywhere else — there is no YAL server.

                    You can revoke the permission at any time in the Health Connect settings or in Android settings, and you can stop the syncing from the YAL profile tab. Revoking takes effect immediately.

                    چرا یال اجازه‌ی Health Connect می‌خواهد

                    اگر همگام‌سازی را روشن کنی و اجازه بدهی، یال دو نوع داده روی همین گوشی در Health Connect می‌نویسد: تمرین‌های تمام‌شده (شروع، مدت، نوع) و وزن بدن. اگر اجازه‌های خواندن را هم بدهی، یال فقط دو چیز را و آن هم فقط وقتی خودت بخواهی برمی‌گرداند: خواب دیشب (برای پر کردن چک‌این روزانه) و تمرین‌های ثبت‌شده در اپ‌های دیگر (برای کامل کردن دقیقه‌های کاردیو). هیچ خواندنی در پس‌زمینه انجام نمی‌شود و هیچ داده‌ای جای دیگری فرستاده نمی‌شود؛ سروری در کار نیست.

                    هر وقت خواستی می‌توانی اجازه را از تنظیمات Health Connect یا تنظیمات اندروید پس بگیری و همگام‌سازی را از بخش «من» در یال خاموش کنی. لغو اجازه بی‌درنگ اثر می‌کند.
                """.trimIndent()
                textSize = 16f
                setPadding(padding, padding, padding, padding)
            },
        )
    }
}
