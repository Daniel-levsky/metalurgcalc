package ru.spmi.metcalc.service;

import ru.spmi.metcalc.exception.AppException;
import ru.spmi.metcalc.model.CalculationResult;
import ru.spmi.metcalc.model.ErrorCode;
import ru.spmi.metcalc.model.User;
import ru.spmi.metcalc.report.PdfReports;

import java.io.IOException;
import java.nio.file.Path;

/** Сценарий «Отчёты»: PDF по одному расчёту. */
public class ReportService {
    /**
     * @param r    результат
     * @param user кто выполнил
     * @param file куда сохранить
     * @throws AppException E-053, если файл не записан (например, открыт в другой программе)
     */
    public void calculationPdf(CalculationResult r, User user, Path file) {
        try {
            PdfReports.calculation(r, user == null ? null : user.fullName(), file);
        } catch (IOException | RuntimeException e) {
            throw new AppException(ErrorCode.E053, file + ": " + e.getMessage(), e);
        }
    }
}
