package com.sqube.mocklocation;

import android.text.format.DateFormat;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.io.IOException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** List of scheduled places, and the form to add or change one. */
final class ScheduleSheet {
    private final MapActivity activity;
    /** Places to choose from; the first is the point under the pin. */
    private final List<Place> places;
    private final BottomSheetDialog sheet;

    /** Route planned on the map, offered for new schedules; may be null. */
    private final Trip mapTrip;
    private final String mapFrom, mapTo;

    ScheduleSheet(MapActivity activity, List<Place> places, Trip mapTrip, String mapFrom, String mapTo) {
        this.mapTrip = mapTrip;
        this.mapFrom = mapFrom;
        this.mapTo = mapTo;
        this.activity = activity;
        this.places = places;
        sheet = new BottomSheetDialog(activity);
        sheet.setContentView(R.layout.sheet_schedule);
        sheet.findViewById(R.id.schedule_add).setOnClickListener(v -> edit(null));
        fill();
        sheet.show();
    }

    private void fill() {
        List<Schedule> all = Schedule.load(activity);
        LinearLayout list = sheet.findViewById(R.id.schedule_list);
        list.removeAllViews();
        sheet.findViewById(R.id.schedule_empty).setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);
        for (Schedule s : all) {
            View row = activity.getLayoutInflater().inflate(R.layout.row_schedule, list, false);
            ((TextView) row.findViewById(R.id.schedule_name)).setText(
                    s.path == null ? s.name : s.startName + " → " + s.name);
            ((TextView) row.findViewById(R.id.schedule_when)).setText(describe(s));
            MaterialSwitch on = row.findViewById(R.id.schedule_on);
            on.setContentDescription(s.name);
            on.setChecked(s.on);
            on.setOnCheckedChangeListener((b, checked) -> {
                s.on = checked;
                save(s);
            });
            row.setOnClickListener(v -> edit(s));
            list.addView(row);
        }
    }

    private void save(Schedule s) {
        if (s.on && !activity.readyToSchedule()) {
            s.on = false;
            Schedule.save(activity, s);
            fill();
            return;
        }
        Schedule.save(activity, s);
        fill();
        if (s.on) activity.askExactTime();
    }

    private String describe(Schedule s) {
        String time = s.to < 0 ? activity.getString(R.string.schedule_from, clock(s.from))
                : activity.getString(R.string.schedule_from_to, clock(s.from), clock(s.to));
        String speed = s.path == null ? "" : " · " + activity.getString(R.string.speed, s.kmh);
        return time + " · " + days(s) + speed;
    }

    private String days(Schedule s) {
        if (s.days == 127) return activity.getString(R.string.every_day);
        if (s.days == 0) {
            if (!s.on) return activity.getString(R.string.once);
            ZoneId z = ZoneId.systemDefault();
            LocalDate d = Instant.ofEpochMilli(s.once).atZone(z).toLocalDate(), today = LocalDate.now(z);
            return activity.getString(d.equals(today.plusDays(1)) ? R.string.once_tomorrow : R.string.once_today);
        }
        StringBuilder b = new StringBuilder();
        for (DayOfWeek d : DayOfWeek.values()) {
            if ((s.days & 1 << d.getValue() - 1) == 0) continue;
            if (b.length() > 0) b.append(", ");
            b.append(d.getDisplayName(TextStyle.SHORT, Locale.getDefault()));
        }
        return b.toString();
    }

    private String clock(int minute) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, minute / 60);
        c.set(Calendar.MINUTE, minute % 60);
        return DateFormat.getTimeFormat(activity).format(c.getTime());
    }

    // ---- Form ------------------------------------------------------------------------------

    private void edit(Schedule old) {
        int[] from = {old != null ? old.from : soon()}, to = {old != null ? old.to : -1};
        Place[] at = {old != null ? new Place(old.name, "", old.lat, old.lng) : places.get(0)};

        View form = activity.getLayoutInflater().inflate(R.layout.form_schedule, null);
        MaterialButton place = form.findViewById(R.id.form_place), start = form.findViewById(R.id.form_from),
                end = form.findViewById(R.id.form_to), noEnd = form.findViewById(R.id.form_no_end);
        ChipGroup week = form.findViewById(R.id.form_days);
        TextView hint = form.findViewById(R.id.form_hint);

        MaterialButtonToggleGroup mode = form.findViewById(R.id.form_mode);
        MaterialButton begin = form.findViewById(R.id.form_begin);
        Slider speed = form.findViewById(R.id.form_speed);
        TextView speedText = form.findViewById(R.id.form_speed_text);
        Chip roads = form.findViewById(R.id.form_roads), loop = form.findViewById(R.id.form_loop);
        Place[] first = {old != null && old.path != null
                ? new Place(old.startName, "", old.path.points.get(0)[0], old.path.points.get(0)[1])
                : places.get(places.size() > 1 ? 1 : 0)};
        if (old != null) {
            speed.setValue(old.kmh);
            roads.setChecked(old.roads);
            loop.setChecked(old.loop);
            if (old.path != null) mode.check(R.id.form_travel);
        }

        Trip kept = old != null ? old.path : mapTrip;
        Chip keep = form.findViewById(R.id.form_keep);
        keep.setChecked(kept != null);
        if (old == null && kept != null) {
            mode.check(R.id.form_travel);
            speed.setValue(MockService.speedKmh);
            loop.setChecked(MockService.backAndForth);
        }

        Runnable show = () -> {
            boolean travel = mode.getCheckedButtonId() == R.id.form_travel;
            form.findViewById(R.id.form_begin_box).setVisibility(travel ? View.VISIBLE : View.GONE);
            form.findViewById(R.id.form_speed_box).setVisibility(travel ? View.VISIBLE : View.GONE);
            ((TextView) form.findViewById(R.id.form_place_label)).setText(travel ? R.string.travel_to : R.string.place_label);
            boolean fixed = travel && kept != null && keep.isChecked();
            keep.setVisibility(travel && kept != null ? View.VISIBLE : View.GONE);
            keep.setText(activity.getString(old != null ? R.string.keep_route : R.string.use_map_route,
                    old != null ? old.startName : mapFrom, old != null ? old.name : mapTo));
            roads.setVisibility(fixed ? View.GONE : View.VISIBLE);
            place.setVisibility(fixed ? View.GONE : View.VISIBLE);
            form.findViewById(R.id.form_place_label).setVisibility(fixed ? View.GONE : View.VISIBLE);
            if (fixed) form.findViewById(R.id.form_begin_box).setVisibility(View.GONE);
            begin.setText(first[0].name);
            speedText.setText(activity.getString(R.string.speed, Math.round(speed.getValue())));
            place.setText(at[0].name);
            start.setText(clock(from[0]));
            end.setText(to[0] < 0 ? activity.getString(R.string.until_stopped) : clock(to[0]));
            noEnd.setVisibility(to[0] < 0 ? View.GONE : View.VISIBLE);
            boolean nextDay = to[0] >= 0 && to[0] <= from[0];
            hint.setText(nextDay ? R.string.ends_next_day : R.string.days_hint);
        };
        for (DayOfWeek d : DayOfWeek.values()) {
            Chip c = (Chip) activity.getLayoutInflater().inflate(R.layout.chip_day, week, false);
            c.setText(d.getDisplayName(TextStyle.SHORT, Locale.getDefault()));
            c.setChecked(old != null && (old.days & 1 << d.getValue() - 1) != 0);
            week.addView(c);
        }
        show.run();

        mode.addOnButtonCheckedListener((g, id, on) -> {
            if (on) show.run();
        });
        speed.addOnChangeListener((s, value, user) -> show.run());
        keep.setOnCheckedChangeListener((b, on) -> show.run());
        start.setOnClickListener(v -> pick(R.string.start_time, from[0], m -> {
            from[0] = m;
            show.run();
        }));
        end.setOnClickListener(v -> pick(R.string.end_time, to[0] < 0 ? (from[0] + 60) % 1440 : to[0], m -> {
            to[0] = m;
            show.run();
        }));
        noEnd.setOnClickListener(v -> {
            to[0] = -1;
            show.run();
        });

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(activity)
                .setTitle(old == null ? R.string.schedule_new : R.string.schedule_edit).setView(form)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save, null);
        if (old != null) b.setNeutralButton(R.string.delete, (d, w) -> {
            Schedule.delete(activity, old);
            fill();
        });
        AlertDialog dialog = b.show();
        place.setOnClickListener(v -> choose(dialog, at, show));
        begin.setOnClickListener(v -> choose(dialog, first, show));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (to[0] == from[0]) {
                hint.setText(R.string.same_time);
                return;
            }
            Schedule s = new Schedule();
            if (old != null) s.id = old.id;
            s.name = at[0].name;
            s.lat = at[0].lat;
            s.lng = at[0].lng;
            s.from = from[0];
            s.to = to[0];
            for (int i = 0; i < week.getChildCount(); i++) {
                if (((Chip) week.getChildAt(i)).isChecked()) s.days |= 1 << i;
            }
            if (mode.getCheckedButtonId() != R.id.form_travel) {
                dialog.dismiss();
                save(s);
                return;
            }
            s.kmh = Math.round(speed.getValue());
            s.loop = loop.isChecked();
            if (kept != null && keep.isChecked()) {
                double[] stop = kept.points.get(kept.points.size() - 1);
                s.path = kept;
                s.startName = old != null ? old.startName : mapFrom;
                s.name = old != null ? old.name : mapTo;
                s.lat = stop[0];
                s.lng = stop[1];
                s.roads = kept.onRoads;
                dialog.dismiss();
                save(s);
                return;
            }
            if (Trip.metres(first[0].lat, first[0].lng, s.lat, s.lng) < 5) {
                hint.setText(R.string.same_place);
                return;
            }
            s.startName = first[0].name;
            s.roads = roads.isChecked();
            List<double[]> ends = Arrays.asList(
                    new double[]{first[0].lat, first[0].lng}, new double[]{s.lat, s.lng});
            if (!s.roads) {
                s.path = new Trip(ends, false);
                dialog.dismiss();
                save(s);
                return;
            }
            // The road is fetched now and stored, so the trip needs no internet when it starts.
            v.setEnabled(false);
            hint.setText(R.string.trip_routing);
            new Thread(() -> {
                Trip path;
                try {
                    path = Trip.fetch(ends, s.kmh);
                } catch (IOException e) {
                    path = null;
                }
                s.path = path;
                activity.runOnUiThread(() -> {
                    if (!dialog.isShowing()) return; // cancelled meanwhile
                    v.setEnabled(true);
                    if (s.path == null) {
                        hint.setText(R.string.route_failed);
                        return;
                    }
                    dialog.dismiss();
                    save(s);
                });
            }).start();
        });
    }

    private void choose(AlertDialog form, Place[] target, Runnable done) {
        List<Place> options = new ArrayList<>(places);
        boolean listed = false;
        for (Place p : options) listed |= p.isAt(target[0].lat, target[0].lng);
        if (!listed) options.add(0, target[0]);
        String[] names = new String[options.size() + 1];
        names[0] = activity.getString(R.string.pick_on_map);
        for (int i = 1; i < names.length; i++) names[i] = options.get(i - 1).name;
        new MaterialAlertDialogBuilder(activity).setTitle(R.string.choose_place)
                .setItems(names, (d, i) -> {
                    if (i > 0) {
                        target[0] = options.get(i - 1);
                        done.run();
                        return;
                    }
                    form.hide(); // keeps everything already filled in
                    sheet.hide();
                    activity.pickOnMap(target[0], picked -> {
                        if (picked != null) target[0] = picked;
                        done.run();
                        sheet.show();
                        form.show();
                    });
                }).show();
    }

    /** The next five-minute mark at least a minute away. */
    private static int soon() {
        LocalTime t = LocalTime.now();
        return ((t.getHour() * 60 + t.getMinute() + 1) / 5 * 5 + 5) % 1440;
    }

    private void pick(int title, int minute, IntConsumer done) {
        MaterialTimePicker p = new MaterialTimePicker.Builder().setTitleText(title)
                .setTimeFormat(DateFormat.is24HourFormat(activity) ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                .setHour(minute / 60).setMinute(minute % 60).build();
        p.addOnPositiveButtonClickListener(v -> done.accept(p.getHour() * 60 + p.getMinute()));
        p.show(activity.getSupportFragmentManager(), "time");
    }
}
