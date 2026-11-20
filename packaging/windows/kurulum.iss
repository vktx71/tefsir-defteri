; Inno Setup betigi. Tanimlar komut satirindan gelir:
;   ISCC /DAppVersion=0.10.0 /DKaynak=..\..\dist\TefsirDefteri packaging\windows\kurulum.iss
;
; Kurulum kullanici hesabina yapilir (yonetici izni istemez). Boylece
; uygulama ici guncelleyici kurulum dosyasini UAC penceresi cikmadan
; sessiz kipte calistirabilir. Ayni AppId ile yeni surum eskisinin
; ustune yazar; ayrica kaldirma gerekmez.

#ifndef AppVersion
  #define AppVersion "0.0.0"
#endif
#ifndef Kaynak
  #define Kaynak "..\..\dist\TefsirDefteri"
#endif

[Setup]
AppId={{7D0B6E1C-4C2A-4B7E-9F51-2B2D8E0C5A31}
AppName=Tefsir Defteri
AppVersion={#AppVersion}
AppVerName=Tefsir Defteri {#AppVersion}
AppPublisher=Veysel Karani TEKGÖZ
AppPublisherURL=https://github.com/vktx71/tefsir-defteri
AppSupportURL=https://github.com/vktx71/tefsir-defteri/issues
AppUpdatesURL=https://github.com/vktx71/tefsir-defteri/releases
DefaultDirName={localappdata}\Programs\Tefsir Defteri
DefaultGroupName=Tefsir Defteri
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputDir=..\..\dist
OutputBaseFilename=TefsirDefteri-{#AppVersion}-Kurulum
SetupIconFile=..\..\resources\tefsir-defteri.ico
UninstallDisplayIcon={app}\TefsirDefteri.exe
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
; Calisan uygulamayi kapatip kurulum sonunda yeniden acabilmek icin
CloseApplications=yes
RestartApplications=yes
LicenseFile=..\..\LICENSE

[Languages]
Name: "turkish"; MessagesFile: "compiler:Languages\Turkish.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[Files]
Source: "{#Kaynak}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\Tefsir Defteri"; Filename: "{app}\TefsirDefteri.exe"
Name: "{group}\{cm:UninstallProgram,Tefsir Defteri}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\Tefsir Defteri"; Filename: "{app}\TefsirDefteri.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\TefsirDefteri.exe"; Description: "{cm:LaunchProgram,Tefsir Defteri}"; Flags: nowait postinstall skipifsilent

[InstallDelete]
; Ustune kurulumda eski surumun kutuphaneleri kalmasin. Yeni pakette
; bilerek cikarilan bir DLL (orn. ikinci libfontconfig kopyasi) eski
; kurulumdan kalirsa yazi tipi ve PDF davranisi bozulur. _internal
; yalniz uygulama dosyalarini tasir; kullanici verisi %APPDATA% ve
; Belgeler altindadir.
Type: filesandordirs; Name: "{app}\_internal"

[UninstallDelete]
; PyInstaller'in olusturdugu onbellek dosyalari
Type: filesandordirs; Name: "{app}\_internal"
