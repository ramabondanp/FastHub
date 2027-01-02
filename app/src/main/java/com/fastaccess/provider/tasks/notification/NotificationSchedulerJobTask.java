
package com.fastaccess.provider.tasks.notification;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.os.Build;
import android.service.notification.StatusBarNotification;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.annimon.stream.Stream;
import com.fastaccess.R;
import com.fastaccess.data.dao.model.Comment;
import com.fastaccess.data.dao.model.Login;
import com.fastaccess.data.dao.model.Notification;
import com.fastaccess.data.dao.model.NotificationQueue;
import com.fastaccess.helper.AppHelper;
import com.fastaccess.helper.InputHelper;
import com.fastaccess.helper.ParseDateFormat;
import com.fastaccess.helper.PrefGetter;
import com.fastaccess.provider.markdown.MarkDownProvider;
import com.fastaccess.provider.rest.DiscussionUrlLoader;
import com.fastaccess.provider.rest.RestProvider;
import com.fastaccess.ui.modules.notification.NotificationActivity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import io.reactivex.Observable;
import io.reactivex.schedulers.Schedulers;

/**
 * Created by Kosh on 19 Feb 2017, 6:32 PM
 */

public class NotificationSchedulerJobTask extends JobService {
    private final static int JOB_ID = 1;

    private final static int THIRTY_MINUTES = 30 * 60;
    private static final String NOTIFICATION_GROUP_ID = "FastHub";
    private static final int SUMMARY_ID = 0;
    private static final int PENDING_INTENT_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT
            | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);

    @Override protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppHelper.wrapAppLanguage(newBase));
    }

    @Override public boolean onStartJob(JobParameters job) {
        if (PrefGetter.getNotificationTaskDuration() == -1) {
            scheduleJob(this, -1, false);
            return false;
        }
        Login login = null;
        try {
            login = Login.getUser();
        } catch (Exception ignored) {}
        if (login != null) {
            RestProvider.getNotificationService(PrefGetter.isEnterprise())
                    .getNotifications(ParseDateFormat.getLastWeekDate())
                    .subscribeOn(Schedulers.io())
                    .subscribe(item -> {
                        if (item != null) {
                            onSave(item.getItems(), job);
                        } else {
                            finishJob(job);
                        }
                    }, throwable -> jobFinished(job, true));
            return true;
        }
        return false;
    }

    @Override public boolean onStopJob(JobParameters jobParameters) {
        return false;
    }

    public static void scheduleJob(@NonNull Context context) {
        int duration = PrefGetter.getNotificationTaskDuration();
        scheduleJob(context, duration, false);
    }

    /**
     * Android does not repeat a job more often than every 15 minutes, a shorter duration is raised to that.
     */
    public static void scheduleJob(@NonNull Context context, int duration, boolean cancel) {
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) return;
        if (cancel || duration == -1) scheduler.cancel(JOB_ID);
        if (duration == -1) return;
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(context, NotificationSchedulerJobTask.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.SECONDS.toMillis(duration <= 0 ? THIRTY_MINUTES : duration))
                .setPersisted(true)
                .build();
        for (JobInfo pending : scheduler.getAllPendingJobs()) {
            // Scheduling it again would stop the job when it is the one that started the app.
            if (pending.getId() == JOB_ID && pending.getIntervalMillis() == job.getIntervalMillis()) return;
        }
        scheduler.schedule(job);
    }

    private void onSave(@Nullable List<Notification> notificationThreadModels, JobParameters job) {
        if (notificationThreadModels != null) {
            Notification.save(notificationThreadModels);
            onNotifyUser(notificationThreadModels, job);
        }
    }

    private void onNotifyUser(@NonNull List<Notification> notificationThreadModels, JobParameters job) {
        List<Notification> unread = Stream.of(notificationThreadModels).filter(Notification::isUnread).toList();
        cancelReadNotifications(unread);
        List<Notification> latest = Stream.of(unread)
                .filter(notification -> notification.getSubject() != null && !NotificationQueue.exists(notification.getId()))
                .limit(10)
                .toList();
        if (latest.isEmpty()) {
            rememberShown(unread, job);
            return;
        }
        int accentColor = ContextCompat.getColor(this, R.color.material_blue_700);
        Observable.fromIterable(latest)
                .concatMapEager(this::getThreadWithUrl)
                .concatMapEager(this::getThreadWithComment)
                .subscribeOn(Schedulers.io())
                .subscribe(custom -> {
                    if (custom.comment != null) {
                        withComments(custom.comment, this, custom.notification, accentColor);
                    } else {
                        withoutComments(custom.notification, this, accentColor);
                    }
                }, throwable -> finishJob(job), () -> {
                    showNotification(SUMMARY_ID, getSummaryGroupNotification(latest.get(0), accentColor));
                    rememberShown(unread, job);
                });
    }

    /**
     * Forgets the threads that have been read, so that they are shown again when something new happens in them.
     */
    private void rememberShown(@NonNull List<Notification> unread, JobParameters job) {
        NotificationQueue.put(unread).subscribe(aBoolean -> {/*do nothing*/}, throwable -> finishJob(job), () -> finishJob(job));
    }

    /**
     * Some subjects, such as workflow runs, have no link of their own.
     */
    @NonNull private static String getUrl(@NonNull Notification thread) {
        if (!InputHelper.isEmpty(thread.getSubject().getUrl())) return thread.getSubject().getUrl();
        return thread.getRepository() != null ? InputHelper.toString(thread.getRepository().getUrl()) : "";
    }

    private Observable<Notification> getThreadWithUrl(@NonNull Notification thread) {
        if (!DiscussionUrlLoader.needsUrl(thread)) return Observable.just(thread);
        return DiscussionUrlLoader.load(thread)
                .subscribeOn(Schedulers.io())
                .map(url -> {
                    thread.getSubject().setUrl(url);
                    return thread;
                });
    }

    /**
     * The comment is only extra information, so a thread without one, or whose comment does not load, is shown as well.
     */
    private Observable<CustomNotificationModel> getThreadWithComment(@NonNull Notification thread) {
        CustomNotificationModel withoutComment = new CustomNotificationModel(thread, null);
        if (InputHelper.isEmpty(thread.getSubject().getLatestCommentUrl())) return Observable.just(withoutComment);
        return RestProvider.getNotificationService(PrefGetter.isEnterprise())
                .getComment(thread.getSubject().getLatestCommentUrl())
                .subscribeOn(Schedulers.io())
                .map(comment -> comment.getUser() != null && !InputHelper.isEmpty(comment.getBody())
                                ? new CustomNotificationModel(thread, comment) : withoutComment)
                .onErrorReturnItem(withoutComment);
    }

    /**
     * Removes what has been read elsewhere, and leaves the rest until the user deals with it.
     */
    private void cancelReadNotifications(@NonNull List<Notification> unread) {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (unread.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            manager.cancelAll();
            return;
        }
        Set<Integer> ids = new HashSet<>();
        ids.add(SUMMARY_ID);
        for (Notification notification : unread) ids.add(InputHelper.getSafeIntId(notification.getId()));
        for (StatusBarNotification shown : manager.getActiveNotifications()) {
            if (NOTIFICATION_GROUP_ID.equals(shown.getNotification().getGroup()) && !ids.contains(shown.getId())) {
                manager.cancel(shown.getId());
            }
        }
    }

    private void finishJob(JobParameters job) {
        jobFinished(job, false);
    }

    private void withoutComments(Notification thread, Context context, int accentColor) {
        android.app.Notification toAdd = getNotification(thread.getSubject().getTitle(), getChannelName(thread),
                getChannelName(thread))
                .setLargeIcon(BitmapFactory.decodeResource(getResources(), R.mipmap.ic_launcher))
                .setContentIntent(getPendingIntent(thread.getId(), getUrl(thread)))
                .addAction(R.drawable.ic_github, context.getString(R.string.open), getPendingIntent(thread.getId(), getUrl(thread)))
                .addAction(R.drawable.ic_eye_off, context.getString(R.string.mark_as_read), getReadOnlyPendingIntent(thread.getId(), getUrl(thread)))
                .setWhen(thread.getUpdatedAt() != null ? thread.getUpdatedAt().getTime() : System.currentTimeMillis())
                .setShowWhen(true)
                .setColor(accentColor)
                .build();
        showNotification(thread.getId(), toAdd);
    }

    private void withComments(Comment comment, Context context, Notification thread, int accentColor) {
        android.app.Notification toAdd = getNotification(comment.getUser() != null ? comment.getUser().getLogin() : "",
                MarkDownProvider.stripMdText(comment.getBody()),
                getChannelName(thread))
                .setLargeIcon(BitmapFactory.decodeResource(getResources(), R.mipmap.ic_launcher))
                .setStyle(new NotificationCompat.BigTextStyle()
                        .setBigContentTitle(comment.getUser() != null ? comment.getUser().getLogin() : "")
                        .bigText(MarkDownProvider.stripMdText(comment.getBody())))
                .setWhen(comment.getCreatedAt().getTime())
                .setShowWhen(true)
                .addAction(R.drawable.ic_github, context.getString(R.string.open), getPendingIntent(thread.getId(),
                        getUrl(thread)))
                .addAction(R.drawable.ic_eye_off, context.getString(R.string.mark_as_read), getReadOnlyPendingIntent(thread.getId(),
                        getUrl(thread)))
                .setContentIntent(getPendingIntent(thread.getId(), getUrl(thread)))
                .setColor(accentColor)
                .build();
        showNotification(thread.getId(), toAdd);
    }

    /**
     * Android shows the other notifications instead of this one, so it must not be the only one about a thread.
     */
    private android.app.Notification getSummaryGroupNotification(@NonNull Notification latest, int accentColor) {
        PendingIntent pendingIntent = PendingIntent.getActivity(getApplicationContext(), 0,
                new Intent(getApplicationContext(), NotificationActivity.class), PENDING_INTENT_FLAGS);
        NotificationCompat.Builder builder = getNotification(getString(R.string.notifications), latest.getSubject().getTitle(),
                getChannelName(latest))
                .setContentIntent(pendingIntent)
                .setColor(accentColor)
                .setGroupSummary(true);
        if (PrefGetter.isNotificationSoundEnabled()) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setSound(PrefGetter.getNotificationSound(), AudioManager.STREAM_NOTIFICATION);
        }
        return builder.build();
    }

    @NonNull private static String getChannelName(@NonNull Notification thread) {
        return thread.getRepository() != null ? thread.getRepository().getFullName() : "general";
    }

    private NotificationCompat.Builder getNotification(@NonNull String title, @NonNull String message, @NonNull String channelName) {
        return new NotificationCompat.Builder(this, channelName)
                .setContentTitle(title)
                .setContentText(message)
                .setSmallIcon(R.drawable.ic_notification)
                .setGroup(NOTIFICATION_GROUP_ID)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                .setAutoCancel(true);
    }

    private void showNotification(long id, android.app.Notification notification) {
        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel notificationChannel = new NotificationChannel(notification.getChannelId(),
                        notification.getChannelId(), NotificationManager.IMPORTANCE_DEFAULT);
                notificationChannel.setShowBadge(true);
                notificationManager.createNotificationChannel(notificationChannel);
            }
            notificationManager.notify(InputHelper.getSafeIntId(id), notification);
        }
    }

    private PendingIntent getReadOnlyPendingIntent(long id, @NonNull String url) {
        Intent intent = ReadNotificationService.start(getApplicationContext(), id, url, true);
        return PendingIntent.getService(getApplicationContext(), InputHelper.getSafeIntId(id) / 2, intent,
                PENDING_INTENT_FLAGS);
    }

    private PendingIntent getPendingIntent(long id, @NonNull String url) {
        Intent intent = OpenNotificationActivity.createIntent(getApplicationContext(), id, url);
        return PendingIntent.getActivity(getApplicationContext(), InputHelper.getSafeIntId(id), intent,
                PENDING_INTENT_FLAGS);
    }

    private static class CustomNotificationModel {
        private final Notification notification;
        @Nullable private final Comment comment;

        private CustomNotificationModel(@NonNull Notification notification, @Nullable Comment comment) {
            this.notification = notification;
            this.comment = comment;
        }
    }
}
