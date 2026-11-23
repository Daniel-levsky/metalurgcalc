; Установщик MetCalc (Inno Setup 6). Собирается скриптом packaging\build-windows.bat
; после jpackage: берёт папку target\jpackage\MetCalc целиком (программа + своя среда Java).

#define AppName "Калькулятор металлурга: МНЛЗ"
#define AppShort "Калькулятор металлурга"
#define AppVersion "1.0.0"
#define AppExe "MetCalc.exe"

[Setup]
AppId={{6B2E3C51-7A9D-4F2B-9C1E-5D8A0F4B3E21}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher=Могилевский Д. Д., СПГУ
AppComments=Курсовая работа по дисциплине «Программирование», вариант 5
DefaultDirName={autopf}\MetCalc
DefaultGroupName={#AppShort}
DisableProgramGroupPage=yes
OutputDir=..\target\installer
OutputBaseFilename=MetCalc-{#AppVersion}-setup
SetupIconFile=metcalc.ico
UninstallDisplayIcon={app}\{#AppExe}
UninstallDisplayName={#AppName}
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Languages]
Name: "russian"; MessagesFile: "compiler:Languages\Russian.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\target\jpackage\MetCalc\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\{#AppShort}"; Filename: "{app}\{#AppExe}"
Name: "{group}\{cm:UninstallProgram,{#AppShort}}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#AppShort}"; Filename: "{app}\{#AppExe}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppExe}"; Description: "{cm:LaunchProgram,{#AppShort}}"; Flags: nowait postinstall skipifsilent

; База данных и журнал работы лежат в %APPDATA%\MetCalc и при удалении программы сохраняются.
