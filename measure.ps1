#Requires -Version 7
# Is it selection or luck? Runs worlds with working genes and neutral ones, where genes are inherited
# and mutate but do nothing, and compares how they end.
param(
    [int]$Seeds = 3,
    [int]$Ticks = 8000,
    [string]$Java = 'C:\Program Files\Java\jdk-17.0.20.1\bin\java.exe',
    [int]$Jobs = [Math]::Max(1, [Environment]::ProcessorCount - 2)
)
$ErrorActionPreference = 'Stop'
$bin = Join-Path $PSScriptRoot 'bin'
$runs = foreach ($kind in 'evolving', 'neutral') { foreach ($seed in 1..$Seeds) { [pscustomobject]@{ Kind = $kind; Seed = $seed } } }
$runs | ForEach-Object -ThrottleLimit $Jobs -Parallel {
    $csv = & $using:Java -XX:+UseSerialGC '-Djava.util.concurrent.ForkJoinPool.common.parallelism=1' -cp $using:bin evolution.Headless $_.Seed $using:Ticks $_.Kind
    if ($LASTEXITCODE -ne 0) { throw "seed $($_.Seed) failed" }
    $last = ($csv | ConvertFrom-Csv)[-1]
    [pscustomobject]@{ world = $_.Kind; seed = $_.Seed; herbivores = $last.herbivores; carnivores = $last.carnivores
        hunters = $last.hunters; genes = $last.genes; pureness = $last.pureness; killed = $last.killed; defence = $last.defence; smell = $last.smell }
} | Sort-Object world, seed | Format-Table -AutoSize
