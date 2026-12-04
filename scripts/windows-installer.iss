[Setup]
AppId=Syenar.MegaBasterd
AppName=MegaBasterd (Syenar fork)
AppVersion=8.64
AppPublisher=Syenar (original application by Tonikelope)
AppPublisherURL=https://github.com/Syenar/megabasterd
DefaultDirName={localappdata}\Programs\MegaBasterd
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
DisableProgramGroupPage=yes
OutputDir=..\target\release864
OutputBaseFilename=MegaBasterd-Syenar-8.64-Windows-x64-Setup
SetupIconFile=..\src\main\resources\images\pica_roja_big.ico
Compression=lzma2/fast
SolidCompression=yes
RestartApplications=no
UninstallDisplayIcon={app}\MegaBasterd.exe

[Files]
Source: "..\target\release864\image\MegaBasterd\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{userprograms}\MegaBasterd (Syenar fork)"; Filename: "{app}\MegaBasterd.exe"
