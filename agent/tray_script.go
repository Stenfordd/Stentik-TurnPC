package main

// trayPS is the tray icon (PowerShell + Windows Forms, no extra install). It talks to the agent's local API.
// Icon colour: grey = no server running, orange = starting/stopping, green = running.
// Right-click (2.8: dark menu with icons): per server a status line, Open console / Players / Start / Stop / Restart / Open folder; double-click opens the console.
const trayPS = `
$ErrorActionPreference = 'SilentlyContinue'
$mtx = New-Object System.Threading.Mutex($false, 'Local\StentikServerTray')
if (-not $mtx.WaitOne(0)) { exit }
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
[System.Windows.Forms.Application]::EnableVisualStyles()
$global:api = 'http://127.0.0.1:47811'
$global:hdr = @{ 'X-Stentik' = '1' }

function global:Get-Status([string]$watch) {
  $u = "$global:api/status"; if ($watch) { $u += "?watch=" + [uri]::EscapeDataString($watch) }
  try { return Invoke-RestMethod -Uri $u -Headers $global:hdr -TimeoutSec 3 } catch { return $null }
}
function global:Send-Do($body) {
  try { Invoke-RestMethod -Uri "$global:api/do" -Method Post -Headers $global:hdr -ContentType 'application/json' -Body ($body | ConvertTo-Json) -TimeoutSec 5 | Out-Null } catch {}
}
function global:New-Dot([System.Drawing.Color]$c) {
  $b = New-Object System.Drawing.Bitmap 16, 16
  $g = [System.Drawing.Graphics]::FromImage($b)
  $g.SmoothingMode = 'AntiAlias'
  $g.FillRectangle((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(60, 60, 64))), 1, 3, 14, 11)
  $g.FillEllipse((New-Object System.Drawing.SolidBrush $c), 4, 5, 8, 8)
  $g.DrawRectangle((New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(20, 20, 20))), 1, 3, 13, 10)
  $g.Dispose()
  return [System.Drawing.Icon]::FromHandle($b.GetHicon())
}
$global:icons = @{
  stopped  = New-Dot ([System.Drawing.Color]::FromArgb(140, 140, 140))
  starting = New-Dot ([System.Drawing.Color]::FromArgb(240, 160, 40))
  running  = New-Dot ([System.Drawing.Color]::FromArgb(70, 200, 90))
}


# ---- 2.8 look: a dark menu with icons ----
try {
Add-Type -ReferencedAssemblies System.Windows.Forms, System.Drawing -TypeDefinition @'
using System.Drawing;
using System.Windows.Forms;
public class StColors : ProfessionalColorTable {
  static Color bg = Color.FromArgb(30, 31, 36), hi = Color.FromArgb(55, 58, 68), bd = Color.FromArgb(66, 68, 78);
  public override Color ToolStripDropDownBackground { get { return bg; } }
  public override Color ImageMarginGradientBegin { get { return bg; } }
  public override Color ImageMarginGradientMiddle { get { return bg; } }
  public override Color ImageMarginGradientEnd { get { return bg; } }
  public override Color MenuItemSelected { get { return hi; } }
  public override Color MenuItemSelectedGradientBegin { get { return hi; } }
  public override Color MenuItemSelectedGradientEnd { get { return hi; } }
  public override Color MenuItemPressedGradientBegin { get { return hi; } }
  public override Color MenuItemPressedGradientEnd { get { return hi; } }
  public override Color MenuItemBorder { get { return Color.FromArgb(90, 150, 230); } }
  public override Color MenuBorder { get { return bd; } }
  public override Color SeparatorDark { get { return bd; } }
  public override Color SeparatorLight { get { return bg; } }
}
public class StRenderer : ToolStripProfessionalRenderer {
  public StRenderer() : base(new StColors()) { RoundedEdges = false; }
  protected override void OnRenderItemText(ToolStripItemTextRenderEventArgs e) {
    if (!(e.Item.Tag is string && (string)e.Item.Tag == "keep")) e.TextColor = e.Item.Enabled ? Color.FromArgb(232, 232, 236) : Color.FromArgb(120, 122, 130);
    base.OnRenderItemText(e);
  }
  protected override void OnRenderArrow(ToolStripArrowRenderEventArgs e) { e.ArrowColor = Color.FromArgb(200, 200, 205); base.OnRenderArrow(e); }
}
'@
$global:renderer = New-Object StRenderer
} catch { $global:renderer = $null }

function global:New-Glyph([string]$k) {
  $b = New-Object System.Drawing.Bitmap 16, 16
  $g = [System.Drawing.Graphics]::FromImage($b)
  $g.SmoothingMode = 'AntiAlias'
  $C = { param($r, $gg, $bb) [System.Drawing.Color]::FromArgb($r, $gg, $bb) }
  $pen = { param($c, $w) $p = New-Object System.Drawing.Pen $c, $w; $p.StartCap = 'Round'; $p.EndCap = 'Round'; $p }
  switch ($k) {
    'console' {
      $g.FillRectangle((New-Object System.Drawing.SolidBrush (& $C 20 22 26)), 1, 2, 14, 12)
      $g.DrawRectangle((& $pen (& $C 150 155 165) 1), 1, 2, 13, 11)
      $g.DrawLines((& $pen (& $C 120 220 130) 1.6), [System.Drawing.PointF[]]@((New-Object System.Drawing.PointF 4, 5.5), (New-Object System.Drawing.PointF 6.5, 8), (New-Object System.Drawing.PointF 4, 10.5)))
      $g.DrawLine((& $pen (& $C 200 200 205) 1.4), 8, 11, 12, 11)
    }
    'start' { $g.FillPolygon((New-Object System.Drawing.SolidBrush (& $C 80 205 100)), [System.Drawing.PointF[]]@((New-Object System.Drawing.PointF 4, 2.5), (New-Object System.Drawing.PointF 13.5, 8), (New-Object System.Drawing.PointF 4, 13.5))) }
    'stop' { $g.FillRectangle((New-Object System.Drawing.SolidBrush (& $C 225 75 70)), 3.5, 3.5, 9, 9) }
    'restart' {
      $g.DrawArc((& $pen (& $C 240 165 50) 2), 3, 3, 10, 10, -60, 290)
      $g.FillPolygon((New-Object System.Drawing.SolidBrush (& $C 240 165 50)), [System.Drawing.PointF[]]@((New-Object System.Drawing.PointF 9, 1), (New-Object System.Drawing.PointF 14, 3.5), (New-Object System.Drawing.PointF 10, 7)))
    }
    'folder' {
      $g.FillPolygon((New-Object System.Drawing.SolidBrush (& $C 200 150 50)), [System.Drawing.PointF[]]@((New-Object System.Drawing.PointF 1, 3), (New-Object System.Drawing.PointF 6, 3), (New-Object System.Drawing.PointF 7.5, 5), (New-Object System.Drawing.PointF 15, 5), (New-Object System.Drawing.PointF 15, 13), (New-Object System.Drawing.PointF 1, 13)))
      $g.FillRectangle((New-Object System.Drawing.SolidBrush (& $C 240 195 85)), 1, 6.5, 14, 6.5)
    }
    'web' {
      $p = & $pen (& $C 90 160 240) 1.3
      $g.DrawEllipse($p, 1.5, 1.5, 13, 13); $g.DrawEllipse($p, 5, 1.5, 6, 13); $g.DrawLine($p, 1.5, 8, 14.5, 8)
    }
    'power' {
      $p = & $pen (& $C 235 95 85) 1.8
      $g.DrawArc($p, 2.5, 3, 11, 11, -50, 280); $g.DrawLine($p, 8, 1.5, 8, 7.5)
    }
    'hide' {
      $p = & $pen (& $C 150 152 160) 1.4
      $g.DrawEllipse($p, 2, 2, 12, 12); $g.DrawLine($p, 4.5, 11.5, 11.5, 4.5)
    }
    'game' {
      $br = New-Object System.Drawing.SolidBrush (& $C 95 175 70)
      $g.FillRectangle($br, 1, 4, 14, 8)
      $g.FillRectangle((New-Object System.Drawing.SolidBrush (& $C 120 85 50)), 1, 10, 14, 4)
      $g.FillRectangle((New-Object System.Drawing.SolidBrush (& $C 150 110 70)), 3, 11, 3, 2)
      $g.FillRectangle((New-Object System.Drawing.SolidBrush (& $C 150 110 70)), 9, 12, 4, 1)
      $g.FillRectangle((New-Object System.Drawing.SolidBrush (& $C 130 205 95)), 3, 5, 4, 2)
    }
    'player' {
      $br = New-Object System.Drawing.SolidBrush (& $C 120 190 240)
      $g.FillEllipse($br, 5, 1.5, 6, 6); $g.FillPie($br, 2, 8.5, 12, 12, 180, 180)
    }
  }
  $g.Dispose()
  return $b
}
$global:glyph = @{}
foreach ($k in 'game', 'console', 'start', 'stop', 'restart', 'folder', 'web', 'power', 'hide', 'player') { $global:glyph[$k] = New-Glyph $k }
function global:New-DotImage([System.Drawing.Color]$c) {
  $b = New-Object System.Drawing.Bitmap 16, 16
  $g = [System.Drawing.Graphics]::FromImage($b); $g.SmoothingMode = 'AntiAlias'
  $g.FillEllipse((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(70, $c))), 1, 1, 14, 14)
  $g.FillEllipse((New-Object System.Drawing.SolidBrush $c), 4, 4, 8, 8)
  $g.Dispose(); return $b
}
$global:stateColor = @{
  running  = [System.Drawing.Color]::FromArgb(80, 205, 100)
  starting = [System.Drawing.Color]::FromArgb(240, 165, 50)
  stopping = [System.Drawing.Color]::FromArgb(240, 165, 50)
  stopped  = [System.Drawing.Color]::FromArgb(140, 142, 150)
}
$global:dots = @{}
foreach ($k in $global:stateColor.Keys) { $global:dots[$k] = New-DotImage $global:stateColor[$k] }
function global:Add-Item($items, [string]$text, [string]$glyph, $onClick) {
  $i = New-Object System.Windows.Forms.ToolStripMenuItem $text
  if ($glyph) { $i.Image = $global:glyph[$glyph] }
  $i.Padding = New-Object System.Windows.Forms.Padding(2, 3, 2, 3)
  if ($onClick) { $i.Add_Click($onClick) }
  $items.Add($i) | Out-Null
  return $i
}

$global:ni = New-Object System.Windows.Forms.NotifyIcon
$global:ni.Icon = $global:icons.stopped
$global:ni.Text = 'Minecraft servers'
$global:ni.Visible = $true
$global:menu = New-Object System.Windows.Forms.ContextMenuStrip
$global:ni.ContextMenuStrip = $global:menu
$global:menu.Font = New-Object System.Drawing.Font('Segoe UI', 9.5)
$global:menu.Padding = New-Object System.Windows.Forms.Padding(2, 4, 2, 4)
if ($global:renderer) { $global:menu.Renderer = $global:renderer }
$global:last = $null
$global:prev = @{}
$global:forms = @{}

function global:Open-Console($s) {
  if ($global:forms.ContainsKey($s.id) -and -not $global:forms[$s.id].IsDisposed) { $global:forms[$s.id].Activate(); return }
  $f = New-Object System.Windows.Forms.Form
  $f.Text = "Console - " + $s.name
  $f.Size = New-Object System.Drawing.Size(900, 560)
  $f.StartPosition = 'CenterScreen'
  $f.Icon = $global:icons.running
  $tb = New-Object System.Windows.Forms.TextBox
  $tb.Multiline = $true; $tb.ReadOnly = $true; $tb.ScrollBars = 'Vertical'; $tb.WordWrap = $true
  $tb.Font = New-Object System.Drawing.Font('Consolas', 9)
  $tb.BackColor = [System.Drawing.Color]::FromArgb(24, 24, 28); $tb.ForeColor = [System.Drawing.Color]::FromArgb(220, 220, 220)
  $tb.Dock = 'Fill'
  $bottom = New-Object System.Windows.Forms.Panel; $bottom.Dock = 'Bottom'; $bottom.Height = 34
  $in = New-Object System.Windows.Forms.TextBox; $in.Font = New-Object System.Drawing.Font('Consolas', 10)
  $in.SetBounds(6, 6, 640, 24); $in.Anchor = 'Left,Right,Top'
  $send = New-Object System.Windows.Forms.Button; $send.Text = 'Send'; $send.SetBounds(652, 4, 70, 26); $send.Anchor = 'Right,Top'
  $stop = New-Object System.Windows.Forms.Button; $stop.Text = 'Stop server'; $stop.SetBounds(728, 4, 150, 26); $stop.Anchor = 'Right,Top'
  $bottom.Controls.AddRange(@($in, $send, $stop))
  $f.Controls.Add($tb); $f.Controls.Add($bottom)
  $id = $s.id
  $doSend = { if ($in.Text.Trim()) { Send-Do @{ server = $id; line = $in.Text }; $in.Text = '' } }.GetNewClosure()
  $send.Add_Click($doSend)
  $in.Add_KeyDown({ param($o, $e) if ($e.KeyCode -eq 'Enter') { $e.SuppressKeyPress = $true; & $doSend } }.GetNewClosure())
  $stop.Add_Click({ if ([System.Windows.Forms.MessageBox]::Show('Stop the server? Players get a 10 second warning.', 'Stop server', 'YesNo', 'Question') -eq 'Yes') { Send-Do @{ server = $id; cmd = 'stop' } } }.GetNewClosure())
  $t = New-Object System.Windows.Forms.Timer; $t.Interval = 1500
  $seen = @{ t = '' }
  $t.Add_Tick({
    $st = Get-Status $id
    if (-not $st) { return }
    $me = $st.servers | Where-Object { $_.id -eq $id }
    if (-not $me) { return }
    $f.Text = $me.name + " - " + $me.state + $(if ($me.state -eq 'running') { ", " + @($me.players).Count + " players" } else { '' })
    $txt = ($me.lines -join "` + "`r`n" + `")
    if ($txt -ne $seen.t) {
      $seen.t = $txt
      $tb.Text = $txt; $tb.SelectionStart = $tb.TextLength; $tb.ScrollToCaret()
    }
  }.GetNewClosure())
  $f.Add_FormClosed({ $t.Stop() }.GetNewClosure())
  $t.Start()
  $global:forms[$id] = $f
  $f.Show(); $f.Activate(); $in.Focus()
}


# ---- Play: the game for that server (a Prism instance with the server's name, joining it), else CurseForge ----
function global:Find-Prism {
  foreach ($p in @("$env:LOCALAPPDATA\Programs\PrismLauncher\prismlauncher.exe", "$env:ProgramFiles\PrismLauncher\prismlauncher.exe",
      "${env:ProgramFiles(x86)}\PrismLauncher\prismlauncher.exe", "$env:USERPROFILE\scoop\apps\prismlauncher\current\prismlauncher.exe",
      "$env:APPDATA\PrismLauncher\prismlauncher.exe")) { if (Test-Path $p) { return $p } }
  return $null
}
function global:Norm([string]$t) { return ($t.ToLower() -replace '[^a-z0-9]', '') }
function global:Find-Instance([string]$serverName) {
  $key = Norm ($serverName -replace '(?i)\s*server$', '')
  $dir = "$env:APPDATA\PrismLauncher\instances"
  if (-not $key -or -not (Test-Path $dir)) { return $null }
  $all = @(Get-ChildItem $dir -Directory | Where-Object { Test-Path (Join-Path $_.FullName 'instance.cfg') })
  foreach ($d in $all) { if ((Norm $d.Name) -eq $key) { return $d.Name } }
  foreach ($d in $all) { $n = Norm $d.Name; if ($n.Contains($key) -and ($key.Contains('beta') -or -not $n.Contains('beta'))) { return $d.Name } }
  return $null
}
function global:Start-Game($sv) {
  $port = 25565
  try {
    $line = Get-Content (Join-Path $sv.dir 'server.properties') | Where-Object { $_ -match '^server-port=' } | Select-Object -First 1
    if ($line) { $port = [int]($line -replace '^server-port=', '') }
  } catch {}
  $prism = Find-Prism
  $inst = Find-Instance $sv.name
  if ($prism -and $inst) {
    Start-Process $prism -ArgumentList @('--launch', ('"' + $inst + '"'), '--server', ('localhost:' + $port))
    return
  }
  $cf = "$env:LOCALAPPDATA\Programs\CurseForge Windows\CurseForge.exe"
  if (-not (Test-Path $cf)) { $cf = "$env:ProgramFiles\CurseForge Windows\CurseForge.exe" }
  if (Test-Path $cf) { Start-Process $cf; return }
  $global:ni.ShowBalloonTip(4000, 'Stentik', ('No Prism instance or CurseForge found for ' + $sv.name + '.'), 'Warning')
}

function global:Build-Menu {
  $global:menu.Items.Clear()
  $st = $global:last
  $title = New-Object System.Windows.Forms.ToolStripLabel 'STENTIK SERVERS'
  $title.Font = New-Object System.Drawing.Font('Segoe UI', 8, [System.Drawing.FontStyle]::Bold)
  $title.ForeColor = [System.Drawing.Color]::FromArgb(130, 135, 150); $title.Tag = 'keep'
  $title.Padding = New-Object System.Windows.Forms.Padding(4, 2, 0, 2)
  $global:menu.Items.Add($title) | Out-Null
  if (-not $st -or -not $st.servers) {
    $na = $global:menu.Items.Add('Server agent not reachable'); $na.Enabled = $false
  } else {
    foreach ($s in $st.servers) {
      $sv = $s
      $global:menu.Items.Add('-') | Out-Null
      $state = [string]$s.state; if (-not $global:stateColor.ContainsKey($state)) { $state = 'stopped' }
      $head = New-Object System.Windows.Forms.ToolStripLabel ($s.name -replace ' Server$', '')
      $head.Image = $global:dots[$state]
      $head.Font = New-Object System.Drawing.Font('Segoe UI', 10, [System.Drawing.FontStyle]::Bold)
      $head.ForeColor = [System.Drawing.Color]::FromArgb(240, 240, 244); $head.Tag = 'keep'
      $head.Padding = New-Object System.Windows.Forms.Padding(2, 4, 0, 0)
      $global:menu.Items.Add($head) | Out-Null
      $info = switch ($state) {
        'running'  { 'Running  -  ' + @($s.players).Count + ' / ' + $s.max + ' players' }
        'starting' { 'Starting...' + $(if ($s.by -and $s.by -ne 'PC') { '  (by ' + $s.by + ')' } else { '' }) }
        'stopping' { 'Stopping...' }
        default    { 'Stopped' }
      }
      $sub = New-Object System.Windows.Forms.ToolStripLabel $info
      $sub.ForeColor = $global:stateColor[$state]; $sub.Tag = 'keep'
      $sub.Font = New-Object System.Drawing.Font('Segoe UI', 8.5)
      $sub.Padding = New-Object System.Windows.Forms.Padding(22, 0, 0, 4)
      $global:menu.Items.Add($sub) | Out-Null
      $live = $state -eq 'running' -or $state -eq 'starting'
      Add-Item $global:menu.Items 'Play' 'game' ({ Start-Game $sv }.GetNewClosure()) | Out-Null
      Add-Item $global:menu.Items 'Open console' 'console' ({ Open-Console $sv }.GetNewClosure()) | Out-Null
      if ($live) {
        if (@($s.players).Count) {
          $pl = Add-Item $global:menu.Items ('Players online (' + @($s.players).Count + ')') 'player' $null
          if ($global:renderer) { $pl.DropDown.Renderer = $global:renderer }
          foreach ($n in @($s.players)) { $pl.DropDownItems.Add([string]$n) | Out-Null }
        }
        Add-Item $global:menu.Items 'Restart' 'restart' ({ Send-Do @{ server = $sv.id; cmd = 'restart' } }.GetNewClosure()) | Out-Null
        Add-Item $global:menu.Items 'Stop' 'stop' ({ Send-Do @{ server = $sv.id; cmd = 'stop' } }.GetNewClosure()) | Out-Null
      } else {
        Add-Item $global:menu.Items 'Start' 'start' ({ Send-Do @{ server = $sv.id; cmd = 'start' } }.GetNewClosure()) | Out-Null
      }
      Add-Item $global:menu.Items 'Open folder' 'folder' ({ Start-Process explorer.exe $sv.dir }.GetNewClosure()) | Out-Null
    }
  }
  $global:menu.Items.Add('-') | Out-Null
  Add-Item $global:menu.Items 'Web panel' 'web' { Start-Process 'https://stenfordd.github.io/Stentik-TurnPC/' } | Out-Null
  Add-Item $global:menu.Items 'Cancel PC shutdown' 'power' { Send-Do @{ server = ''; cmd = 'cancelshutdown' }; Start-Process shutdown.exe -ArgumentList '/a' -WindowStyle Hidden } | Out-Null
  Add-Item $global:menu.Items 'Hide this icon' 'hide' { $global:ni.Visible = $false; [System.Windows.Forms.Application]::Exit() } | Out-Null
}
$global:menu.Add_Opening({ Build-Menu })
Build-Menu

$global:ni.Add_DoubleClick({
  $st = $global:last
  if ($st -and $st.servers) {
    $s = $st.servers | Where-Object { $_.state -eq 'running' -or $_.state -eq 'starting' } | Select-Object -First 1
    if (-not $s) { $s = $st.servers | Sort-Object { [int64]$_.logAge } | Select-Object -First 1 }
    Open-Console $s
  }
})

$timer = New-Object System.Windows.Forms.Timer
$timer.Interval = 3000
$timer.Add_Tick({
  $st = Get-Status ''
  $global:last = $st
  if (-not $st) { $global:ni.Icon = $global:icons.stopped; $global:ni.Text = 'Server agent not running'; return }
  $run = @($st.servers | Where-Object { $_.state -eq 'running' })
  $busy = @($st.servers | Where-Object { $_.state -eq 'starting' -or $_.state -eq 'stopping' })
  if ($busy.Count) { $global:ni.Icon = $global:icons.starting } elseif ($run.Count) { $global:ni.Icon = $global:icons.running } else { $global:ni.Icon = $global:icons.stopped }
  $tip = if ($run.Count) { ($run | ForEach-Object { $_.name + ': ' + @($_.players).Count + ' online' }) -join "` + "`n" + `" } elseif ($busy.Count) { $busy[0].name + ': ' + $busy[0].state } else { 'No server running' }
  if ($tip.Length -gt 63) { $tip = $tip.Substring(0, 63) }
  $global:ni.Text = $tip
  foreach ($s in $st.servers) {
    $old = $global:prev[$s.id]
    if ($old -and $old -ne $s.state) {
      $who = if ($s.by -and $s.by -ne 'PC') { ' by ' + $s.by } else { '' }
      if ($s.state -eq 'starting') { $global:ni.ShowBalloonTip(5000, $s.name, 'Server is starting' + $who + '. Double-click the icon for the console.', 'Info') }
      elseif ($s.state -eq 'running') { $global:ni.ShowBalloonTip(4000, $s.name, 'Server is up.', 'Info') }
      elseif ($s.state -eq 'stopped') { $global:ni.ShowBalloonTip(4000, $s.name, 'Server stopped.', 'Info') }
    }
    $global:prev[$s.id] = $s.state
  }
})
$timer.Start()
[System.Windows.Forms.Application]::Run()
$global:ni.Visible = $false
`
