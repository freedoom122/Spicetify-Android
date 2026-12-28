package com.veyrion.spice;
import android.service.notification.NotificationListenerService;

// Android requires a listener component for media session discovery.
// No notification callbacks or notification contents are used. Browser media is opt-in.
public final class Sessions extends NotificationListenerService {}
