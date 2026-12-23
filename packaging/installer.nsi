; Yomi-Defect List App - trình cài đặt chung cho x86 / x64 / ARM64, Windows 7 SP1 trở lên.
; Cài cho người dùng hiện tại nên không cần quyền quản trị. Gỡ cài đặt không xóa dữ liệu đã nhập.
Unicode true
SetCompressor /SOLID lzma
ManifestDPIAware true
ManifestSupportedOS all
RequestExecutionLevel user
!define APPNAME "Yomi-Defect List App"
!define APPEXE "YomiDefectList.exe"
!define URL "https://github.com/YomiHub-Project/defect-list-app"
!define KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\YomiDefectList"
Name "${APPNAME} ${VERSION}"
OutFile "${OUTFILE}"
!finalize 'powershell -NoProfile -ExecutionPolicy Bypass -File "${__FILEDIR__}\sign.ps1" "%1"' = 0
!uninstfinalize 'powershell -NoProfile -ExecutionPolicy Bypass -File "${__FILEDIR__}\sign.ps1" "%1"' = 0
InstallDir "$LOCALAPPDATA\Programs\${APPNAME}"
InstallDirRegKey HKCU "${KEY}" "InstallLocation"
BrandingText "${APPNAME} ${VERSION} - Yomi-Project"
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "${APPNAME}"
VIAddVersionKey "FileDescription" "${APPNAME} Setup"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "CompanyName" "Yomi-Project"
VIAddVersionKey "LegalCopyright" "Yomi-Project"
!include "MUI2.nsh"
!include "x64.nsh"
!include "LogicLib.nsh"
!include "WinVer.nsh"
!define MUI_ICON "..\windows\res\app.ico"
!define MUI_UNICON "..\windows\res\app.ico"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APPEXE}"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "Vietnamese"
!insertmacro MUI_LANGUAGE "English"
LangString NeedWin7 ${LANG_VIETNAMESE} "Cần Windows 7 SP1 trở lên."
LangString NeedWin7 ${LANG_ENGLISH} "Windows 7 SP1 or newer is required."
LangString CloseApp ${LANG_VIETNAMESE} "Hãy đóng ${APPNAME} rồi bấm Thử lại."
LangString CloseApp ${LANG_ENGLISH} "Please close ${APPNAME}, then choose Retry."
LangString KeepData ${LANG_VIETNAMESE} "Dữ liệu và ảnh được giữ lại tại:"
LangString KeepData ${LANG_ENGLISH} "Your data and photos were kept in:"

; Ask the app to close (it saves first); never kill it.
!macro CloseRunning UN
Function ${UN}CloseRunning
  nsExec::Exec 'taskkill /IM "${APPEXE}"'
  Pop $0
  StrCpy $1 0
  again:
    IfFileExists "$INSTDIR\${APPEXE}" 0 done
    ClearErrors
    FileOpen $0 "$INSTDIR\${APPEXE}" a
    IfErrors busy
    FileClose $0
    Goto done
  busy:
    IntOp $1 $1 + 1
    Sleep 300
    IntCmp $1 15 0 again
    StrCpy $1 0
    MessageBox MB_RETRYCANCEL|MB_ICONEXCLAMATION "$(CloseApp)" /SD IDCANCEL IDRETRY again
    Abort
  done:
FunctionEnd
!macroend
!insertmacro CloseRunning ""
!insertmacro CloseRunning "un."

Function .onInit
  !insertmacro MUI_LANGDLL_DISPLAY
  ${IfNot} ${AtLeastWin7}
    MessageBox MB_ICONSTOP "$(NeedWin7)"
    Abort
  ${EndIf}
FunctionEnd

Section
  Call CloseRunning
  SetOutPath "$INSTDIR"
  ${If} ${IsNativeARM64}
    File "/oname=${APPEXE}" "${BUILD}\arm64\${APPEXE}"
  ${ElseIf} ${RunningX64}
    File "/oname=${APPEXE}" "${BUILD}\x64\${APPEXE}"
  ${Else}
    File "/oname=${APPEXE}" "${BUILD}\x86\${APPEXE}"
  ${EndIf}
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  CreateShortCut "$SMPROGRAMS\${APPNAME}.lnk" "$INSTDIR\${APPEXE}"
  CreateShortCut "$DESKTOP\${APPNAME}.lnk" "$INSTDIR\${APPEXE}"
  WriteRegStr HKCU "${KEY}" "DisplayName" "${APPNAME}"
  WriteRegStr HKCU "${KEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${KEY}" "Publisher" "Yomi-Project"
  WriteRegStr HKCU "${KEY}" "URLInfoAbout" "${URL}"
  WriteRegStr HKCU "${KEY}" "DisplayIcon" "$INSTDIR\${APPEXE}"
  WriteRegStr HKCU "${KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegDWORD HKCU "${KEY}" "EstimatedSize" 900
  WriteRegDWORD HKCU "${KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${KEY}" "NoRepair" 1
SectionEnd

Section "Uninstall"
  Call un.CloseRunning
  Delete "$INSTDIR\${APPEXE}"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
  Delete "$SMPROGRAMS\${APPNAME}.lnk"
  Delete "$DESKTOP\${APPNAME}.lnk"
  DeleteRegKey HKCU "${KEY}"
  IfFileExists "$LOCALAPPDATA\${APPNAME}\*.*" 0 +2
    MessageBox MB_ICONINFORMATION "$(KeepData)$\n$LOCALAPPDATA\${APPNAME}" /SD IDOK
SectionEnd
