package tw.kurocore.kurogram.skin.editor.ui;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PorterDuff;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.widget.TextView;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;

/**
 * The phone preview's status bar, built from native views: a TextClock with the real time, and icon drawables that follow this
 * device's battery level and network. It is a live look-alike, not the OS status bar: that one belongs to the Activity's window
 * and cannot be placed inside a scaled preview, so the Studio's own window status bar is never touched by it.
 * Colours come from the draft (background, light or dark icons). Listeners are removed in release().
 */
final class StatusBarPreview extends LinearLayout {
    private final TextClock clock;
    private final ImageView signal, wifi, battery, alarm, ringer, bolt;
    private final TextView percent;
    private final LayerDrawable batteryDrawable;
    private final ConnectivityManager connectivity;
    private ConnectivityManager.NetworkCallback networkCallback;
    private BroadcastReceiver batteryReceiver;
    private boolean released;

    StatusBarPreview(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setClickable(false);
        int pad = AndroidUtilities.dp(14);
        setPadding(pad, 0, pad, 0);
        clock = new TextClock(context);
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(13);
        clock.setTypeface(AndroidUtilities.bold());
        clock.setIncludeFontPadding(false);
        addView(clock, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        signal = icon(context, R.drawable.studio_sb_signal, 12);
        wifi = icon(context, R.drawable.studio_sb_wifi, 14);
        batteryDrawable = new LayerDrawable(new Drawable[]{
                ContextCompat.getDrawable(context, R.drawable.studio_sb_battery_outline).mutate(),
                new ClipDrawable(ContextCompat.getDrawable(context, R.drawable.studio_sb_battery_fill).mutate(), Gravity.START, ClipDrawable.HORIZONTAL)});
        battery = new ImageView(context);
        battery.setImageDrawable(batteryDrawable);
        alarm = icon(context, R.drawable.studio_sb_alarm, 14);
        ringer = icon(context, R.drawable.studio_sb_silent, 14);
        bolt = icon(context, R.drawable.studio_sb_bolt, 10);
        percent = new TextView(context);
        percent.setTextSize(12);
        percent.setIncludeFontPadding(false);
        addView(alarm, lp(14, 0));
        addView(ringer, lp(14, 4));
        addView(wifi, lp(14, 6));
        addView(signal, lp(12, 4));
        addView(percent, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        ((LayoutParams) percent.getLayoutParams()).leftMargin = AndroidUtilities.dp(6);
        addView(bolt, lp(9, 0));
        addView(battery, lp(20, 2));
        connectivity = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        setIcons(true);
    }

    private ImageView icon(Context c, int res, int dp) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        return v;
    }

    private LayoutParams lp(int widthDp, int startDp) {
        LayoutParams p = new LayoutParams(AndroidUtilities.dp(widthDp), AndroidUtilities.dp(14));
        p.leftMargin = AndroidUtilities.dp(startDp);
        return p;
    }

    /** The draft's look: the bar colour and whether the icons are light (for dark bars) or dark (for light bars). */
    void apply(int background, boolean lightIcons) {
        setBackgroundColor(background);
        setIcons(lightIcons);
    }

    private void setIcons(boolean light) {
        int c = light ? 0xFFFFFFFF : 0xFF1A1A1A;
        clock.setTextColor(c);
        percent.setTextColor(c);
        for (ImageView v : new ImageView[]{signal, wifi, battery, alarm, ringer, bolt}) {
            v.setColorFilter(c, PorterDuff.Mode.SRC_IN);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (released) {
            return;
        }
        try {
            batteryReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) {
                        showBattery(intent);
                    } else {
                        showOther();
                    }
                }
            };
            IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
            f.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
            showBattery(getContext().registerReceiver(batteryReceiver, f));
            showOther();
        } catch (Throwable ignored) {
            batteryReceiver = null;
        }
        try {
            if (connectivity != null) {
                networkCallback = new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onAvailable(Network n) {
                        post(() -> showNetwork());
                    }

                    @Override
                    public void onLost(Network n) {
                        post(() -> showNetwork());
                    }

                    @Override
                    public void onCapabilitiesChanged(Network n, NetworkCapabilities caps) {
                        post(() -> showNetwork());
                    }
                };
                connectivity.registerDefaultNetworkCallback(networkCallback);
            }
        } catch (Throwable ignored) {
            networkCallback = null; // no permission or no service: the icons just keep their last state
        }
        showNetwork();
    }

    @Override
    protected void onDetachedFromWindow() {
        unregister();
        super.onDetachedFromWindow();
    }

    private void showBattery(Intent i) {
        if (i == null) {
            return;
        }
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        bolt.setVisibility(status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL ? VISIBLE : GONE);
        if (level >= 0 && scale > 0) {
            percent.setText(Math.round(level * 100f / scale) + "%");
            batteryDrawable.getDrawable(1).setLevel(Math.max(500, level * 10000 / scale)); // never an empty-looking cell
        }
    }

    /** The alarm clock icon (an alarm is set) and the silent / vibrate icon, as the real status bar shows them. */
    private void showOther() {
        try {
            AlarmManager am = (AlarmManager) getContext().getSystemService(Context.ALARM_SERVICE);
            alarm.setVisibility(am != null && am.getNextAlarmClock() != null ? VISIBLE : GONE);
        } catch (Throwable t) {
            alarm.setVisibility(GONE);
        }
        try {
            AudioManager au = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            int mode = au != null ? au.getRingerMode() : AudioManager.RINGER_MODE_NORMAL;
            ringer.setVisibility(mode == AudioManager.RINGER_MODE_NORMAL ? GONE : VISIBLE);
            ringer.setImageResource(mode == AudioManager.RINGER_MODE_VIBRATE ? R.drawable.studio_sb_vibrate : R.drawable.studio_sb_silent);
        } catch (Throwable t) {
            ringer.setVisibility(GONE);
        }
    }

    private void showNetwork() {
        boolean wifiOn = false, any = false;
        try {
            Network n = connectivity != null ? connectivity.getActiveNetwork() : null;
            NetworkCapabilities caps = n != null ? connectivity.getNetworkCapabilities(n) : null;
            any = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            wifiOn = any && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        } catch (Throwable ignored) {
        }
        wifi.setImageResource(any && wifiOn ? R.drawable.studio_sb_wifi : R.drawable.studio_sb_wifi_off);
        wifi.setVisibility(any && !wifiOn ? GONE : VISIBLE); // on mobile data the signal bars carry it
        signal.setVisibility(VISIBLE); // like a phone: the signal bars stay, with or without wifi
        signal.setAlpha(any ? 1f : 0.4f);
    }

    private void unregister() {
        try {
            if (batteryReceiver != null) {
                getContext().unregisterReceiver(batteryReceiver);
            }
        } catch (Throwable ignored) {
        }
        batteryReceiver = null;
        try {
            if (networkCallback != null && connectivity != null) {
                connectivity.unregisterNetworkCallback(networkCallback);
            }
        } catch (Throwable ignored) {
        }
        networkCallback = null;
    }

    /** Called when the preview host is dropped: listeners are removed even if the view was never detached. */
    void release() {
        released = true;
        unregister();
    }
}
