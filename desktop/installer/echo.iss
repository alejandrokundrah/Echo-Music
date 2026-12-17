; Echo Music for Windows - installer script (Inno Setup 6)
#define AppVer GetEnv("ECHO_VERSION")
#if AppVer == ""
#define AppVer "1.0.0"
#endif

[Setup]
AppId={{6B1B1C47-4A53-4C2B-9E0E-3E5C0B6A9E11}
AppName=Echo Music
AppVersion={#AppVer}
AppPublisher=Alejandro
DefaultDirName={localappdata}\Programs\Echo Music
DefaultGroupName=Echo Music
PrivilegesRequired=lowest
OutputDir=..\dist
OutputBaseFilename=Echo-Music-Setup
SetupIconFile=echo.ico
UninstallDisplayIcon={app}\echo.ico
Compression=lzma2/fast
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Files]
Source: "..\launcher\launcher.ps1"; DestDir: "{app}"
Source: "echo.ico"; DestDir: "{app}"
Source: "echo.apk"; DestDir: "{app}"

[Icons]
Name: "{group}\Echo Music"; Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File ""{app}\launcher.ps1"""; IconFilename: "{app}\echo.ico"; WorkingDir: "{app}"
Name: "{autodesktop}\Echo Music"; Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File ""{app}\launcher.ps1"""; IconFilename: "{app}\echo.ico"; WorkingDir: "{app}"

[Run]
Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File ""{app}\launcher.ps1"""; Description: "Start Echo Music (first start downloads about 2 GB)"; Flags: postinstall nowait skipifsilent

[UninstallDelete]
Type: filesandordirs; Name: "{localappdata}\Echo Music"
