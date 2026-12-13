$path = Join-Path (Get-Location) "Client\scripts\match.gd"
$text = [System.IO.File]::ReadAllText($path)
$nl = if ($text.Contains("`r`n")) { "`r`n" } else { "`n" }
$start = $text.IndexOf("func _build_ui()")
$end = $text.IndexOf("func _on_join()")
if ($start -lt 0 -or $end -lt 0) { throw "markers start=$start end=$end" }
$t = [char]9
function L([int]$n, [string]$s) {
    return ([string]$script:t * $n) + $s
}
$lines = @(
    "func _style_hud() -> void:",
    (L 1 "_style_panel(_top_panel)"),
    (L 1 "_style_panel(_bottom_panel)"),
    (L 1 "for label in [_status, _damage, _candle_label, _discard_note, _hand_title, _order_title, _deck_label]:"),
    (L 2 "_style_label(label)"),
    (L 1 "var flame := StyleBoxFlat.new()"),
    (L 1 "flame.bg_color = Color(0.95, 0.55, 0.12)"),
    (L 1 "_candle.add_theme_stylebox_override(`"fill`", flame)"),
    (L 1 "_join_button.pressed.connect(_on_join)"),
    (L 1 "_bot_button.pressed.connect(_on_bot)"),
    (L 1 "_draw_button.pressed.connect(_on_draw)"),
    (L 1 "for color in [`"yellow`", `"green`", `"blue`", `"red`"]:"),
    (L 2 "var pick: Button = _order_row.get_node(color.capitalize())"),
    (L 2 "var ink := _ink(color)"),
    (L 2 "pick.add_theme_color_override(`"font_color`", ink)"),
    (L 2 "pick.add_theme_color_override(`"font_hover_color`", ink)"),
    (L 2 "pick.add_theme_color_override(`"font_pressed_color`", ink)"),
    (L 2 "pick.add_theme_stylebox_override(`"normal`", _card_style(color, false))"),
    (L 2 "pick.add_theme_stylebox_override(`"hover`", _card_style(color, true))"),
    (L 2 "pick.add_theme_stylebox_override(`"pressed`", _card_style(color, true))"),
    (L 2 "pick.pressed.connect(_on_order.bind(color))"),
    (L 1 "_order_row.get_node(`"Cancel`").pressed.connect(_hide_order)"),
    "",
    "func _style_panel(panel: PanelContainer) -> void:",
    (L 1 "var box := StyleBoxFlat.new()"),
    (L 1 "box.bg_color = Color(0.04, 0.05, 0.07, 0.78)"),
    (L 1 "box.set_corner_radius_all(10)"),
    (L 1 "box.content_margin_left = 12"),
    (L 1 "box.content_margin_right = 12"),
    (L 1 "box.content_margin_top = 10"),
    (L 1 "box.content_margin_bottom = 10"),
    (L 1 "panel.add_theme_stylebox_override(`"panel`", box)"),
    "",
    "func _style_label(label: Label) -> void:",
    (L 1 "label.add_theme_color_override(`"font_color`", Color(0.95, 0.95, 0.97))"),
    (L 1 "label.add_theme_color_override(`"font_outline_color`", Color(0, 0, 0, 0.85))"),
    (L 1 "label.add_theme_constant_override(`"outline_size`", 4)"),
    ""
)
$new = ($lines -join $nl) + $nl
$text = $text.Substring(0, $start) + $new + $text.Substring($end)
$utf8 = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllText($path, $text, $utf8)
Write-Output "spliced $($new.Length) chars"
