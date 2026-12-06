param(
    [ValidateSet('Run','Build','Test','CreateAdmin','Migrate','CleanImages','ConfigureSmtp','TestSmtp')][string]$Mode = 'Run'
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $projectRoot
$javaHomeCandidates = @(
    $env:JAVA_HOME,
    (Join-Path $env:USERPROFILE 'Downloads/sqldeveloper-26.2.0.186.2220-x64/sqldeveloper/jdk/jre')
)
if (-not $env:JAVA_HOME) {
    foreach ($candidate in $javaHomeCandidates) {
        if ($candidate -and (Test-Path -LiteralPath (Join-Path $candidate 'bin/java.exe'))) { $env:JAVA_HOME=$candidate; break }
    }
}
$javaCmd = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java' }
$mavenCmd = if (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } else { Join-Path $projectRoot '.local/apache-maven-3.9.9/bin/mvn.cmd' }
$localEnv = Join-Path $projectRoot '.vscode/oracle-local.env'
$localFiles = @((Join-Path $projectRoot 'backend_java/src/main/resources/application.properties'),
    $localEnv, (Join-Path $projectRoot '.vscode/viettel-local.env'),
    (Join-Path $projectRoot '.env'))
function Import-ShopLocalEnv {
foreach($localEnv in $localFiles){
if (Test-Path -LiteralPath $localEnv) {
    foreach ($line in Get-Content -LiteralPath $localEnv -Encoding UTF8) {
        if ($line -match '^\s*([A-Z][A-Z0-9_]*)\s*=(.*)$') {
            [Environment]::SetEnvironmentVariable($Matches[1],$Matches[2].Trim().Trim('"').Trim("'"),'Process')
        }
    }
}
}
}
Import-ShopLocalEnv
if ($Mode -eq 'Migrate') {
    Write-Host 'Back up the database and stop application writers first.'
    Write-Host 'Run sql/ora_schema.sql once as CLOTHING_SHOP in SQL Developer using Run Script (F5).'
    Write-Host 'The consolidated script preserves business data; do not load sample or export data.'
    exit
}
if ($Mode -eq 'Build' -or $Mode -eq 'Test') {
    if ($Mode -eq 'Test') {
        $stageEnvPath=Join-Path $projectRoot '.local/stage.env'
        if (-not (Test-Path -LiteralPath $stageEnvPath)) { throw 'Create the isolated CLOTHING_SHOP_STAGE schema first; tests never mutate the active shop.' }
        foreach($stageLine in Get-Content -LiteralPath $stageEnvPath){
            if($stageLine -match '^([^=]+)=(.*)$'){
                [Environment]::SetEnvironmentVariable($Matches[1],$Matches[2],'Process')
            }
        }
        $env:RUN_ORACLE_TESTS='false'
        $env:RUN_V8_TESTS='true'
        $env:SHOP_UPLOAD_DIR=Join-Path $projectRoot '.local/test-uploads'
        $env:SHOP_PRIVATE_DIR=Join-Path $projectRoot '.local/test-private'
        $env:SHOP_RESET_DELIVERY='local'
    }
    & $mavenCmd -f backend_java/pom.xml $(if($Mode -eq 'Build'){'package'}else{'test'}) '-DargLine=-Dnet.bytebuddy.experimental=true'
    exit $LASTEXITCODE
}
$jar = Join-Path $projectRoot 'backend_java/target/clothing-shop-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jar)) { throw 'Build first: .\tools\shop.ps1 -Mode Build' }
Set-Location -LiteralPath (Join-Path $projectRoot 'backend_java')
if ($Mode -eq 'ConfigureSmtp') {
    . (Join-Path $PSScriptRoot 'configure-smtp.ps1')
    if (-not (Invoke-ShopGmailSetup -Java $javaCmd -Jar $jar -ConfigPath $localEnv)) { exit 1 }
    Import-ShopLocalEnv
    $listener = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($listener) {
        $currentBackend = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
        if ($currentBackend.CommandLine -and $currentBackend.CommandLine.Contains($jar)) { Stop-Process -Id $listener.OwningProcess }
        else { Write-Host 'SMTP da luu. Backend dang chay tu IDE/ung dung khac; hay khoi dong lai backend de nap cau hinh moi.'; exit 0 }
    }
    $logs = Join-Path $projectRoot '.local'
    [IO.Directory]::CreateDirectory($logs) | Out-Null
    $backendProcess = Start-Process -FilePath $javaCmd -ArgumentList @('-jar',('"'+$jar+'"')) -WorkingDirectory (Join-Path $projectRoot 'backend_java') -WindowStyle Hidden -RedirectStandardOutput (Join-Path $logs 'server.log') -RedirectStandardError (Join-Path $logs 'server-error.log') -PassThru
    $backendProcess.Id | Set-Content -LiteralPath (Join-Path $logs 'server.pid')
    Write-Host 'Da khoi dong lai backend voi SMTP. Mo http://localhost:8080/forgot-password de thu gui thu.'
    exit 0
} elseif ($Mode -eq 'TestSmtp') {
    & $javaCmd -jar $jar --smtp-check --spring.main.web-application-type=none --spring.main.banner-mode=off
} elseif ($Mode -eq 'CreateAdmin') {
    & $javaCmd -jar $jar --create-admin --spring.main.web-application-type=none
} elseif ($Mode -eq 'CleanImages') {
    & $javaCmd -jar $jar --cleanup-images --spring.main.web-application-type=none
} else {
    & $javaCmd -jar $jar
}
exit $LASTEXITCODE
