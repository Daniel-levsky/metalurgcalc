@echo off
rem ============================================================================
rem  Сборка дистрибутива MetCalc для Windows:
rem    1) jar со всеми библиотеками (Maven);
rem    2) урезанная среда Java (jlink) — пользователю не нужно ставить Java;
rem    3) папка программы с MetCalc.exe (jpackage --type app-image);
rem    4) установщик MetCalc-1.0.0-setup.exe (Inno Setup 6), если он установлен.
rem  Нужно: JDK 21 или новее (jlink и jpackage входят в JDK).
rem  Результат: target\jpackage\MetCalc\MetCalc.exe и target\installer\MetCalc-1.0.0-setup.exe
rem ============================================================================
chcp 65001 >nul
setlocal
cd /d "%~dp0\.."

set VERSION=1.0.0
set MODULES=java.base,java.compiler,java.desktop,java.prefs,java.security.jgss,java.sql,java.xml.crypto,java.logging,java.naming,java.management,jdk.unsupported,jdk.charsets,jdk.localedata,jdk.zipfs,jdk.accessibility

echo [1/4] Maven: тесты и сборка jar...
if "%SKIP_TESTS%"=="1" (
    call mvnw.cmd -B -q package -DskipTests || goto :error
) else (
    call mvnw.cmd -B -q package || goto :error
)

echo [2/4] jlink: среда Java только с нужными модулями...
if exist target\jpackage rmdir /s /q target\jpackage
mkdir target\jpackage\input
copy /y target\metcalc-%VERSION%-all.jar target\jpackage\input\ >nul || goto :error
jlink --add-modules %MODULES% --include-locales=ru,en --strip-debug --no-header-files --no-man-pages --output target\jpackage\runtime || goto :error

echo [3/4] jpackage: папка программы с MetCalc.exe...
jpackage --type app-image --name MetCalc --app-version %VERSION% ^
  --vendor "Mogilevskiy D. D." --description "Metallurgist calculator: continuous casting machine" ^
  --input target\jpackage\input --main-jar metcalc-%VERSION%-all.jar --main-class ru.spmi.metcalc.app.Main ^
  --runtime-image target\jpackage\runtime --icon packaging\metcalc.ico ^
  --java-options "--enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8" ^
  --dest target\jpackage || goto :error

echo [4/4] Inno Setup: установщик...
set ISCC=
where iscc >nul 2>nul && set ISCC=iscc
if not defined ISCC if exist "%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" set ISCC="%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe"
if not defined ISCC if exist "%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe" set ISCC="%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe"
if not defined ISCC (
    echo Inno Setup 6 не найден — установщик не собран. Папка программы готова: target\jpackage\MetCalc
    echo Inno Setup: https://jrsoftware.org/isdl.php
    goto :done
)
%ISCC% /Q packaging\MetCalc.iss || goto :error
echo Готово: target\installer\MetCalc-%VERSION%-setup.exe

:done
endlocal
exit /b 0

:error
echo ОШИБКА сборки, код %errorlevel%
endlocal
exit /b 1
