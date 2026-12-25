# Bat lan luot Eureka, Config Server, 3 service va Gateway bang file jar.
# Dung: .\start-all.ps1           (chay jar da co)
#       .\start-all.ps1 -Build    (build lai truoc khi chay)
param([switch]$Build)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$jdk = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'C:\Program Files\Java\jdk-26.0.1' }
$services = @(
    @{ Name = 'discovery-server'; Port = 8761 },
    @{ Name = 'config-server';    Port = 8888 },
    @{ Name = 'auth-service';     Port = 5011 },
    @{ Name = 'court-service';    Port = 5012 },
    @{ Name = 'booking-service';  Port = 5013 },
    @{ Name = 'api-gateway';      Port = 8080 }
)

function Test-Port($port) { [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) }

$busy = $services | Where-Object { Test-Port $_.Port }
if ($busy) { throw "Cong dang bi chiem: $(($busy | ForEach-Object { $_.Port }) -join ', '). Chay .\stop-all.ps1 hoac tat chuong trinh dang dung cong do." }

if ($Build) {
    $env:JAVA_HOME = $jdk
    foreach ($s in $services) {
        Write-Host "Build $($s.Name)..."
        Push-Location "$root\$($s.Name)"
        try { .\gradlew.bat bootJar -q --console=plain; if ($LASTEXITCODE -ne 0) { throw "Build $($s.Name) loi" } }
        finally { Pop-Location }
    }
}

New-Item -ItemType Directory -Force "$root\logs" | Out-Null
foreach ($s in $services) {
    $dir = "$root\$($s.Name)"
    $jar = "$dir\build\libs\$($s.Name)-0.0.1-SNAPSHOT.jar"
    if (-not (Test-Path $jar)) { throw "Chua co $jar. Chay .\start-all.ps1 -Build" }
    Write-Host "Khoi dong $($s.Name) (cong $($s.Port))..."
    $p = Start-Process "$jdk\bin\java.exe" -ArgumentList '-jar', "`"$jar`"" -WorkingDirectory $dir -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput "$root\logs\$($s.Name).log" -RedirectStandardError "$root\logs\$($s.Name).err.log"
    Add-Content "$root\logs\pids.txt" $p.Id
    $deadline = (Get-Date).AddSeconds(120)
    while (-not (Test-Port $s.Port)) {
        if ($p.HasExited -or (Get-Date) -gt $deadline) { throw "$($s.Name) khong khoi dong duoc. Xem logs\$($s.Name).log" }
        Start-Sleep -Seconds 1
    }
}
Write-Host ""
Write-Host "Da chay xong. Ung dung: http://localhost:8080   Eureka: http://localhost:8761"
Write-Host "Cho khoang 30 giay de Gateway nhan dien cac service. Tat: .\stop-all.ps1"
