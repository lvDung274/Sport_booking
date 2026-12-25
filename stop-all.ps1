# Tat cac tien trinh do start-all.ps1 bat.
$pidFile = "$PSScriptRoot\logs\pids.txt"
if (-not (Test-Path $pidFile)) { Write-Host "Khong co gi de tat."; return }
foreach ($id in Get-Content $pidFile) {
    $p = Get-CimInstance Win32_Process -Filter "ProcessId=$id" -ErrorAction SilentlyContinue
    # Chi tat dung tien trinh Java cua du an, phong khi PID da duoc dung lai cho chuong trinh khac
    if ($p -and $p.Name -eq 'java.exe' -and $p.CommandLine -match '-0\.0\.1-SNAPSHOT\.jar') { Stop-Process -Id $id -Force; Write-Host "Da tat PID $id" }
}
Remove-Item $pidFile
