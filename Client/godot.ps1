# Runs the local Godot console build against this project.
# Override the install with $env:GODOT_HOME; the default is this machine's install.
param([Parameter(ValueFromRemainingArguments = $true)] [string[]] $GodotArgs)

$home_dir = if ($env:GODOT_HOME) { $env:GODOT_HOME } else { 'D:\Godot' }
$exe = Get-ChildItem -Path $home_dir -Filter 'Godot_*_console.exe' -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | Select-Object -First 1
if (-not $exe) {
    Write-Error "Godot console build not found in $home_dir. Set GODOT_HOME."
    exit 1
}
& $exe.FullName --path $PSScriptRoot @GodotArgs
exit $LASTEXITCODE
