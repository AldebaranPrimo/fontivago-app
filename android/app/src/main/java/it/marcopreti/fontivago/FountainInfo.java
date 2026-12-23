// Turns OpenStreetMap tags (English words such as "seasonal=yes") into the lines shown on a fountain's page. It keeps
// only what matters to someone arriving on foot or by bike with an empty bottle. The sentences are in strings.xml, in each
// language; which one goes with which tag value is decided here. No user interface: it has its own tests.
package it.marcopreti.fontivago;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class FountainInfo {

    // Day first, as in both Italy and Britain.
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Map<String, Integer> SEASONS = Map.of(
            "spring", R.string.season_spring, "summer", R.string.season_summer,
            "autumn", R.string.season_autumn, "winter", R.string.season_winter);

    private FountainInfo() {
    }

    // Its name, if it has one (about one in twenty), otherwise what kind of water point it is.
    static String title(Map<String, String> tags, Texts texts) {
        String name = tags.getOrDefault("name", "");
        if (!name.isBlank()) {
            return name;
        }
        if ("spring".equals(tags.get("natural"))) {
            return texts.get(R.string.kind_spring);
        }
        if ("water_well".equals(tags.get("man_made"))) {
            return texts.get(R.string.kind_well);
        }
        if ("fountain".equals(tags.get("amenity"))) {
            return texts.get(R.string.kind_fountain);
        }
        return texts.get("water_tap".equals(tags.get("man_made")) ? R.string.kind_tap : R.string.kind_drinking_fountain);
    }

    // One line for each thing that is known. For about half the fountains only the location is known: in that case the
    // page says so.
    static List<String> lines(Map<String, String> tags, Texts texts) {
        List<String> lines = new ArrayList<>();
        season(tags.getOrDefault("seasonal", ""), lines, texts);
        openingHours(tags.getOrDefault("opening_hours", ""), lines, texts);
        switch (tags.getOrDefault("bottle", "")) {
            case "yes" -> lines.add(texts.get(R.string.info_bottle_yes));
            case "no" -> lines.add(texts.get(R.string.info_bottle_no));
            default -> { }
        }
        if ("yes".equals(tags.get("fee"))) {
            lines.add(texts.get(R.string.info_fee));
        }
        if ("yes".equals(tags.get("indoor"))) {
            lines.add(texts.get(R.string.info_indoor));
        }
        for (String key : List.of("description", "note")) {
            if (!tags.getOrDefault(key, "").isBlank()) {
                lines.add(texts.get(R.string.info_quoted, tags.get(key)));
            }
        }
        checkDate(tags.getOrDefault("check_date", tags.getOrDefault("survey:date", "")), lines, texts);
        boolean anythingElse = !lines.isEmpty();
        lines.add(0, texts.get(drinkable(tags)));
        if (!anythingElse) {
            lines.add(texts.get(R.string.info_nothing_else));
        }
        return lines;
    }

    private static int drinkable(Map<String, String> tags) {
        if ("conditional".equals(tags.get("drinking_water"))) {
            return R.string.info_drinkable_maybe;
        }
        return switch (tags.getOrDefault("drinking_water:legal", "")) {
            case "yes" -> R.string.info_drinkable_tested;
            case "no" -> R.string.info_not_tested;
            default -> R.string.info_drinkable;
        };
    }

    // The value can be yes, no or a list of seasons separated by semicolons. An unknown season is shown as written.
    private static void season(String value, List<String> lines, Texts texts) {
        if (value.equals("no")) {
            lines.add(texts.get(R.string.info_all_year));
        } else if (value.equals("yes")) {
            lines.add(texts.get(R.string.info_seasonal));
        } else if (!value.isBlank()) {
            List<String> names = new ArrayList<>();
            for (String s : value.split(";")) {
                Integer season = SEASONS.get(s.trim());
                names.add(season == null ? s.trim() : texts.get(season));
            }
            lines.add(texts.get(R.string.info_open_in, list(names, texts)));
        }
    }

    // "spring", "spring and summer", "spring, summer and autumn": commas, and the language's "and" before the last one.
    private static String list(List<String> names, Texts texts) {
        int last = names.size() - 1;
        return last == 0 ? names.get(0)
                : String.join(", ", names.subList(0, last)) + texts.get(R.string.list_and) + names.get(last);
    }

    private static void openingHours(String value, List<String> lines, Texts texts) {
        switch (value) {
            case "" -> { }
            case "24/7" -> lines.add(texts.get(R.string.info_always_open));
            case "closed" -> lines.add(texts.get(R.string.info_closed));
            case "sunrise-sunset" -> lines.add(texts.get(R.string.info_sunrise_sunset));
            default -> lines.add(texts.get(R.string.info_hours, value));
        }
    }

    // Partial dates ("2024-05") are shown as they are.
    private static void checkDate(String date, List<String> lines, Texts texts) {
        if (date.isBlank()) {
            return;
        }
        String shown = date;
        try {
            shown = DATE_FORMAT.format(LocalDate.parse(date));
        } catch (DateTimeParseException ignored) {
            // the original text stays
        }
        lines.add(texts.get(R.string.info_checked, shown));
    }
}
