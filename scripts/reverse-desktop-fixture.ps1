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
# A marker in the real desktop frame confirms hit testing from a resized phone viewport.
$marker=New-Object Windows.Forms.Panel
$marker.Location=New-Object Drawing.Point(24,18)
$marker.Size=New-Object Drawing.Size(90,46)
$marker.BackColor=[Drawing.Color]::FromArgb(240,20,185)
$form.Controls.Add($marker)
$marker.BringToFront()
$script:stage='idle'
$shell=New-Object -ComObject Shell.Application
Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;
using System.Text;
public static class FixtureWindow {
    [DllImport("user32")] public static extern IntPtr GetForegroundWindow();
    [DllImport("user32", CharSet=CharSet.Unicode)] public static extern int GetClassName(IntPtr h,StringBuilder s,int n);
    [DllImport("user32", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr h,StringBuilder s,int n);
    [DllImport("user32")] public static extern uint GetWindowThreadProcessId(IntPtr h,out uint pid);
}
"@
function TaskViewForeground {
    $handle=[FixtureWindow]::GetForegroundWindow()
    [uint32]$shellPid=0
    [void][FixtureWindow]::GetWindowThreadProcessId($handle,[ref]$shellPid)
    $process=Get-Process -Id $shellPid -ErrorAction SilentlyContinue
    if($process.ProcessName -notin @('explorer','ShellExperienceHost','ShellHost')){return $false}
    $class=New-Object Text.StringBuilder 256
    $title=New-Object Text.StringBuilder 256
    [void][FixtureWindow]::GetClassName($handle,$class,256)
    [void][FixtureWindow]::GetWindowText($handle,$title,256)
    # Win10 uses a dedicated class. Win11 hosts the shell surface in a XAML island.
    $knownTitle=$title.ToString() -match '^(Task View|\u4efb\u52a1\u89c6\u56fe|\u5de5\u4f5c\u6aa2\u8996)$'
    return ($class.ToString() -eq 'MultitaskingViewFrame' -or $knownTitle)
}
$seed='LinkOS isolated toolbar fixture'
$script:canUseClipboard=$false
$script:copyReal=$false
$script:pasteReal=$false
$marker.Add_MouseDown({
    if($script:stage -ne 'idle'){return}
    $box.Text=$seed;$box.Focus();$box.SelectAll()
    $script:stage='touched'
    $marker.BackColor=[Drawing.Color]::FromArgb(20,225,150)
    [IO.File]::WriteAllText((Join-Path $Output 'fixture-touch.txt'),'traditional collapsed viewport')
})
$box.Add_KeyDown({param($sender,$event)
    if($event.Control -and $event.KeyCode -eq 'C' -and $script:stage -eq 'touched'){
        # Never overwrite an existing desktop clipboard, including delayed/custom formats.
        $data=[Windows.Forms.Clipboard]::GetDataObject()
        $script:canUseClipboard=($null -eq $data -or @($data.GetFormats($false)).Count -eq 0)
        if(-not $script:canUseClipboard){$event.SuppressKeyPress=$true}
        $script:stage='copy-key'
    }elseif($event.Control -and $event.KeyCode -eq 'V' -and $script:stage -eq 'copied'){
        if(-not $script:canUseClipboard -or [Windows.Forms.Clipboard]::GetText() -ne $seed){$event.SuppressKeyPress=$true}
        $script:stage='paste-key'
    }
})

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
    if($script:stage -eq 'copy-key'){
        if($script:canUseClipboard){$script:copyReal=[Windows.Forms.Clipboard]::GetText() -eq $seed}
        $box.Select($box.TextLength,0)
        $marker.BackColor=[Drawing.Color]::FromArgb(235,150,20)
        $script:stage='copied'
    }elseif($script:stage -eq 'paste-key'){
        $script:pasteReal=$script:copyReal -and $box.Text -eq ($seed+$seed)
        $marker.BackColor=[Drawing.Color]::FromArgb(40,115,235)
        $script:stage='pasted'
    }elseif($script:stage -eq 'pasted'){
        if(TaskViewForeground){
            [Windows.Forms.SendKeys]::SendWait('{ESC}')
            $form.Activate()
            $marker.BackColor=[Drawing.Color]::FromArgb(165,55,230)
            $script:stage='apps'
        }
    }elseif($script:stage -eq 'apps' -and $form.WindowState -eq [Windows.Forms.FormWindowState]::Minimized){
        $script:stage='desktop'
        # Ask Explorer to undo its immediately preceding minimize-all, including the test windows.
        $shell.UndoMinimizeALL()
        $form.WindowState=[Windows.Forms.FormWindowState]::Normal;$form.Activate()
        $marker.BackColor=[Drawing.Color]::FromArgb(240,75,35)
        $report=@{traditional_collapsed_touch=$true;native_ctrl_c=$true;native_ctrl_v=$true;clipboard_initially_empty=$script:canUseClipboard;
            actual_clipboard_copy=$script:copyReal;actual_clipboard_paste=$script:pasteReal;windows_task_view=$true;desktop_minimized_fixture=$true}
        [IO.File]::WriteAllText((Join-Path $Output 'toolbar-native.json'),($report|ConvertTo-Json -Compress),[Text.Encoding]::UTF8)
    }
    $rect=@{x=$form.Left;y=$form.Top;width=$form.Width;height=$form.Height}
    [IO.File]::WriteAllText((Join-Path $Output 'fixture-rect.json'),($rect|ConvertTo-Json -Compress),[Text.Encoding]::UTF8)
})
$form.Add_Shown({$other.Show();$form.Activate();$box.Focus();[IO.File]::WriteAllText((Join-Path $Output 'fixture-ready'),'ready');$timer.Start()})
try{[Windows.Forms.Application]::Run($form)}finally{
    if($script:canUseClipboard -and [Windows.Forms.Clipboard]::GetText() -eq $seed){[Windows.Forms.Clipboard]::Clear()}
    if($script:stage -like 'apps*' -and $form.WindowState -eq [Windows.Forms.FormWindowState]::Minimized){$shell.UndoMinimizeALL()}
    $timer.Dispose();$other.Dispose();$form.Dispose()
}
