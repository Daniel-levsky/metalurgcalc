package ru.spmi.metcalc.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.spmi.metcalc.exception.ValidationException;
import ru.spmi.metcalc.model.CastingInput;
import ru.spmi.metcalc.model.ErrorCode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Тесты проверки ввода. */
class InputValidatorTest {

    @Test
    @DisplayName("Контрольный пример проходит проверку без ошибок")
    void controlExampleValid() {
        assertTrue(InputValidator.validate(CastingInput.controlExample()).isEmpty());
    }

    @Test
    @DisplayName("Разбор поля: запятая и точка, пусто, не число, вне диапазона")
    void parseField() {
        FieldRule v = InputValidator.rule("castingSpeed");
        assertEquals(1.3, v.parse("1,3"), 1e-9);
        assertEquals(1.3, v.parse(" 1.3 "), 1e-9);
        assertEquals(ErrorCode.E001, assertThrows(ValidationException.class, () -> v.parse("")).code());
        assertEquals(ErrorCode.E002, assertThrows(ValidationException.class, () -> v.parse("abc")).code());
        assertEquals(ErrorCode.E003, assertThrows(ValidationException.class, () -> v.parse("7,5")).code());
    }

    @Test
    @DisplayName("Связь полей: толщина больше ширины и неверный тип заготовки")
    void crossFieldChecks() {
        CastingInput in = CastingInput.controlExample();
        in.setWidth(0.15);
        in.setThickness(0.20);
        List<ValidationException> errors = InputValidator.validate(in);
        assertTrue(errors.stream().anyMatch(e -> e.code() == ErrorCode.E004));
        assertTrue(errors.stream().anyMatch(e -> e.code() == ErrorCode.E005));
    }

    @Test
    @DisplayName("Подсказка к полю содержит диапазон и источник")
    void hint() {
        assertEquals("0,7…1,2 м (разд. 9.2)", InputValidator.rule("mouldLength").hint());
    }
}
