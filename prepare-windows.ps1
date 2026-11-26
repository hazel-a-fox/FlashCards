$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$GradleVersion = '8.9'
$GradleHome = Join-Path $env:LOCALAPPDATA "FlashCards\gradle-$GradleVersion"
$GradleBin = Join-Path $GradleHome 'gradle-8.9\bin\gradle.bat'
$ZipPath = Join-Path $env:TEMP "gradle-$GradleVersion-bin.zip"

Write-Host 'FlashCards: подготовка проекта для Windows' -ForegroundColor Cyan
Write-Host "Папка проекта: $ProjectRoot"

# Prefer the JDK bundled with Android Studio; otherwise use JAVA_HOME or PATH.
$JavaExe = $null
if ($env:ANDROID_STUDIO_JBR -and (Test-Path (Join-Path $env:ANDROID_STUDIO_JBR 'bin\java.exe'))) {
    $JavaExe = Join-Path $env:ANDROID_STUDIO_JBR 'bin\java.exe'
}
if (-not $JavaExe -and $env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $JavaExe = Join-Path $env:JAVA_HOME 'bin\java.exe'
}
if (-not $JavaExe) {
    $Candidates = @(
        (Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\java.exe'),
        (Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr\bin\java.exe'),
        (Join-Path $env:ProgramFiles 'Android\Android Studio\jre\bin\java.exe')
    )
    foreach ($Candidate in $Candidates) {
        if (Test-Path $Candidate) { $JavaExe = $Candidate; break }
    }
}
if ($JavaExe) {
    $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $JavaExe)
    $env:PATH = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:PATH
} else {
    $JavaCommand = Get-Command java -ErrorAction SilentlyContinue
    if (-not $JavaCommand) {
        throw 'Java не найдена. Сначала установите Android Studio, затем повторите запуск.'
    }
}

$JavaVersionText = (& java -version 2>&1 | Out-String)
Write-Host $JavaVersionText.Trim()
$VersionMatch = [regex]::Match($JavaVersionText, 'version\s+"(?<major>\d+)')
if (-not $VersionMatch.Success) {
    $VersionMatch = [regex]::Match($JavaVersionText, 'openjdk\s+(?<major>\d+)')
}
if ($VersionMatch.Success -and [int]$VersionMatch.Groups['major'].Value -lt 17) {
    throw 'Для этого проекта нужна Java 17 или новее. Используйте JDK из Android Studio.'
}

if (Get-Command gradle -ErrorAction SilentlyContinue) {
    $GradleCommand = (Get-Command gradle).Source
} elseif (Test-Path $GradleBin) {
    $GradleCommand = $GradleBin
} else {
    Write-Host "Скачиваю Gradle $GradleVersion с официального сервера. Это может занять некоторое время..." -ForegroundColor Yellow
    New-Item -ItemType Directory -Force -Path $GradleHome | Out-Null
    $DistributionUrl = "https://services.gradle.org/distributions/gradle-$GradleVersion-bin.zip"
    $ChecksumUrl = "$DistributionUrl.sha256"
    Invoke-WebRequest -Uri $DistributionUrl -OutFile $ZipPath
    $Expected = ((Invoke-WebRequest -Uri $ChecksumUrl).Content.Trim() -split '\s+')[0].ToLowerInvariant()
    $Actual = (Get-FileHash -Path $ZipPath -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($Actual -ne $Expected) {
        Remove-Item $ZipPath -Force -ErrorAction SilentlyContinue
        throw 'Контрольная сумма Gradle не совпала. Архив удалён; повторите загрузку.'
    }
    Expand-Archive -Path $ZipPath -DestinationPath $GradleHome -Force
    Remove-Item $ZipPath -Force
    $GradleCommand = $GradleBin
}

Write-Host 'Создаю стандартный Gradle Wrapper...' -ForegroundColor Cyan
Push-Location $ProjectRoot
try {
    & $GradleCommand wrapper --gradle-version $GradleVersion --distribution-type bin
    if ($LASTEXITCODE -ne 0) { throw 'Gradle не смог создать Wrapper.' }
} finally {
    Pop-Location
}

$Required = @(
    (Join-Path $ProjectRoot 'gradlew'),
    (Join-Path $ProjectRoot 'gradlew.bat'),
    (Join-Path $ProjectRoot 'gradle\wrapper\gradle-wrapper.jar'),
    (Join-Path $ProjectRoot 'gradle\wrapper\gradle-wrapper.properties')
)
foreach ($File in $Required) {
    if (-not (Test-Path $File)) { throw "После генерации не найден файл: $File" }
}

Write-Host ''
Write-Host 'Готово: Gradle Wrapper создан.' -ForegroundColor Green
Write-Host 'Теперь откройте проект в Android Studio и дождитесь установки Android SDK Platform 35.'
Write-Host 'Затем запустите build-apk.bat для проверки и сборки APK.'
