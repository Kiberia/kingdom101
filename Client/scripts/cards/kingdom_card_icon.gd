@tool
class_name KingdomCardIcon
extends Control

## Simple geometric rank mark — no PNGs required.
@export var rank: String = "6":
	set(value):
		if rank == value:
			return
		rank = value
		queue_redraw()

@export var ink: Color = Color(0.949, 0.949, 0.969):
	set(value):
		ink = value
		queue_redraw()

func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	custom_minimum_size = Vector2(28, 28)

func _draw() -> void:
	var c := ink
	var w := size.x
	var h := size.y
	if w < 4.0 or h < 4.0:
		return
	var cx := w * 0.5
	var cy := h * 0.5
	var s := minf(w, h) * 0.42
	match rank:
		"6":
			# Chevron / spear tip (vanguard).
			var pts := PackedVector2Array([
				Vector2(cx, cy - s),
				Vector2(cx + s * 0.85, cy + s * 0.55),
				Vector2(cx, cy + s * 0.15),
				Vector2(cx - s * 0.85, cy + s * 0.55),
			])
			draw_colored_polygon(pts, c)
		"7":
			# Slash diamond (raider).
			var pts := PackedVector2Array([
				Vector2(cx, cy - s),
				Vector2(cx + s * 0.55, cy),
				Vector2(cx, cy + s),
				Vector2(cx - s * 0.55, cy),
			])
			draw_colored_polygon(pts, c)
		"8":
			# Vertical pike.
			draw_rect(Rect2(cx - s * 0.18, cy - s, s * 0.36, s * 2.0), c)
			draw_circle(Vector2(cx, cy - s * 0.95), s * 0.28, c)
		"9":
			# Three bars (legion).
			var bw := s * 0.28
			var gap := s * 0.22
			for i in range(3):
				var x := cx + (i - 1) * (bw + gap) - bw * 0.5
				draw_rect(Rect2(x, cy - s, bw, s * 2.0), c)
		"10":
			# Circle (peasant).
			draw_arc(Vector2(cx, cy), s * 0.85, 0.0, TAU, 24, c, 2.5, true)
			draw_circle(Vector2(cx, cy), s * 0.28, c)
		"jack":
			# Shield.
			var pts := PackedVector2Array([
				Vector2(cx - s * 0.75, cy - s * 0.7),
				Vector2(cx + s * 0.75, cy - s * 0.7),
				Vector2(cx + s * 0.75, cy + s * 0.15),
				Vector2(cx, cy + s),
				Vector2(cx - s * 0.75, cy + s * 0.15),
			])
			draw_colored_polygon(pts, c)
		"queen":
			# Lozenge.
			var pts := PackedVector2Array([
				Vector2(cx, cy - s),
				Vector2(cx + s * 0.7, cy),
				Vector2(cx, cy + s),
				Vector2(cx - s * 0.7, cy),
			])
			draw_colored_polygon(pts, c)
		"king":
			# Banner cross.
			draw_rect(Rect2(cx - s * 0.18, cy - s, s * 0.36, s * 2.0), c)
			draw_rect(Rect2(cx - s * 0.85, cy - s * 0.55, s * 1.7, s * 0.36), c)
		"ace":
			# Hex plate (champion).
			var pts := PackedVector2Array()
			for i in range(6):
				var a := -PI * 0.5 + i * TAU / 6.0
				pts.append(Vector2(cx + cos(a) * s, cy + sin(a) * s))
			draw_colored_polygon(pts, c)
		_:
			draw_circle(Vector2(cx, cy), s * 0.55, c)
