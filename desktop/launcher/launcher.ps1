# Echo Music for Windows
# Runs the real Echo Music Android app (the same APK as on phones) inside an Android emulator.
# First start downloads the emulator once (about 2 GB). Later starts take a few seconds.
param([switch]$Reset)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 -bor [Net.SecurityProtocolType]::Tls13

$App    = Split-Path -Parent $MyInvocation.MyCommand.Path
$Data   = Join-Path $env:LOCALAPPDATA 'Echo Music'
$Sdk    = Join-Path $Data 'sdk'
$Jre    = Join-Path $Data 'jre'
$Avd    = Join-Path $Data 'avd'
$Log    = Join-Path $Data 'launcher.log'
$Pkg    = 'com.mochy.mochymusic'
$Image  = 'system-images;android-34;google_apis;x86_64'
$ApkSrc = Join-Path $App 'echo.apk'
New-Item -ItemType Directory -Force -Path $Data | Out-Null

function Log($m) { "$(Get-Date -Format s) $m" | Add-Content -Path $Log }

Add-Type -AssemblyName System.Windows.Forms, System.Drawing
$form = New-Object Windows.Forms.Form
$form.Text = 'Echo Music'; $form.Size = '460,190'; $form.StartPosition = 'CenterScreen'
$form.FormBorderStyle = 'FixedDialog'; $form.MaximizeBox = $false
$form.BackColor = [Drawing.Color]::FromArgb(14,14,18); $form.ForeColor = [Drawing.Color]::White
try { $form.Icon = New-Object Drawing.Icon (Join-Path $App 'echo.ico') } catch {}
$title = New-Object Windows.Forms.Label; $title.Text = 'Echo'; $title.Font = New-Object Drawing.Font('Segoe UI',20,[Drawing.FontStyle]::Bold); $title.Location = '24,16'; $title.AutoSize = $true
$status = New-Object Windows.Forms.Label; $status.Location = '26,72'; $status.Size = '400,24'; $status.Text = 'Starting…'
$bar = New-Object Windows.Forms.ProgressBar; $bar.Location = '26,104'; $bar.Size = '400,10'; $bar.Style = 'Marquee'
$form.Controls.AddRange(@($title,$status,$bar))
function Say($t) { Log $t; $status.Text = $t; [Windows.Forms.Application]::DoEvents() }

function Download($urls, $out, $label) {
  foreach ($u in $urls) {
    try {
      Say "$label…"
      $wc = New-Object Net.WebClient
      $wc.DownloadFile($u, $out)
      return
    } catch { Log "download failed $u : $($_.Exception.Message)" }
  }
  throw "Could not download $label. Check your internet connection and open Echo Music again."
}

function Cmd($text) {
  # commands go through a small .cmd file so paths with spaces and ; in ids survive quoting
  $f = Join-Path $Data 'step.cmd'
  Set-Content -Path $f -Value "@echo off`r`n$text" -Encoding ASCII
  Log "cmd: $text"
  & $f 2>&1 | Add-Content -Path $Log
  return $LASTEXITCODE
}

function Hypervisor-Ready {
  try {
    foreach ($n in 'HypervisorPlatform','Microsoft-Hyper-V-All') {
      $f = Get-WindowsOptionalFeature -Online -FeatureName $n -ErrorAction Stop
      if ($f.State -eq 'Enabled') { return $true }
    }
  } catch { Log "feature check: $($_.Exception.Message)" }
  return $false
}

try {
  $form.Show(); [Windows.Forms.Application]::DoEvents()
  if ($Reset) { Say 'Resetting…'; Remove-Item -Recurse -Force $Avd, "$Data\.avd-done" -ErrorAction SilentlyContinue }

  # --- 1. virtualisation (the emulator needs Windows Hypervisor Platform) ---
  if (-not (Test-Path "$Data\.hv-ok")) {
    if (-not (Hypervisor-Ready)) {
      $a = [Windows.Forms.MessageBox]::Show("Echo Music runs in an Android emulator, which needs the 'Windows Hypervisor Platform' feature.`n`nTurn it on now? Windows will ask for permission and then needs a restart.`n(Virtualisation must also be enabled in your PC's BIOS.)", 'Echo Music', 'YesNo', 'Question')
      if ($a -ne 'Yes') { return }
      Say 'Turning on Windows Hypervisor Platform…'
      Start-Process dism.exe -Verb RunAs -Wait -ArgumentList '/online','/enable-feature','/featurename:HypervisorPlatform','/all','/norestart'
      [Windows.Forms.MessageBox]::Show('Done. Restart your PC, then open Echo Music again.', 'Echo Music') | Out-Null
      return
    }
    New-Item -ItemType File -Force "$Data\.hv-ok" | Out-Null
  }

  # --- 2. Java (needed by the Android SDK tools) ---
  if (-not (Test-Path "$Jre\bin\java.exe")) {
    $zip = "$Data\jre.zip"
    Download @('https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jre/hotspot/normal/eclipse') $zip 'Downloading Java'
    Say 'Unpacking Java…'
    Remove-Item -Recurse -Force "$Data\jre-tmp" -ErrorAction SilentlyContinue
    Expand-Archive $zip "$Data\jre-tmp" -Force
    $inner = Get-ChildItem "$Data\jre-tmp" | Select-Object -First 1
    Move-Item $inner.FullName $Jre -Force
    Remove-Item -Recurse -Force "$Data\jre-tmp", $zip
  }
  $env:JAVA_HOME = $Jre
  $env:PATH = "$Jre\bin;$env:PATH"
  $env:ANDROID_SDK_ROOT = $Sdk; $env:ANDROID_HOME = $Sdk
  $env:ANDROID_AVD_HOME = $Avd
  New-Item -ItemType Directory -Force $Avd | Out-Null

  # --- 3. Android SDK tools + emulator + system image ---
  $sdkmanager = "$Sdk\cmdline-tools\latest\bin\sdkmanager.bat"
  if (-not (Test-Path $sdkmanager)) {
    $zip = "$Data\cmdline.zip"
    Download @('https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip','https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip') $zip 'Downloading Android tools'
    Say 'Unpacking Android tools…'
    Remove-Item -Recurse -Force "$Data\cl-tmp" -ErrorAction SilentlyContinue
    Expand-Archive $zip "$Data\cl-tmp" -Force
    New-Item -ItemType Directory -Force "$Sdk\cmdline-tools" | Out-Null
    Move-Item "$Data\cl-tmp\cmdline-tools" "$Sdk\cmdline-tools\latest" -Force
    Remove-Item -Recurse -Force "$Data\cl-tmp", $zip
  }
  $adb = "$Sdk\platform-tools\adb.exe"; $emu = "$Sdk\emulator\emulator.exe"
  if (-not ((Test-Path $adb) -and (Test-Path $emu) -and (Test-Path "$Sdk\system-images\android-34\google_apis\x86_64"))) {
    Say 'Downloading the Android emulator (about 2 GB, first time only)…'
    Cmd "(for /L %%i in (1,1,60) do @echo y) | call `"$sdkmanager`" --sdk_root=`"$Sdk`" --licenses" | Out-Null
    $rc = Cmd "call `"$sdkmanager`" --sdk_root=`"$Sdk`" `"platform-tools`" `"emulator`" `"$Image`""
    if (-not (Test-Path $emu)) { throw "The emulator could not be downloaded (code $rc). See $Log" }
  }

  # --- 4. the virtual phone ---
  if (-not (Test-Path "$Avd\Echo.ini")) {
    Say 'Creating the virtual device…'
    Cmd "echo no| call `"$Sdk\cmdline-tools\latest\bin\avdmanager.bat`" create avd -n Echo -k `"$Image`" -d pixel_6 --force" | Out-Null
    $cfg = "$Avd\Echo.avd\config.ini"
    if (-not (Test-Path $cfg)) { throw "Could not create the virtual device. See $Log" }
    $extra = @('hw.ramSize=3072','disk.dataPartition.size=12G','hw.keyboard=yes','showDeviceFrame=no','hw.audioInput=yes','hw.audioOutput=yes','hw.gpu.enabled=yes','hw.gpu.mode=auto','fastboot.forceColdBoot=no','hw.cpu.ncore=4')
    $keys = $extra | ForEach-Object { ($_ -split '=')[0] }
    $text = @(Get-Content $cfg | Where-Object { ($keys -notcontains (($_ -split '=')[0].Trim())) })
    Set-Content $cfg ($text + $extra)
  }

  # --- 5. start the phone ---
  Say 'Starting Echo…'
  & $adb start-server 2>&1 | Add-Content $Log
  $running = (& $adb devices) -match 'emulator-\d+\s+device'
  if (-not $running) {
    Start-Process -FilePath $emu -ArgumentList '-avd','Echo','-no-boot-anim','-netdelay','none','-netspeed','full','-allow-host-audio','-gpu','auto' -WindowStyle Hidden
  }
  & $adb wait-for-device
  $t0 = Get-Date
  while ((& $adb shell getprop sys.boot_completed 2>$null) -notmatch '1') {
    if (((Get-Date) - $t0).TotalMinutes -gt 6) { throw 'The virtual phone did not finish starting. Is virtualisation enabled in the BIOS?' }
    Start-Sleep -Seconds 2; [Windows.Forms.Application]::DoEvents()
  }

  # --- 6. install / update the app ---
  $hash = (Get-FileHash $ApkSrc -Algorithm SHA256).Hash
  $mark = "$Data\installed.sha"
  $have = (& $adb shell pm list packages $Pkg) -match $Pkg
  if (-not $have -or -not (Test-Path $mark) -or (Get-Content $mark) -ne $hash) {
    Say 'Installing Echo Music…'
    $out = & $adb install -r $ApkSrc 2>&1
    Log ($out -join ' ')
    # an older bundled build over a newer self-updated one is refused by Android; that is fine, keep what is there
    if (-not $have -and ($out -notmatch 'Success')) { throw "Install failed: $($out -join ' ')" }
    Set-Content $mark $hash
    & $adb shell pm grant $Pkg android.permission.POST_NOTIFICATIONS 2>&1 | Out-Null
  }
  Say 'Opening Echo…'
  & $adb shell monkey -p $Pkg -c android.intent.category.LAUNCHER 1 2>&1 | Add-Content $Log
  Start-Sleep -Seconds 2
} catch {
  Log "ERROR: $($_.Exception.Message)"
  [Windows.Forms.MessageBox]::Show("$($_.Exception.Message)`n`nLog: $Log", 'Echo Music', 'OK', 'Error') | Out-Null
} finally {
  $form.Close()
}
