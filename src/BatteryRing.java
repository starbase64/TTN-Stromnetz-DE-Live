package de.ttn.akkumonitor;

import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.widget.RemoteViews;

public class BatteryRing extends AppWidgetProvider {
    private static int lastLevel = -2;

    private static int level(Intent battery) {
        if (battery == null) return -1;
        int raw = battery.getIntExtra("level", -1);
        int scale = battery.getIntExtra("scale", 0);
        return raw < 0 || raw > scale ? -1 : Math.round(100f * raw / scale);
    }

    static void refreshIfChanged(Context c, Intent battery) {
        int value = level(battery);
        if (value == lastLevel) return;
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, BatteryRing.class));
        render(c, manager, ids, value);
    }

    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        Intent battery = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        render(c, manager, ids, level(battery));
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        onUpdate(c, manager, new int[]{id});
    }

    private static void render(Context c, AppWidgetManager manager, int[] ids, int value) {
        if (ids.length == 0) return;
        String label = value < 0 ? "—" : value + "%";
        // fitCenter scales the square uniformly even in a rectangular host slot.
        Bitmap image = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(12);
        paint.setColor(0x88757575);
        canvas.drawCircle(160, 160, 150, paint);
        paint.setColor(0xff73e3cc);
        canvas.drawArc(10, 10, 310, 310, -90, 3.6f * Math.max(0, value), false, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(128);
        Path glyphs = new Path();
        paint.getTextPath(label, 0, label.length(), 0, 0, glyphs);
        RectF bounds = new RectF();
        glyphs.computeBounds(bounds, true);
        // Keep even the outermost corners of the measured glyphs inside the inner radius.
        float factor = (float)(280 / Math.hypot(bounds.width(), bounds.height()));
        canvas.translate(160, 160);
        canvas.scale(factor, factor);
        canvas.translate(-bounds.centerX(), -bounds.centerY());
        canvas.drawPath(glyphs, paint);

        RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.widget);
        views.setImageViewBitmap(R.id.face, image);
        views.setContentDescription(R.id.face, c.getString(R.string.w_ring) + " " + label);
        views.setOnClickPendingIntent(R.id.face, Widgets.open(c));
        manager.updateAppWidget(ids, views);
        lastLevel = value;
    }
}
