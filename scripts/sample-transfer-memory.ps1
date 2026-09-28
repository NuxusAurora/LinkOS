param([Parameter(Mandatory=$true)][string]$Out)
$samples=@()
while(-not(Test-Path -LiteralPath "$Out/done")) {
    $targets=Get-Process -ErrorAction SilentlyContinue | Where-Object {$_.ProcessName -like 'linkos-*'}
    foreach($process in $targets) {$samples+=[pscustomobject]@{utc=[DateTime]::UtcNow.ToString('o');pid=$process.Id;working_set=$process.WorkingSet64;private_bytes=$process.PrivateMemorySize64}}
    Start-Sleep -Milliseconds 200
}
$samples|Export-Csv -NoTypeInformation -LiteralPath "$Out/windows-memory.csv"
if($samples.Count) {Write-Output ('Windows peak working set: '+($samples|Measure-Object working_set -Maximum).Maximum)}
