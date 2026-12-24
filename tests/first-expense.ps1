# Run against a fresh, offline, English-language emulator with the debug APK installed.
param([Parameter(Mandatory)][string]$Serial, [string]$Adb = 'adb')
. "$PSScriptRoot/device.ps1"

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
