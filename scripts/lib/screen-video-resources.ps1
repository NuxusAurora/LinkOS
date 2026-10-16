param([Parameter(Mandatory=$true)][string]$Exe)
$ErrorActionPreference='Stop'
$taskProcesses=@(Get-CimInstance Win32_Process)
$taskIds=@($taskProcesses | Where-Object { $_.ExecutablePath -eq $Exe } | ForEach-Object ProcessId)
if(-not $taskIds.Count){throw 'Test EXE not running'}
do {
    $taskChildren=@($taskProcesses | Where-Object { $_.ParentProcessId -in $taskIds -and $_.ProcessId -notin $taskIds } | ForEach-Object ProcessId)
    $taskIds+= $taskChildren
}while($taskChildren.Count)
$taskRows=@(Get-Process -Id $taskIds -ErrorAction Stop)
[pscustomobject]@{
    pcPrivateBytes=($taskRows | Measure-Object PrivateMemorySize64 -Sum).Sum
    pcWorkingSetBytes=($taskRows | Measure-Object WorkingSet64 -Sum).Sum
    handles=($taskRows | Measure-Object HandleCount -Sum).Sum
    threads=($taskRows | ForEach-Object {$_.Threads.Count} | Measure-Object -Sum).Sum
    cpuSeconds=($taskRows | ForEach-Object {$_.TotalProcessorTime.TotalSeconds} | Measure-Object -Sum).Sum
    processes=$taskRows.Count
} | ConvertTo-Json -Compress
