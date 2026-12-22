package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.catalog.CatalogResponse;
import io.github.gustavothemyus.vestiarium.catalog.CatalogService;
import io.github.gustavothemyus.vestiarium.catalog.CatalogType;
import io.github.gustavothemyus.vestiarium.look.LookResponse;
import io.github.gustavothemyus.vestiarium.look.LookService;
import io.github.gustavothemyus.vestiarium.occasion.OccasionService;
import io.github.gustavothemyus.vestiarium.piece.PieceResponse;
import io.github.gustavothemyus.vestiarium.piece.PieceService;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.schedule.ScheduleDay;
import io.github.gustavothemyus.vestiarium.schedule.ScheduleService;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.shared.Dates;
import io.github.gustavothemyus.vestiarium.shared.Lang;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * What the app asks the text AI. Everything it receives is read with the person's id, and everything it answers
 * is checked against what that person really has: an id or a catalog value that does not exist is dropped.
 */
@Service
public class AssistantService {

    public record PieceSuggestion(String name, Long categoryId, Slot slot, Long primaryColorId, Long secondaryColorId,
                                  Long patternId, Long fabricId, Long sleeveLengthId, Integer formality,
                                  Integer thermalBand, String pieceLength, String brand) {
    }

    public record DayPick(Long lookId, String reason) {
    }

    /** The forecast of one day, sent by the app (it is read from the device's own location). */
    public record DayForecast(LocalDate date, Double maxTemp, Double minTemp) {
    }

    private final GeminiText gemini;
    private final CatalogService catalogs;
    private final OccasionService occasions;
    private final PieceService pieces;
    private final LookService looks;
    private final ScheduleService schedule;
    private final TasteService taste;

    public AssistantService(GeminiText gemini, CatalogService catalogs, OccasionService occasions, PieceService pieces,
                            LookService looks, ScheduleService schedule, TasteService taste) {
        this.gemini = gemini;
        this.catalogs = catalogs;
        this.occasions = occasions;
        this.pieces = pieces;
        this.looks = looks;
        this.schedule = schedule;
        this.taste = taste;
    }

    /** Fills in the registration form from the photo, choosing only among the person's own catalog values. */
    public PieceSuggestion describePiece(Long userId, byte[] photo, String type) {
        var categories = active(userId, CatalogType.CATEGORY);
        var colors = active(userId, CatalogType.COLOR);
        var patterns = active(userId, CatalogType.PATTERN);
        var fabrics = active(userId, CatalogType.FABRIC);
        var sleeves = active(userId, CatalogType.SLEEVE_LENGTH);

        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("name", text());
        fields.put("category", choice(categories));
        fields.put("primaryColor", choice(colors));
        fields.put("secondaryColor", choice(colors));
        fields.put("pattern", choice(patterns));
        fields.put("fabric", choice(fabrics));
        fields.put("sleeveLength", choice(sleeves));
        fields.put("formality", Map.of("type", "INTEGER"));
        fields.put("thermalBand", Map.of("type", "INTEGER"));
        fields.put("pieceLength", text());
        fields.put("brand", text());
        JsonNode a = gemini.ask("""
                The photo shows one item of clothing, footwear, bag or accessory from a personal wardrobe. Describe
                it to register it. Omit any field you cannot see or are not sure about; never guess a brand that is
                not written on the item. secondaryColor only if there is a clearly visible second color.
                formality: 1 sleepwear, 2 gym or home, 3 neat everyday casual (most T-shirts, jeans and sneakers),
                4 office or dinner, 5 ceremony. thermalBand: 1 very airy, 2 light, 3 medium (long sleeves in cotton
                or knit), 4 warm (sweater, jacket), 5 heavy coat. name is short (up to 5 words) and pieceLength is one or two words such as
                "midi" or "curto"; write both in %s.""".formatted(language()), photo, type, object(fields, "category"));

        var category = find(categories, a, "category");
        return new PieceSuggestion(clip(a, "name", 120), id(category), category == null ? null : category.defaultSlot(),
                id(find(colors, a, "primaryColor")), id(find(colors, a, "secondaryColor")), id(find(patterns, a, "pattern")),
                id(find(fabrics, a, "fabric")), id(find(sleeves, a, "sleeveLength")), level(a, "formality"),
                level(a, "thermalBand"), clip(a, "pieceLength", 30), clip(a, "brand", 80));
    }

    /** Three names for a look made of these pieces. */
    public List<String> lookNames(Long userId, List<Long> pieceIds) {
        String items = pieceIds.stream().distinct().limit(10)
                .map(id -> describe(userId, pieces.detail(userId, id))).collect(Collectors.joining("\n"));
        JsonNode a = gemini.ask("Suggest 3 short and different names (up to 4 words each) for an outfit made of:\n"
                + items + taste.forPrompt(userId) + "\nWrite in " + language() + ".",
                object(Map.of("names", Map.of("type", "ARRAY", "items", text())), "names"));
        return lines(a.path("names"), 3, 120);
    }

    /** A short styling tip about a saved look. */
    public String lookTip(Long userId, Long lookId) {
        LookResponse look = looks.detail(userId, lookId);
        JsonNode a = gemini.ask("You are a personal stylist. In up to 2 short sentences, give one practical tip about "
                + "this outfit (how to wear it, or what would complete it). Do not praise, do not invent pieces the "
                + "person has. If the person's taste is known, let it shape the tip. Outfit:\n" + items(userId, look)
                + taste.forPrompt(userId) + "\nWrite in " + language() + ".",
                object(Map.of("tip", text()), "tip"));
        return a.path("tip").asString("");
    }

    /** Chooses one of the saved looks for a day of the calendar, avoiding what was worn around it. */
    public DayPick pickForDay(Long userId, LocalDate date, Double maxTemp, Double minTemp) {
        List<LookResponse> options = looks.list(userId, false).stream()
                .filter(l -> !l.incomplete() && !l.items().isEmpty()).limit(30).toList();
        if (options.isEmpty()) {
            throw new BusinessException(HttpStatus.CONFLICT, "NO_LOOKS", "Salve um look antes de pedir uma sugestão", null);
        }
        var names = occasions.list(userId, false);
        StringBuilder list = new StringBuilder();
        for (LookResponse l : options) {
            String when = names.stream().filter(o -> l.occasionIds().contains(o.id())).map(o -> o.name())
                    .collect(Collectors.joining(", "));
            list.append("id ").append(l.id()).append(l.favorite() ? " (favorite)" : "").append(", for: ")
                    .append(when.isEmpty() ? "any occasion" : when).append("\n").append(items(userId, l));
        }
        String around = schedule.nextDays(userId, Dates.today()).stream()
                .filter(d -> d.look() != null && Math.abs(d.date().toEpochDay() - date.toEpochDay()) <= 3)
                .map(d -> d.date() + ": id " + d.look().id()).collect(Collectors.joining("; "));
        JsonNode a = gemini.ask("Choose one outfit for " + date + " (" + date.getDayOfWeek() + "). Prefer one fit for "
                + "that kind of day, with all pieces available and not already scheduled close to it, and the one that best fits "
                + "the person's taste when it is known." + weatherRule(forecastLine(maxTemp, minTemp)) + taste.forPrompt(userId)
                + "\nScheduled around: "
                + (around.isEmpty() ? "nothing" : around) + "\nOutfits:\n" + list + "Give the reason in one short sentence in "
                + language() + ", without mentioning ids.",
                object(Map.of("lookId", Map.of("type", "STRING",
                        "enum", options.stream().map(l -> String.valueOf(l.id())).toList()), "reason", text()),
                        "lookId", "reason"));
        long chosen = a.path("lookId").asLong(0);
        LookResponse look = options.stream().filter(l -> l.id() == chosen).findFirst().orElse(options.getFirst());
        return new DayPick(look.id(), look.id() == chosen ? a.path("reason").asString("") : "");
    }

    public record Ranked(int index, String reason) {
    }

    /**
     * Puts the looks the rules proposed in the order that fits the person's taste. It only reorders what it
     * received: every piece is read with the person's id and an index that does not exist is dropped.
     */
    public List<Ranked> rank(Long userId, List<List<Long>> proposed) {
        if (taste.list(userId).isEmpty()) {
            throw new BusinessException(HttpStatus.CONFLICT, "NO_TASTE", "Ensine o seu gosto à IA no chat antes de ordenar", null);
        }
        List<List<Long>> options = proposed.stream().limit(8).toList();
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < options.size(); i++) {
            list.append("index ").append(i).append(":\n");
            options.get(i).stream().distinct().limit(10)
                    .forEach(id -> list.append("- ").append(describe(userId, pieces.detail(userId, id))).append("\n"));
        }
        List<String> indices = java.util.stream.IntStream.range(0, options.size()).mapToObj(String::valueOf).toList();
        JsonNode a = gemini.ask("Order these outfits from the best to the worst fit for this person's taste, using every "
                + "index once. Give for each a reason of one short sentence about how it fits or not their taste, in "
                + language() + ", without mentioning indexes." + taste.forPrompt(userId) + "\nOutfits:\n" + list,
                object(Map.of("ranking", Map.of("type", "ARRAY", "items", object(Map.of(
                        "index", Map.of("type", "STRING", "enum", indices), "reason", text()), "index", "reason"))),
                        "ranking"));
        List<Ranked> out = new ArrayList<>();
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (JsonNode n : a.path("ranking")) {
            int i = n.path("index").asInt(-1);
            if (i >= 0 && i < options.size() && seen.add(i)) {
                String reason = n.path("reason").asString("").trim();
                out.add(new Ranked(i, reason.substring(0, Math.min(200, reason.length()))));
            }
        }
        for (int i = 0; i < options.size(); i++) {
            if (seen.add(i)) {
                out.add(new Ranked(i, ""));
            }
        }
        return out;
    }

    /** What to prepare for the looks of the next seven days. */
    public List<String> weekReminders(Long userId, List<DayForecast> forecasts) {
        List<ScheduleDay> week = schedule.nextDays(userId, Dates.today()).stream().limit(7).toList();
        StringBuilder plan = new StringBuilder();
        for (ScheduleDay d : week) {
            if (d.look() != null) {
                plan.append(d.date()).append(" (").append(d.date().getDayOfWeek()).append("):\n").append(items(userId, d.look()));
            }
        }
        if (plan.isEmpty()) {
            return List.of(Lang.t("Nenhum look agendado nos próximos 7 dias."));
        }
        JsonNode a = gemini.ask("Today is " + Dates.today() + ". These are the outfits scheduled for the next 7 days. "
                + "Write up to 4 short reminders, only about real problems visible in the list: a piece marked IN USE that "
                + "must be washed or freed before its day, or the same top, bottom or dress repeated on days close to each "
                + "other (shoes, bags and accessories may repeat). Never tell the person to check or wash anything else. "
                + "If there is no such problem, answer an empty list. Name the day by weekday." + weekWeather(forecasts) + "\n" + plan
                + "Write in " + language() + ".",
                object(Map.of("reminders", Map.of("type", "ARRAY", "items", text())), "reminders"));
        List<String> reminders = lines(a.path("reminders"), 4, 200);
        return reminders.isEmpty() ? List.of(Lang.t("Tudo certo para os looks agendados nesta semana.")) : reminders;
    }

    private static final double HOT = 28.0;
    private static final double COLD = 15.0;

    /** "high of 30 °C, low of 18 °C" from what the app sent, or empty when it is missing or absurd. */
    private static String forecastLine(Double max, Double min) {
        boolean okMax = max != null && max > -60 && max < 60;
        boolean okMin = min != null && min > -60 && min < 60;
        if (!okMax && !okMin) {
            return "";
        }
        return (okMax ? "high of " + Math.round(max) + " °C" : "") + (okMax && okMin ? ", " : "")
                + (okMin ? "low of " + Math.round(min) + " °C" : "");
    }

    private static String weatherRule(String forecast) {
        if (forecast.isEmpty()) {
            return "";
        }
        return "\nForecast for that day: " + forecast + ". The warmth of each piece goes from 1 (airy) to 5 (heavy coat): "
                + "with a high of " + (int) HOT + " °C or more avoid pieces of warmth 4 or 5, and with a low of "
                + (int) COLD + " °C or less prefer an outfit with a warm layer. Weigh this with the rest.";
    }

    private static String weekWeather(List<DayForecast> forecasts) {
        if (forecasts == null || forecasts.isEmpty()) {
            return "";
        }
        String lines = forecasts.stream().filter(f -> f != null && f.date() != null).limit(14)
                .map(f -> f.date() + ": " + forecastLine(f.maxTemp(), f.minTemp())).filter(s -> !s.endsWith(": "))
                .collect(Collectors.joining("\n"));
        if (lines.isEmpty()) {
            return "";
        }
        return " A reminder is also allowed when a scheduled outfit clearly does not fit that day's forecast: pieces of warmth "
                + "4 or 5 on a day with a high of " + (int) HOT + " °C or more, or only airy pieces (warmth 1 or 2) "
                + "with a low of " + (int) COLD + " °C or less.\nForecast:\n" + lines;
    }

    private String items(Long userId, LookResponse look) {
        return look.items().stream().map(i -> "- " + describe(userId, pieces.detail(userId, i.id())) + "\n")
                .collect(Collectors.joining());
    }

    private String describe(Long userId, PieceResponse p) {
        List<String> parts = new ArrayList<>();
        add(parts, userId, CatalogType.CATEGORY, p.categoryId());
        add(parts, userId, CatalogType.COLOR, p.primaryColorId());
        add(parts, userId, CatalogType.PATTERN, p.patternId());
        add(parts, userId, CatalogType.FABRIC, p.fabricId());
        add(parts, userId, CatalogType.FABRIC, p.secondaryFabricId());
        if (p.thermalBand() != null) {
            parts.add("warmth " + p.thermalBand());
        }
        if (p.name() != null) {
            parts.add("\"" + p.name() + "\"");
        }
        if (!p.available()) {
            parts.add("IN USE");
        }
        return String.join(", ", parts);
    }

    private void add(List<String> parts, Long userId, CatalogType type, Long id) {
        if (id != null) {
            catalogs.list(type, userId, true).stream().filter(c -> c.id().equals(id)).findFirst()
                    .ifPresent(c -> parts.add(c.name()));
        }
    }

    private List<CatalogResponse> active(Long userId, CatalogType type) {
        return catalogs.list(type, userId, false);
    }

    private static String language() {
        return Lang.english() ? "English" : "Brazilian Portuguese";
    }

    private static Map<String, Object> text() {
        return Map.of("type", "STRING");
    }

    private static Map<String, Object> choice(List<CatalogResponse> values) {
        return values.isEmpty() ? text() : Map.of("type", "STRING", "enum", values.stream().map(CatalogResponse::name).toList());
    }

    private static Map<String, Object> object(Map<String, Object> properties, String... required) {
        return Map.of("type", "OBJECT", "properties", properties, "required", List.of(required));
    }

    private static CatalogResponse find(List<CatalogResponse> values, JsonNode answer, String field) {
        String name = answer.path(field).asString("");
        return values.stream().filter(v -> v.name().equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    private static Long id(CatalogResponse value) {
        return value == null ? null : value.id();
    }

    private static Integer level(JsonNode answer, String field) {
        int n = answer.path(field).asInt(0);
        return n >= 1 && n <= 5 ? n : null;
    }

    private static String clip(JsonNode answer, String field, int max) {
        String s = answer.path(field).asString("").trim();
        return s.isEmpty() ? null : s.substring(0, Math.min(max, s.length()));
    }

    private static List<String> lines(JsonNode array, int count, int max) {
        List<String> out = new ArrayList<>();
        for (JsonNode n : array) {
            String s = n.asString("").trim();
            if (!s.isEmpty() && out.size() < count) {
                out.add(s.substring(0, Math.min(max, s.length())));
            }
        }
        return out;
    }
}
