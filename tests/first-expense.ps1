# Run against a fresh, offline, English-language emulator with the debug APK installed.
param([Parameter(Mandatory)][string]$Serial, [string]$Adb = 'adb')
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
    Invoke-Device shell uiautomator dump /sdcard/bb-test.xml | Out-Null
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

function Submit-Expense($amount, $note) {
    if ($script:nodes.Where({ $_.'content-desc' -eq 'Collapse Coffee' })) {
        Tap-Control 'Collapse Coffee'
        Read-Screen
    }
    Tap-Control 'Add expense to Coffee'
    Read-Screen
    Tap-Control 'Amount (CAD)'
    Invoke-Device shell input text $amount
    if ($note) {
        Tap-Control 'Details'
        Read-Screen
        Tap-Control 'Note (optional)'
        Invoke-Device shell input text $note
        Invoke-Device shell input keyevent KEYCODE_BACK
        Read-Screen
        Tap-Control 'Done'
    }
    Read-Screen
    Tap-Control 'Save'
    Read-Screen
    if ($script:nodes.Where({ $_.'content-desc' -eq 'Add expense to Coffee' })) {
        Tap-Control 'Coffee'
        Read-Screen
    }
}

function Assert-Restart {
    $before = $script:screen
    Assert-Offline
    Invoke-Device shell am force-stop $package
    Invoke-Device shell am start -W -n "$package/.MainActivity"
    Read-Screen
    Tap-Control 'Coffee'
    Read-Screen
    Assert-Offline
    if ($script:screen -cne $before) { throw "Changed after restart: $script:screen" }
    Write-Output "Offline restart: $script:screen"
}

if ($Serial -notmatch '^emulator-\d+$') { throw 'Use a disposable emulator.' }
Assert-Offline
Invoke-Device shell am start -W -n "$package/.MainActivity"
Read-Screen
Tap-Control 'Skip'
Read-Screen
if ($screen -notlike '*Create a bucket like Groceries*') { throw 'Expected a fresh install.' }
Tap-Control '+ New bucket'
Invoke-Device shell input text Coffee
Read-Screen
Tap-Control 'Create'
Read-Screen
Submit-Expense '18.50' 'Latte'
if ($screen -notmatch '\|Coffee\|\$18\.50\|[^|]+\|[^|]+:\d{2}[^|]*\|\$18\.50\|Latte') {
    throw "Unexpected purchase: $screen"
}
Assert-Restart
foreach ($total in '18.51', '18.52', '18.53') {
    Submit-Expense '0.01'
    if (!$screen.Contains('Coffee|$' + $total + '|')) { throw "Unexpected total: $screen" }
}
$expected = $screen
foreach ($invalid in '0', '1.234', '-5') {
    Submit-Expense $invalid
    if ($screen -notlike '*Enter an amount*') { throw "Missing validation: $screen" }
    Tap-Control 'Collapse Coffee'
    Read-Screen
    Tap-Control 'Coffee'
    Read-Screen
    if ($screen -cne $expected) { throw "Invalid input changed purchases: $screen" }
}
Assert-Restart
