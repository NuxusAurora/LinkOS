param([Parameter(Mandatory=$true)][string]$Output)
# Own throwaway windows only; launched under the desktop-ui test reservation.
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
[Windows.Forms.Application]::EnableVisualStyles()
New-Item -ItemType Directory -Path $Output -Force | Out-Null
$form=New-Object Windows.Forms.Form
$form.Text='LinkOS Reverse Fixture A'
$form.TopMost=$true
$form.Size=New-Object Drawing.Size(800,500)
$form.StartPosition='Manual'
$form.Location=New-Object Drawing.Point(100,100)
$box=New-Object Windows.Forms.TextBox
$box.Multiline=$true
$box.Dock='Fill'
$box.Font=New-Object Drawing.Font('Segoe UI',24)
$box.Text='Reverse desktop native fixture'
$form.Controls.Add($box)
$box.Add_TextChanged({[IO.File]::WriteAllText((Join-Path $Output 'fixture-input.txt'),$box.Text,[Text.Encoding]::UTF8)})
$other=New-Object Windows.Forms.Form
$other.Text='LinkOS Reverse Fixture B'
$other.TopMost=$true
$other.Size=New-Object Drawing.Size(500,400)
$other.StartPosition='Manual'
$other.Location=New-Object Drawing.Point(1100,900)
$other.BackColor=[Drawing.Color]::DarkSeaGreen
$label=New-Object Windows.Forms.Label
$label.Text='Second application';$label.Dock='Fill';$label.Font=New-Object Drawing.Font('Segoe UI',24)
$other.Controls.Add($label)
$timer=New-Object Windows.Forms.Timer
$timer.Interval=200
$timer.Add_Tick({
    if(Test-Path -LiteralPath (Join-Path $Output 'stop-fixture')){$timer.Stop();$other.Close();$form.Close()}
    $rect=@{x=$form.Left;y=$form.Top;width=$form.Width;height=$form.Height}
    [IO.File]::WriteAllText((Join-Path $Output 'fixture-rect.json'),($rect|ConvertTo-Json -Compress),[Text.Encoding]::UTF8)
})
$form.Add_Shown({$other.Show();$form.Activate();$box.Focus();[IO.File]::WriteAllText((Join-Path $Output 'fixture-ready'),'ready');$timer.Start()})
try{[Windows.Forms.Application]::Run($form)}finally{$timer.Dispose();$other.Dispose();$form.Dispose()}
