package io.github.oldtabby.launcher;

/** The catalogue of widgets: names, icons, default and allowed sizes in grid cells. */
final class Kind {
    interface Maker { WidgetView make(HomeActivity home, Item item); }

    final String type, name, blurb;
    final int icon, w, h, minW, minH, maxW, maxH;
    final Maker maker;

    private Kind(String type, String name, String blurb, int icon, int w, int h, int minW, int minH,
                 int maxW, int maxH, Maker maker) {
        this.type = type; this.name = name; this.blurb = blurb; this.icon = icon;
        this.w = w; this.h = h; this.minW = minW; this.minH = minH; this.maxW = maxW; this.maxH = maxH;
        this.maker = maker;
    }

    static final Kind[] ALL = {
        new Kind("clock", "Clock", "Time, date and temperature", R.drawable.ic_clock, 5, 2, 2, 1, 9, 5, ClockWidget::new),
        new Kind("calendar", "Calendar", "The month at a glance", R.drawable.ic_calendar, 4, 3, 2, 2, 6, 5, CalendarWidget::new),
        new Kind("countdown", "Countdown", "Days left until your dates", R.drawable.ic_hourglass, 3, 3, 2, 2, 6, 5, CountdownWidget::new),
        new Kind("timer", "Timer", "Rings even when the screen is off", R.drawable.ic_timer, 3, 3, 2, 2, 5, 5, TimerWidget::new),
        new Kind("stopwatch", "Stopwatch", "With laps", R.drawable.ic_stopwatch, 3, 3, 2, 2, 5, 5, StopwatchWidget::new),
        new Kind("todo", "To-do", "A short list to tick off", R.drawable.ic_list, 3, 3, 2, 2, 6, 5, TodoWidget::new),
        new Kind("water", "Water", "Daily intake with reminders", R.drawable.ic_droplet, 2, 3, 2, 2, 5, 5, WaterWidget::new),
        new Kind("music", "Music", "What your phone is playing", R.drawable.ic_music, 4, 2, 2, 2, 7, 4, MusicWidget::new),
    };

    static Kind of(String type) {
        for (Kind k : ALL) if (k.type.equals(type)) return k;
        return null;
    }
}
