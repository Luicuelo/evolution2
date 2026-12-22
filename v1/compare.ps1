#Requires -Version 7
# Runs the Headless of evolution and of evolution2 with the same seeds and sums up their CSV.
# The two engines draw their random numbers in different order, so a seed is not the same world
# in both: compare the whole set of seeds, never seed by seed.
param(
    [int]$Seeds = 16,
    [int]$Ticks = 15000,
    [string]$Other = (Join-Path $PSScriptRoot '..\evolution\bin'),
    [string]$Out = (Join-Path $PSScriptRoot 'compare'),
    # VS Code compiles evolution with JDK 25, and this java runs both.
    [string]$Java = 'C:\Program Files\Java\jdk-25.0.1\bin\java.exe',
    [int]$Jobs = [Math]::Max(1, [Environment]::ProcessorCount - 2),
    # Keeps the CSV files already in the output folder instead of running those worlds again.
    [switch]$Reuse
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest  # A missing CSV column is an error, not a zero.
$engines = [ordered]@{ evolution = $Other; evolution2 = (Join-Path $PSScriptRoot 'bin') }
New-Item -ItemType Directory -Force $Out | Out-Null
$runs = foreach ($name in $engines.Keys) {
    foreach ($seed in 1..$Seeds) { [pscustomobject]@{ Name = $name; Bin = $engines[$name]; Seed = $seed } }
}
$runs | Where-Object { -not ($Reuse -and (Test-Path (Join-Path $Out "$($_.Name)-$($_.Seed).csv"))) } |
    ForEach-Object -ThrottleLimit $Jobs -Parallel {
    $csv = & $using:Java -XX:+UseSerialGC -cp $_.Bin evolution.Headless $_.Seed $using:Ticks
    if ($LASTEXITCODE -ne 0) { throw "$($_.Name) failed with seed $($_.Seed)" }
    $csv | Set-Content (Join-Path $using:Out "$($_.Name)-$($_.Seed).csv")
}
function Get-Median($values) {
    $sorted = @($values | Sort-Object)
    ($sorted[[Math]::Floor(($sorted.Count - 1) / 2)] + $sorted[[Math]::Floor($sorted.Count / 2)]) / 2
}
$ends = foreach ($run in $runs) {
    $rows = @(Import-Csv (Join-Path $Out "$($run.Name)-$($run.Seed).csv"))
    $first = $rows | Where-Object tick -eq 1000
    $last = $rows[-1]
    [pscustomobject]@{
        engine = $run.Name; seed = $run.Seed
        bact_1000 = [double]$first.bacteria; plants_1000 = [double]$first.plants; meat_1000 = [double]$first.meat
        births_1000 = [double]$first.births
        lowest = ($rows | ForEach-Object { [double]$_.bacteria } | Measure-Object -Minimum).Minimum
        bacteria = [double]$last.bacteria; carnivores = [double]$last.carnivores; plants = [double]$last.plants
        meat = [double]$last.meat; births = [double]$last.births
        blue = [double]$last.meanBlue; c = [double]$last.meanCarnivore
    }
}
$ends | Format-Table -AutoSize | Out-String -Width 200
"Median of $Seeds seeds, $Ticks ticks (range in brackets)"
$columns = 'bact_1000', 'plants_1000', 'meat_1000', 'births_1000', 'lowest', 'bacteria', 'carnivores', 'plants', 'meat', 'births', 'blue', 'c'
$columns | ForEach-Object {
    $column = $_
    $line = [ordered]@{ measure = $column }
    foreach ($name in $engines.Keys) {
        $values = ($ends | Where-Object engine -eq $name).$column
        $range = $values | Measure-Object -Minimum -Maximum
        $line[$name] = '{0:0.###} [{1:0.###} - {2:0.###}]' -f (Get-Median $values), $range.Minimum, $range.Maximum
    }
    [pscustomobject]$line
} | Format-Table -AutoSize | Out-String -Width 200
foreach ($name in $engines.Keys) {
    "${name}: $(@($ends | Where-Object { $_.engine -eq $name -and $_.lowest -lt 10 }).Count) of $Seeds worlds fell below 10 bacteria"
}
