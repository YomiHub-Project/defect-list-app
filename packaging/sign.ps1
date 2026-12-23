# Ký một tệp bằng chứng thư ở ngoài repo: đặt YDL_PFX và YDL_PFX_PASS trước khi chạy.
param([Parameter(Mandatory)][string]$File)
if (-not $env:YDL_PFX) { Write-Warning "Không có YDL_PFX: $File chưa được ký"; exit 0 }
$tool = Get-ChildItem "${env:ProgramFiles(x86)}\Windows Kits\10\bin\10.*\x64\signtool.exe" | Sort-Object FullName | Select-Object -Last 1
foreach ($ts in 'http://timestamp.digicert.com', 'http://timestamp.sectigo.com', '') {
  $opt = if ($ts) { '/tr', $ts, '/td', 'SHA256' } else { @() }
  & $tool.FullName sign /q /fd SHA256 /f $env:YDL_PFX /p $env:YDL_PFX_PASS @opt $File
  if (-not $LASTEXITCODE) { if (-not $ts) { Write-Warning 'Ký không có dấu thời gian' }; exit 0 }
}
exit 1
