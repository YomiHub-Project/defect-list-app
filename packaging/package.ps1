# Đóng gói Windows từ build\windows vào thư mục -Out: setup.exe, 3 bản portable .zip, .appxbundle.
# Trước đó chạy windows\build_windows.ps1. Ký: đặt YDL_PFX, YDL_PFX_PASS. NSIS: đặt YDL_NSIS hoặc cài vào Program Files.
param([string]$Version = '0.0.1', [Parameter(Mandatory)][string]$Out)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot; $build = "$root\build\windows"; $work = "$root\build\package"; $name = "Yomi-Defect-List-App-$Version"
New-Item -ItemType Directory -Force $Out, $work | Out-Null; $Out = (Resolve-Path $Out).Path
$sdk = (Get-ChildItem "${env:ProgramFiles(x86)}\Windows Kits\10\bin\10.*\x64\makeappx.exe" | Sort-Object FullName | Select-Object -Last 1).DirectoryName
$nsis = if ($env:YDL_NSIS) { $env:YDL_NSIS } else { "${env:ProgramFiles(x86)}\NSIS\makensis.exe" }
function Invoke-Tool { param($Exe, $List) $o = & $Exe @List; if ($LASTEXITCODE) { $o | Select-Object -Last 25; throw "$Exe lỗi $LASTEXITCODE" } }
foreach ($a in 'x64','x86','arm64') { & "$PSScriptRoot\sign.ps1" "$build\$a\YomiDefectList.exe"; if ($LASTEXITCODE) { throw 'Ký lỗi' } }

Add-Type -AssemblyName System.IO.Compression.FileSystem
foreach ($a in 'x64','x86','arm64') {
  $d = "$work\portable\$a\Yomi-Defect List App"; New-Item -ItemType Directory -Force $d | Out-Null
  Copy-Item "$build\$a\YomiDefectList.exe" $d -Force
  [IO.File]::WriteAllText("$d\portable.txt", "Tệp này báo cho ứng dụng lưu dữ liệu vào thư mục Data ngay bên cạnh. Đừng xóa.`r`n", (New-Object Text.UTF8Encoding($true)))
  $z = "$Out\$name-portable-$a.zip"; if (Test-Path $z) { Remove-Item $z }
  [IO.Compression.ZipFile]::CreateFromDirectory("$work\portable\$a", $z, 'Optimal', $false)
}
Invoke-Tool $nsis @('/V2', '/INPUTCHARSET', 'UTF8', "/DVERSION=$Version", "/DBUILD=$build", "/DOUTFILE=$Out\$name-setup.exe", "$PSScriptRoot\installer.nsi")

$pk = "$work\bundle"; New-Item -ItemType Directory -Force $pk | Out-Null
foreach ($a in 'x64','x86','arm64') {
  $s = "$work\appx\$a"; New-Item -ItemType Directory -Force $s | Out-Null
  Copy-Item "$PSScriptRoot\appx\Assets" $s -Recurse -Force; Copy-Item "$build\$a\YomiDefectList.exe" $s -Force
  [IO.File]::WriteAllText("$s\AppxManifest.xml", [IO.File]::ReadAllText("$PSScriptRoot\AppxManifest.xml").Replace('@VERSION@', $Version).Replace('@ARCH@', $a))
  if (Test-Path "$s\resources.pri") { Remove-Item "$s\resources.pri" }
  Invoke-Tool "$sdk\makepri.exe" @('createconfig', '/cf', "$work\pri.xml", '/dq', 'vi-VN', '/o')
  # Không tách gói tài nguyên theo tỉ lệ: mỗi gói .appx phải tự đủ mọi cỡ logo.
  $x = [xml](Get-Content "$work\pri.xml" -Raw); $x.resources.packaging | Where-Object { $_ } | ForEach-Object { [void]$x.resources.RemoveChild($_) }; $x.Save("$work\pri.xml")
  Invoke-Tool "$sdk\makepri.exe" @('new', '/pr', $s, '/cf', "$work\pri.xml", '/of', "$s\resources.pri", '/mn', "$s\AppxManifest.xml", '/o')
  Invoke-Tool "$sdk\makeappx.exe" @('pack', '/o', '/d', $s, '/p', "$pk\YomiDefectList_${Version}_$a.appx")
}
$b = "$Out\$name-windows.appxbundle"
Invoke-Tool "$sdk\makeappx.exe" @('bundle', '/o', '/bv', "$Version.0", '/d', $pk, '/p', $b)
& "$PSScriptRoot\sign.ps1" $b; if ($LASTEXITCODE) { throw 'Ký lỗi' }
Get-ChildItem $Out | ForEach-Object { '{0,9:N0} KB  {1}' -f ($_.Length / 1KB), $_.Name }
