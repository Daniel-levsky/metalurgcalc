package ru.spmi.metcalc.io;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.InputMode;
import ru.spmi.metcalc.model.JournalRow;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * JSON (Gson): массив объектов {id, createdAt, author, status, results{…}, input{…}}.
 * При импорте берётся объект input (или сам элемент массива); отсутствующие поля — из контрольного примера.
 */
public class JsonFormat implements ExchangeFormat {
    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    @Override public String title() { return "JSON"; }
    @Override public String extension() { return "json"; }

    @Override
    public void write(List<ExportRecord> records, Path file) throws IOException {
        JsonArray arr = new JsonArray();
        for (ExportRecord r : records) {
            JsonObject o = new JsonObject();
            JournalRow j = r.row();
            if (j != null) {
                o.addProperty("id", j.id());
                o.addProperty("createdAt", j.createdAt());
                o.addProperty("author", j.author());
                o.addProperty("status", j.status().name());
                JsonObject res = new JsonObject();
                res.addProperty("casterType", j.casterType());
                res.addProperty("strands", j.strands());
                res.addProperty("liquidDepth", j.liquidDepth());
                res.addProperty("radius", j.radius());
                res.addProperty("waterFlow", j.waterFlow());
                res.addProperty("nozzles", j.nozzles());
                o.add("results", res);
            }
            o.add("input", gson.toJsonTree(r.input()));
            arr.add(o);
        }
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            gson.toJson(arr, w);
        }
    }

    @Override
    public List<ParsedRow> read(Path file) throws IOException {
        JsonElement root;
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(r);
        } catch (JsonParseException e) {
            throw new IOException("файл не является корректным JSON: " + e.getMessage(), e);
        }
        JsonArray arr;
        if (root.isJsonArray()) arr = root.getAsJsonArray();
        else if (root.isJsonObject()) {
            arr = new JsonArray();
            arr.add(root);
        } else throw new IOException("ожидается массив объектов");
        List<ParsedRow> out = new ArrayList<>();
        for (int i = 0; i < arr.size(); i++) {
            JsonElement e = arr.get(i);
            try {
                JsonObject o = e.getAsJsonObject();
                JsonObject src = o.has("input") ? o.getAsJsonObject("input") : o;
                CastingInput in = gson.fromJson(src, CastingInput.class);
                if (in.getBilletType() == null || in.getMouldType() == null || in.getZoneLengthMethod() == null || in.getNozzleType() == null) {
                    throw new IllegalArgumentException("неизвестное значение в одном из полей billetType, mouldType, zoneLengthMethod, nozzleType");
                }
                if (in.getSteelGrade() == null) throw new IllegalArgumentException("не указана марка стали steelGrade");
                if (in.getTitle() == null || in.getTitle().isBlank()) in.setTitle("Импорт, запись " + (i + 1));
                in.setMode(InputMode.FILE);
                out.add(new ParsedRow(i + 1, in, null));
            } catch (IllegalArgumentException ex) {
                out.add(new ParsedRow(i + 1, null, ex.getMessage()));
            } catch (RuntimeException ex) {
                out.add(new ParsedRow(i + 1, null, "запись не разобрана: " + ex.getMessage()));
            }
        }
        return out;
    }
}
