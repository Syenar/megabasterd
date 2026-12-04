[Setup]
AppId=Syenar.MegaBasterd
AppName=MegaBasterd (Syenar fork)
AppVersion=8.67
AppPublisher=Syenar (original application by Tonikelope)
AppPublisherURL=https://github.com/Syenar/megabasterd
DefaultDirName={localappdata}\Programs\MegaBasterd
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
DisableProgramGroupPage=yes
OutputDir=..\target\release867
OutputBaseFilename=MegaBasterd-Syenar-8.67-Windows-x64-Setup
SetupIconFile=..\src\main\resources\images\pica_roja_big.ico
Compression=lzma2/fast
SolidCompression=yes
RestartApplications=no
UninstallDisplayIcon={app}\MegaBasterd.exe

[Files]
Source: "..\target\release867\image\MegaBasterd\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{userprograms}\MegaBasterd (Syenar fork)"; Filename: "{app}\MegaBasterd.exe"

[Run]
Filename: "{app}\MegaBasterd.exe"; Parameters: "--finish-update ""{srcexe}"""; WorkingDir: "{app}"; Flags: nowait; Check: IsInAppUpdate

[Code]
var
  AppHasExited, InstallCompleted: Boolean;

function OpenProcess(Access: LongWord; InheritHandle: Boolean; ProcessId: LongWord): THandle;
  external 'OpenProcess@kernel32.dll stdcall';
function WaitForSingleObject(Handle: THandle; Milliseconds: LongWord): LongWord;
  external 'WaitForSingleObject@kernel32.dll stdcall';
function CloseHandle(Handle: THandle): Boolean;
  external 'CloseHandle@kernel32.dll stdcall';

function IsInAppUpdate: Boolean;
begin
  Result := ExpandConstant('{param:MBUPDATEPID|}') <> '';
end;

function WaitForAppProcess(const PidText: String): String;
var
  Pid: Integer;
  Handle: THandle;
  ErrorCode: Integer;
begin
  Result := '';
  Pid := StrToIntDef(PidText, 0);
  if Pid <= 0 then
  begin
    Result := 'Invalid MegaBasterd process ID. Close the app and run Setup again.';
    Exit;
  end;

  Handle := OpenProcess($00100000, False, Pid);  { SYNCHRONIZE }
  if Handle = 0 then
  begin
    ErrorCode := DLLGetLastError;
    if ErrorCode <> 87 then  { ERROR_INVALID_PARAMETER means the PID has exited. }
      Result := 'Could not verify that MegaBasterd closed. ' + SysErrorMessage(ErrorCode);
    Exit;
  end;
  try
    if WaitForSingleObject(Handle, 120000) <> 0 then
      Result := 'MegaBasterd is still closing. Wait for it to finish saving transfers, then retry Setup.';
  finally
    CloseHandle(Handle);
  end;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  ParentPid: String;
begin
  Result := '';
  if IsInAppUpdate then
  begin
    Result := WaitForAppProcess(ExpandConstant('{param:MBUPDATEPID|}'));
    ParentPid := ExpandConstant('{param:MBUPDATEPARENT|}');
    if (Result = '') and (ParentPid <> '') then
      Result := WaitForAppProcess(ParentPid);
    AppHasExited := Result = '';
  end;
end;

procedure CurStepChanged(CurStep: TSetupStep);
begin
  if CurStep = ssPostInstall then
    InstallCompleted := True;
end;

procedure DeinitializeSetup;
var
  ExitCode: Integer;
  Launcher: String;
begin
  if AppHasExited and not InstallCompleted then
  begin
    Launcher := ExpandConstant('{app}\MegaBasterd.exe');
    if FileExists(Launcher) then
      Exec(Launcher, '', ExpandConstant('{app}'), SW_SHOWNORMAL, ewNoWait, ExitCode);
  end;
end;
