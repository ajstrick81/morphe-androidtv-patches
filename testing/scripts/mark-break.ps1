# Note the wall-clock time of a commercial break edge while watching live sports.
# Appends "<PC time> | device - | start|end [note]" to marks.txt in the capture folder,
# the format testing/scripts/live-break-analyze.py reads.
#
#   .\testing\scripts\mark-break.ps1 start
#   .\testing\scripts\mark-break.ps1 end
#   .\testing\scripts\mark-break.ps1 start "timeout, 2nd qtr"
#   .\testing\scripts\mark-break.ps1 note "halftime show"
#
# Press the key the moment the ad (start) or the game (end) appears on screen.
# A few seconds late is fine; say so in the note if you were well off.
param(
    [Parameter(Mandatory = $true, Position = 0)][ValidateSet('start', 'end', 'note')][string]$Kind,
    [Parameter(Position = 1)][string]$Note = '',
    [string]$Dir = 'E:\Morphe\logs\Prime Video\nba-2026-12-11'
)
New-Item -ItemType Directory -Force -Path $Dir | Out-Null
$line = '{0} | device - | {1} {2}' -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Kind, $Note
Add-Content -Path (Join-Path $Dir 'marks.txt') -Value $line.TrimEnd() -Encoding utf8
Write-Output $line
