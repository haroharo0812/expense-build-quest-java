param(
    [Parameter(Mandatory)] [string]$Exe,
    [string]$ExeArgs = '',
    [string]$WorkDir = '',
    [Parameter(Mandatory)] [string]$TitleLike,
    [Parameter(Mandatory)] [string]$Out,
    [Parameter(Mandatory)] [string]$Steps   # 例: "wait:3000;shot:w_title;key:112;wait:500;shot:w_help"
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -Namespace KS -Name N -MemberDefinition @'
[System.Runtime.InteropServices.DllImport("user32.dll")] public static extern bool PrintWindow(System.IntPtr h, System.IntPtr hdc, uint f);
[System.Runtime.InteropServices.DllImport("user32.dll")] public static extern bool GetWindowRect(System.IntPtr h, out RECT r);
[System.Runtime.InteropServices.DllImport("user32.dll")] public static extern bool PostMessage(System.IntPtr h, uint m, System.IntPtr w, System.IntPtr l);
[System.Runtime.InteropServices.DllImport("user32.dll")] public static extern bool SetForegroundWindow(System.IntPtr h);
[System.Runtime.InteropServices.DllImport("user32.dll", CharSet=System.Runtime.InteropServices.CharSet.Unicode)] public static extern System.IntPtr FindWindow(string c, string t);
[System.Runtime.InteropServices.DllImport("user32.dll")] public static extern void keybd_event(byte vk, byte scan, uint flags, System.UIntPtr extra);
public struct RECT { public int Left, Top, Right, Bottom; }
'@
New-Item -ItemType Directory -Force -Path $Out | Out-Null
function Save([IntPtr]$h, [string]$name) {
    $r = New-Object KS.N+RECT; [KS.N]::GetWindowRect($h, [ref]$r) | Out-Null
    $w = $r.Right - $r.Left; $hh = $r.Bottom - $r.Top
    $bmp = New-Object System.Drawing.Bitmap($w, $hh)
    $g = [System.Drawing.Graphics]::FromImage($bmp); $hdc = $g.GetHdc()
    [KS.N]::PrintWindow($h, $hdc, 2) | Out-Null; $g.ReleaseHdc($hdc); $g.Dispose()
    $p = Join-Path $Out "$name.png"; $bmp.Save($p, [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
    Write-Host "saved $p"
}
$sp = @{ FilePath = $Exe; PassThru = $true }
if ($ExeArgs) { $sp.ArgumentList = $ExeArgs }
if ($WorkDir) { $sp.WorkingDirectory = $WorkDir }
$proc = Start-Process @sp
$h = [IntPtr]::Zero
$deadline = (Get-Date).AddSeconds(90)
while ($h -eq [IntPtr]::Zero -and (Get-Date) -lt $deadline) {
    Start-Sleep -Milliseconds 500
    Add-Type -AssemblyName UIAutomationClient; $all=[System.Windows.Automation.AutomationElement]::RootElement.FindAll([System.Windows.Automation.TreeScope]::Children,[System.Windows.Automation.Condition]::TrueCondition); foreach($w in $all){ if ($w.Current.Name -like $TitleLike) { $h=[IntPtr]$w.Current.NativeWindowHandle; $wpid=$w.Current.ProcessId; break } }
}
if ($h -eq [IntPtr]::Zero) { throw 'window not found' }
foreach ($s in $Steps.Split(';')) {
    $kv = $s.Split(':', 2); $k = $kv[0]; $v = $kv[1]
    switch ($k) {
        'wait' { Start-Sleep -Milliseconds ([int]$v) }
        'shot' { Save $h $v }
        'key' {
            [KS.N]::SetForegroundWindow($h) | Out-Null; Start-Sleep -Milliseconds 150
            $vk = [byte][int]$v
            [KS.N]::keybd_event($vk, 0, 0, [UIntPtr]::Zero); Start-Sleep -Milliseconds 60
            [KS.N]::keybd_event($vk, 0, 2, [UIntPtr]::Zero); Start-Sleep -Milliseconds 250
        }
    }
}
Start-Sleep -Milliseconds 1500
[KS.N]::PostMessage($h, 0x10, [IntPtr]::Zero, [IntPtr]::Zero) | Out-Null
Start-Sleep -Milliseconds 1500
if (-not $proc.HasExited) { try { $proc.Kill() } catch {} }

