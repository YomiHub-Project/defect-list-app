# Biên dịch bản Windows. Dùng: powershell -ExecutionPolicy Bypass -File windows\build_windows.ps1 [-Arch x64,x86,arm64] [-Version 0.0.1]
param([string[]]$Arch = @('x64','x86','arm64'), [string]$Version = '0.0.1', [string]$Out = "$PSScriptRoot\..\build\windows")
$ErrorActionPreference = 'Stop'
$vs = & "${env:ProgramFiles(x86)}\Microsoft Visual Studio\Installer\vswhere.exe" -latest -products * -property installationPath
$bat = @{ x64 = 'vcvars64.bat'; x86 = 'vcvarsamd64_x86.bat'; arm64 = 'vcvarsamd64_arm64.bat' }
$sub = @{ x64 = '6.01'; x86 = '6.01'; arm64 = '10.00' }
New-Item -ItemType Directory -Force $Out | Out-Null; $Out = (Resolve-Path $Out).Path
$num = ($Version -replace '\.', ',') + ',0'
$run = foreach ($a in $Arch) {
  $o = "$Out\$a"; New-Item -ItemType Directory -Force $o | Out-Null
  $cmd = @"
@echo off
call "$vs\VC\Auxiliary\Build\$($bat[$a])" >nul || exit /b 1
cd /d "$PSScriptRoot"
rc /nologo /c65001 /dVER_NUM=$num /dVER_STR=\"$Version\" /fo "$o\app.res" res\app.rc || exit /b 1
cl /nologo /std:c++17 /utf-8 /EHsc /MT /O1 /GL /Gy /W4 /wd4100 /wd4702 /DUNICODE /D_UNICODE /DNDEBUG /D_WIN32_WINNT=0x0601 /DAPP_VERSION=L\"$Version\" /Fo"$o\\" src\*.cpp "$o\app.res" /Fe"$o\YomiDefectList.exe" /link /LTCG /OPT:REF /OPT:ICF /SUBSYSTEM:WINDOWS,$($sub[$a]) /MANIFEST:NO user32.lib gdi32.lib comctl32.lib comdlg32.lib shell32.lib ole32.lib oleaut32.lib advapi32.lib bcrypt.lib winhttp.lib windowscodecs.lib normaliz.lib uuid.lib || exit /b 1
"@
  [IO.File]::WriteAllText("$o\build.cmd", $cmd, (New-Object Text.UTF8Encoding($false)))
  [pscustomobject]@{ Arch = $a; Log = "$o\build.log"; P = Start-Process cmd.exe -ArgumentList "/d /c chcp 65001 >nul & `"$o\build.cmd`" > `"$o\build.log`" 2>&1" -PassThru -WindowStyle Hidden }
}
$bad = $false
foreach ($r in $run) { $null = $r.P.Handle; $r.P.WaitForExit(); "== $($r.Arch) exit $($r.P.ExitCode)"; Get-Content $r.Log -Encoding UTF8 | Select-String 'error|warning' | Select-Object -Unique -First 25; if ($r.P.ExitCode) { $bad = $true } else { "   $([math]::Round((Get-Item "$Out\$($r.Arch)\YomiDefectList.exe").Length/1KB)) KB" } }
if ($bad) { exit 1 }
