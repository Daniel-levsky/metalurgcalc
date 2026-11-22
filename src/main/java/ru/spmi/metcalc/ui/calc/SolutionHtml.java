package ru.spmi.metcalc.ui.calc;

import ru.spmi.metcalc.model.SolutionStep;

import java.util.List;
import java.util.Map;

/** Ход решения в HTML для окна и в виде простого текста для буфера обмена. */
public final class SolutionHtml {
    /** Пояснения к формулам, где расчёт расходится с примером методички. */
    private static final Map<String, String> NOTES = Map.of(
            "10.4", "В примере методички iн = 1361,8 кДж/кг: во втором слагаемом потерян множитель Cт. "
                    + "Программа считает по формуле (10.4) без этой ошибки.");

    private SolutionHtml() { }

    /**
     * @param steps шаги
     * @return HTML-страница
     */
    public static String of(List<SolutionStep> steps) {
        StringBuilder sb = new StringBuilder("<html><body style='font-family:sans-serif; margin:6px'>");
        String stage = null;
        for (SolutionStep s : steps) {
            if (!s.stage().equals(stage)) {
                stage = s.stage();
                sb.append("<div style='margin-top:6px; margin-bottom:4px; color:#2675BF'><b>").append(CalcPanel.escape(stageTitle(stage))).append("</b></div>");
            }
            sb.append("<div style='margin-bottom:8px'><b>");
            if (!s.formulaRef().isBlank() && !"—".equals(s.formulaRef())) sb.append('(').append(CalcPanel.escape(s.formulaRef())).append(") ");
            sb.append(CalcPanel.escape(s.title())).append("</b><br>")
              .append(CalcPanel.escape(s.formula())).append("<br>")
              .append(CalcPanel.escape(s.substitution())).append(" = <b>").append(CalcPanel.escape(s.result())).append("</b>");
            String note = NOTES.get(s.formulaRef());
            if (note != null) sb.append("<br><span style='color:#B07A00'>").append(CalcPanel.escape(note)).append("</span>");
            sb.append("</div>");
        }
        return sb.append("</body></html>").toString();
    }

    /**
     * @param steps шаги
     * @return текст для вставки в отчёт или записку
     */
    public static String plain(List<SolutionStep> steps) {
        StringBuilder sb = new StringBuilder();
        String stage = null;
        for (SolutionStep s : steps) {
            if (!s.stage().equals(stage)) {
                stage = s.stage();
                sb.append(System.lineSeparator()).append(stageTitle(stage)).append(System.lineSeparator());
            }
            sb.append(s.formulaRef().isBlank() || "—".equals(s.formulaRef()) ? "" : "(" + s.formulaRef() + ") ")
              .append(s.title()).append(System.lineSeparator())
              .append("  ").append(s.formula()).append(System.lineSeparator())
              .append("  ").append(s.substitution()).append(" = ").append(s.result()).append(System.lineSeparator());
        }
        return sb.toString().trim();
    }

    private static String stageTitle(String stage) {
        return switch (stage) {
            case "Гл. 8" -> "1. Основные параметры МНЛЗ (глава 8)";
            case "Стык" -> "Выход из кристаллизатора (формулы 9.20–9.28)";
            case "Гл. 10" -> "2. Тепловой расчёт зоны вторичного охлаждения (глава 10)";
            default -> stage;
        };
    }
}
