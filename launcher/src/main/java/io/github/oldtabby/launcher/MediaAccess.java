package io.github.oldtabby.launcher;

import android.service.notification.NotificationListenerService;

/** Android only shows media sessions to apps with notification access. This reads no notifications. */
public final class MediaAccess extends NotificationListenerService {}
