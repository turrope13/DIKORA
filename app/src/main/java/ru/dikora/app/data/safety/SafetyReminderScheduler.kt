package ru.dikora.app.data.safety

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.dikora.app.MainActivity

/** Uses inexact, user-visible local alarms only; no exact-alarm access or location permission. */
class SafetyReminderScheduler(private val context: Context) {
    private val appContext = context.applicationContext

    fun runtimeNotificationPermissionGranted(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notificationsAllowed(): Boolean {
        if (!runtimeNotificationPermissionGranted()) return false
        if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) return false
        val channel = (appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).getNotificationChannel(CHANNEL_ID)
        if (channel != null && channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        return true
    }

    fun schedule(plan: SafetyPlan): SafetyReminderState {
        if (plan.id.isBlank()) return SafetyReminderState.SYSTEM_UNAVAILABLE
        try {
            if (plan.status != SafetyPlanStatus.ACTIVE || plan.returnAt == null || plan.returnAt <= 0L) {
                cancel(plan.id)
                return SafetyReminderState.NO_ACTIVE_DEADLINE
            }
            cancelAlarms(plan.id)
        } catch (_: Exception) {
            return SafetyReminderState.SYSTEM_UNAVAILABLE
        }
        return try {
            if (!notificationsAllowed()) return SafetyReminderState.PERMISSION_REQUIRED
            ensureChannel()
            val now = System.currentTimeMillis()
            val warningAt = plan.returnAt - SAFETY_WARNING_WINDOW_MILLIS
            if (warningAt > now) scheduleAlarm(plan.id, WARNING, warningAt, plan.returnAt)
            scheduleAlarm(plan.id, DUE, maxOf(plan.returnAt, now + MIN_ALARM_DELAY_MILLIS), plan.returnAt)
            SafetyReminderState.SCHEDULED_INEXACTLY
        } catch (_: Exception) {
            // Avoid leaving a partially scheduled pair after an alarm registration failure.
            runCatching { cancel(plan.id) }
            SafetyReminderState.SYSTEM_UNAVAILABLE
        }
    }

    fun cancel(planId: String) {
        try {
            cancelAlarms(planId)
        } finally {
            val notifications = NotificationManagerCompat.from(appContext)
            listOf(WARNING, DUE).forEach { kind -> notifications.cancel("safety:$planId:$kind", 0) }
        }
    }

    private fun cancelAlarms(planId: String) {
        val manager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: error("Будильник Android недоступен")
        listOf(WARNING, DUE).forEach { kind ->
            val pending = reminderPendingIntent(appContext, planId, kind, 0L, PendingIntent.FLAG_NO_CREATE) ?: return@forEach
            manager.cancel(pending)
            pending.cancel()
        }
    }

    /** Report failures across every plan, not just the last scheduled alarm. */
    fun scheduleAll(plans: List<SafetyPlan>): SafetyReminderState {
        if (!validSafetyReminderIdentities(plans)) return SafetyReminderState.SYSTEM_UNAVAILABLE
        return summarizeSafetyReminderStates(plans.map(::schedule))
    }

    private fun scheduleAlarm(planId: String, kind: String, at: Long, deadline: Long) {
        val manager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: error("Будильник Android недоступен")
        val pending = reminderPendingIntent(appContext, planId, kind, deadline, PendingIntent.FLAG_UPDATE_CURRENT)
            ?: error("Не удалось создать локальное напоминание")
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    private fun ensureChannel() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Контроль возвращения", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Локальные напоминания о времени возвращения из поездки"
            })
        }
    }

    companion object {
        const val CHANNEL_ID = "safety_return_check"
        const val EXTRA_PLAN_ID = "safety_plan_id"
        const val EXTRA_KIND = "safety_reminder_kind"
        const val EXTRA_DEADLINE = "safety_reminder_deadline"
        const val WARNING = "approaching"
        const val DUE = "return_due"
        private const val MIN_ALARM_DELAY_MILLIS = 1_000L

        private fun reminderPendingIntent(context: Context, planId: String, kind: String, deadline: Long, flag: Int): PendingIntent? {
            val intent = Intent(context, SafetyReminderReceiver::class.java).apply {
                action = "ru.dikora.app.SAFETY_REMINDER"
                data = Uri.parse("dikora-safety://reminder/${Uri.encode(planId)}/$kind")
                putExtra(EXTRA_PLAN_ID, planId)
                putExtra(EXTRA_KIND, kind)
                putExtra(EXTRA_DEADLINE, deadline)
            }
            return PendingIntent.getBroadcast(context, 0, intent, flag or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}

enum class SafetyReminderState(val label: String) {
    SCHEDULED_INEXACTLY("Напоминания запланированы; доставка зависит от Android и настроек устройства."),
    PERMISSION_REQUIRED("Разреши уведомления DALVETER в Android; проверь разрешение и настройки канала."),
    NO_ACTIVE_DEADLINE("Для этого плана нет активного времени возвращения."),
    SYSTEM_UNAVAILABLE("Android не подтвердил планирование напоминания.")
}

class SafetyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        Thread {
            try {
                val planId = intent?.getStringExtra(SafetyReminderScheduler.EXTRA_PLAN_ID) ?: return@Thread
                val kind = intent.getStringExtra(SafetyReminderScheduler.EXTRA_KIND) ?: return@Thread
                if (intent.action != "ru.dikora.app.SAFETY_REMINDER" ||
                    kind !in setOf(SafetyReminderScheduler.WARNING, SafetyReminderScheduler.DUE)) return@Thread
                val snapshot = (SharedPreferencesSafetyStorage(context).load() as? SafetyLoadResult.Success)?.snapshot ?: return@Thread
                val plan = snapshot.plans.singleOrNull { it.id == planId } ?: return@Thread
                val scheduledDeadline = intent.getLongExtra(SafetyReminderScheduler.EXTRA_DEADLINE, 0L)
                when (safetyAlarmDecision(plan, scheduledDeadline, kind == SafetyReminderScheduler.WARNING, System.currentTimeMillis())) {
                    SafetyAlarmDecision.IGNORE -> return@Thread
                    SafetyAlarmDecision.RESCHEDULE -> {
                        SafetyReminderScheduler(context).schedule(plan)
                        return@Thread
                    }
                    SafetyAlarmDecision.DELIVER -> Unit
                }
                val scheduler = SafetyReminderScheduler(context)
                if (!scheduler.notificationsAllowed()) return@Thread
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) return@Thread
                val notificationManager = NotificationManagerCompat.from(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    data = Uri.parse("dikora-safety://open/${Uri.encode(planId)}")
                }
                val content = PendingIntent.getActivity(context, planId.hashCode(), openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val title = if (kind == SafetyReminderScheduler.WARNING) "Скоро контрольное время" else "Проверь возвращение"
                val notification = NotificationCompat.Builder(context, SafetyReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText("Открой DALVETER SAFETY и проверь план поездки.")
                    .setStyle(NotificationCompat.BigTextStyle().bigText("Открой DALVETER SAFETY, свяжись с доверенным лицом при необходимости и обнови состояние плана."))
                    .setContentIntent(content)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .build()
                try {
                    // Re-read after constructing the notification: the user may have
                    // completed or edited the plan while this receiver was working.
                    val latest = (SharedPreferencesSafetyStorage(context).load() as? SafetyLoadResult.Success)
                        ?.snapshot?.plans?.singleOrNull { it.id == planId } ?: return@Thread
                    if (safetyAlarmDecision(latest, scheduledDeadline, kind == SafetyReminderScheduler.WARNING,
                            System.currentTimeMillis()) != SafetyAlarmDecision.DELIVER) return@Thread
                    if (kind == SafetyReminderScheduler.DUE)
                        notificationManager.cancel("safety:$planId:${SafetyReminderScheduler.WARNING}", 0)
                    notificationManager.notify("safety:$planId:$kind", 0, notification)
                } catch (_: SecurityException) {
                    // Permission can be revoked after the check above.
                } catch (_: Exception) {
                    // A failed reminder must not crash the receiver.
                }
            } catch (_: Exception) {
                // Android service or storage failure must not crash the broadcast receiver.
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class SafetyBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED && intent?.action != "android.intent.action.MY_PACKAGE_REPLACED") return
        val pending = goAsync()
        Thread {
            try {
                val snapshot = (SharedPreferencesSafetyStorage(context).load() as? SafetyLoadResult.Success)?.snapshot ?: return@Thread
                val scheduler = SafetyReminderScheduler(context)
                scheduler.scheduleAll(snapshot.plans)
            } catch (_: Exception) {
                // Android service or storage failure must not crash the broadcast receiver.
            } finally {
                pending.finish()
            }
        }.start()
    }
}
