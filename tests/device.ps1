$ErrorActionPreference = 'Stop'
$package = 'ca.budgetbucket'

function Invoke-Device {
    & $Adb -s $Serial @args
    if ($LASTEXITCODE -ne 0) { throw "adb failed: $args" }
}

function Assert-Offline {
    if ((Invoke-Device shell settings get global airplane_mode_on) -ne '1' -or
        (Invoke-Device shell settings get global wifi_on) -ne '0') {
        throw 'Enable airplane mode and disable Wi-Fi on the test emulator.'
    }
}

function Read-Screen {
    for ($attempt = 1; $attempt -le 3; $attempt++) {
        $result = Invoke-Device shell uiautomator dump /sdcard/bb-test.xml
        if ($result -match 'dumped to') { break }
        if ($attempt -eq 3) { throw 'Could not obtain a fresh UI hierarchy.' }
        Start-Sleep -Milliseconds 500
    }
    [xml]$xml = Invoke-Device shell cat /sdcard/bb-test.xml
    $script:nodes = $xml.SelectNodes('//node')
    $script:screen = ($script:nodes | Where-Object { $_.'resource-id' -ne 'ca.budgetbucket:id/undo' } | ForEach-Object { $_.text } | Where-Object { $_ }) -join '|'
}

function Tap-Control($label) {
    $node = $script:nodes | Where-Object {
        $_.text -eq $label -or $_.'content-desc' -eq $label
    } | Select-Object -First 1
    if (!$node) { throw "Missing $label on $script:screen" }
    $bounds = [regex]::Matches($node.bounds, '\d+').Value
    $x = [int](([int]$bounds[0] + [int]$bounds[2]) / 2)
    $y = [int](([int]$bounds[1] + [int]$bounds[3]) / 2)
    Invoke-Device shell input tap $x $y
    Start-Sleep -Milliseconds 400
}
