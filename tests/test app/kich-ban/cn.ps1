$ErrorActionPreference='Stop'; $env:PYTHONUTF8=1; [Console]::OutputEncoding=[Text.Encoding]::UTF8
$t='D:\A.I Project\A.I Project - Yomi-Defect List App\work\test'; Set-Location $t; $o='..\ban-thap\Output'; $n='Yomi-Defect-List-App-0.0.0'; $log='cn.txt'; '' | Out-File $log -Encoding utf8
function Say($s,$c){ $l=$(if($c){'PASS '}else{'FAIL '})+$s; $l | Out-File $log -Append -Encoding utf8; Write-Host $l }
$dir="$env:LOCALAPPDATA\Programs\Yomi-Defect List App"; $data="$env:LOCALAPPDATA\Yomi-Defect List App"; $key='HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\YomiDefectList'
if ((Test-Path $data) -or (Test-Path $dir) -or (Test-Path $key) -or (Get-AppxPackage YomiHub.YomiDefectList)) { Say 'Máy đã có ứng dụng hoặc dữ liệu: dừng lại' $false; exit 1 }
try {
  $p="$t\cn-portable\app\Yomi-Defect List App"; python capnhat.py portable "$p\YomiDefectList.exe" "$p\data" cn-portable | Out-File $log -Append -Encoding utf8
  Start-Process "$o\$n-setup.exe" '/S' -Wait; Say 'Cài bản 0.0.0' ((Get-ItemProperty $key).DisplayVersion -eq '0.0.0')
  python capnhat.py setup "$dir\YomiDefectList.exe" $data cn-setup | Out-File $log -Append -Encoding utf8
  python nsis.py Yomi-Defect-List-App-0.0.1-setup.exe cn-setup | Out-File $log -Append -Encoding utf8; Start-Sleep 3
  $r=Get-Process YomiDefectList -EA SilentlyContinue | Where-Object Path -eq "$dir\YomiDefectList.exe"
  Say 'Setup: sau khi bấm cài, máy có bản 0.0.1 và bản mới tự mở' ((Get-ItemProperty $key).DisplayVersion -eq '0.0.1' -and (Get-Item "$dir\YomiDefectList.exe").VersionInfo.FileVersion -like '0.0.1*' -and $r)
  if ($r) { $r.CloseMainWindow() | Out-Null; $r.WaitForExit(6000) | Out-Null }
  Say 'Setup: dữ liệu còn nguyên sau cập nhật' ((Get-Content "$data\state.json" -Raw -Encoding UTF8) -match 'Lỗi có trước khi cập nhật')
  Start-Process "$dir\Uninstall.exe" "/S _?=$dir" -Wait; if (Test-Path "$dir\Uninstall.exe") { Remove-Item "$dir\Uninstall.exe" }; if ((Test-Path $dir) -and !(Get-ChildItem $dir)) { Remove-Item $dir }
  Move-Item $data "$t\du-lieu-cn-setup-$(Get-Date -Format HHmmss)"

  Add-AppxPackage "$o\$n-windows.appxbundle"; $k=Get-AppxPackage YomiHub.YomiDefectList; $ad="$env:LOCALAPPDATA\Packages\$($k.PackageFamilyName)\LocalCache\Local\Yomi-Defect List App"
  Say 'Cài appx 0.0.0' ($k.Version -eq '0.0.0.0')
  python capnhat.py appx "shell:AppsFolder\$($k.PackageFamilyName)!YomiDefectList" $ad cn-appx | Out-File $log -Append -Encoding utf8; Start-Sleep 5
  Get-Process | Where-Object { $_.MainWindowTitle -and $_.ProcessName -match 'AppInstaller|ApplicationFrameHost|WinStore' } | ForEach-Object { "Cửa sổ: $($_.ProcessName) | $($_.MainWindowTitle)" } | Out-File $log -Append -Encoding utf8
} catch { Say "Lỗi kịch bản: $_" $false }
'HET' | Out-File $log -Append -Encoding utf8
