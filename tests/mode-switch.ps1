# Run against a fresh, offline, English-language emulator with the debug APK installed.
param([Parameter(Mandatory)][string]$Serial, [string]$Adb = 'adb')
. "$PSScriptRoot/device.ps1"
if ($Serial -notmatch '^emulator-\d+$') { throw 'Use a disposable emulator.' }

function Open-Control($label) {
    if ($label -eq '+ New bucket' -and !$script:screen.Contains($label)) {
        # Budget summaries and target actions can push the create button below the fold.
        $scroll = $script:nodes | Where-Object { $_.'resource-id' -eq "$package`:id/scroll" } | Select-Object -First 1
        $bounds = [regex]::Matches($scroll.bounds, '\d+').Value
        $x = [int](([int]$bounds[0] + [int]$bounds[2]) / 2)
        Invoke-Device shell input swipe $x ([int]$bounds[3] - 60) $x ([int]$bounds[1] + 60) 300
        Read-Screen
    }
    Tap-Control $label
    Read-Screen
}

function Assert-Visible($label) {
    if (!$script:screen.Contains($label)) { throw "Missing $label on $script:screen" }
}

function Enter-Plan($target) {
    Assert-Visible 'Monthly income'
    if (!$nodes.Where({ $_.text -eq 'Monthly income' -and $_.focused -eq 'true' })) {
        Tap-Control 'Monthly income'
    }
    Invoke-Device shell input text 500
    Read-Screen
    Tap-Control 'Monthly target'
    Invoke-Device shell input text $target
    Read-Screen
    Assert-Visible 'unallocated'
    Open-Control 'Start budgeting'
}

function New-TargetedBucket($name, $amount) {
    Open-Control '+ New bucket'
    Invoke-Device shell input text $name
    Read-Screen
    Tap-Control 'Monthly target'
    Invoke-Device shell input text $amount
    Read-Screen
    Open-Control 'Create'
}

function Restart-Buckets {
    Invoke-Device shell am force-stop $package
    Invoke-Device shell am start -W -n "$package/.MainActivity" | Out-Null
    Read-Screen
}

Assert-Offline
Restart-Buckets
$starter = $nodes | Where-Object { $_.text -like 'Restaurants*' } | Select-Object -First 1
if (!$starter -or $screen -notlike '*Choose starter buckets*') { throw 'Expected a fresh install.' }
Tap-Control $starter.text
Open-Control 'Tracking'
Open-Control 'Add expense to Restaurants'
Tap-Control '8'
Tap-Control '0'
Open-Control 'Save'
Assert-Visible '$80.00 spent'
Open-Control 'Settings'
Open-Control 'Switch to Budgeting'
Enter-Plan 200
Assert-Visible '$120.00 left'
Open-Control 'Settings'
Open-Control 'Switch to Tracking'
Restart-Buckets
Assert-Visible '$80.00 spent'
if ($screen -match 'left|unallocated|spent of') { throw "Plan visible in Tracking: $screen" }
Open-Control 'Settings'
Open-Control 'Switch to Budgeting'
Assert-Visible '$120.00 left'

$before = $screen
$period = ($nodes | Where-Object { $_.text -match '^[A-Za-z]+ [0-9]{4}$' } | Select-Object -First 1).text
Open-Control 'Settings'
Open-Control 'Reset monthly plan'
Assert-Visible "$period only"
Assert-Visible '$500.00'
Assert-Visible '$200.00'
Open-Control 'Cancel'
if ($screen -cne $before) { throw "Cancel changed the plan: $screen" }
Open-Control 'Settings'
Open-Control 'Reset monthly plan'
Open-Control 'Reset plan'
Restart-Buckets
Assert-Visible 'Set monthly plan'
Assert-Visible '$80.00 spent'
Open-Control 'Next month'
Assert-Visible '$200.00 left'
Open-Control 'Previous month'
Open-Control 'Set monthly plan'
Enter-Plan 250
Restart-Buckets
Assert-Visible '$170.00 left'
Open-Control 'Restaurants'
Assert-Visible 'View all (1)'
Open-Control 'Next month'
Assert-Visible '$200.00 left'
Open-Control 'Previous month'
Assert-Visible '$170.00 left'
# A reset outside the current month must not clear the replacement plan.
Open-Control 'Next month'
Open-Control 'Settings'
Open-Control 'Reset monthly plan'
Open-Control 'Reset plan'
Restart-Buckets
Assert-Visible '$170.00 left'
Open-Control 'Next month'
Assert-Visible 'Set monthly plan'
Open-Control 'Next month'
Assert-Visible '$200.00 left'
Open-Control 'Settings'
Open-Control 'Switch to Tracking'
Open-Control '+ New bucket'
Invoke-Device shell input text Books
Read-Screen
Open-Control 'Create'
Open-Control 'Settings'
Open-Control 'Switch to Budgeting'
Assert-Visible 'Set target'
Open-Control 'Set target'
Invoke-Device shell input text 50
Read-Screen
Open-Control 'This month onward'
Open-Control 'This month only'
Open-Control 'Save'
Assert-Visible '$250.00 left'
Assert-Visible '$50.00 left'
Open-Control 'Next month'
Open-Control 'Next month'
New-TargetedBucket 'Travel' 250
Assert-Visible '$50.00 unallocated'
Open-Control 'Previous month'
New-TargetedBucket 'Music' 250
Assert-Visible 'Create a bucket'
Assert-Visible '$50.00 available'
Restart-Buckets
1..4 | ForEach-Object { Open-Control 'Next month' }
Assert-Visible '$50.00 unallocated'
if ($screen -match 'Music') { throw "Overallocated bucket was saved: $screen" }
Assert-Offline
Write-Output "BB-08 passed: $screen"
