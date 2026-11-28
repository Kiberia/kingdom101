extends Control

# id -> { x, y, to_x, to_y, destX, destY, player, color, dying }
# Bounds, radius, and pace come from the server. Nothing here is the source of field numbers.
var _units := {}
var _speed := 0.01
var _min_x := 0.0
var _max_x := 1.0
var _min_y := -1.0
var _max_y := 1.0
var _radius := 0.05
var _tick := 0.5

var _pixel := 1.0
var _origin := Vector2.ZERO

const _COLORS := {
	"yellow": Color(0.95, 0.78, 0.15),
	"green": Color(0.25, 0.72, 0.32),
	"blue": Color(0.25, 0.48, 0.92),
	"red": Color(0.86, 0.24, 0.22),
}

func reset() -> void:
	_units.clear()
	queue_redraw()

func apply_field(field: Dictionary) -> void:
	if field.has("minX"):
		_min_x = float(field["minX"])
	if field.has("maxX"):
		_max_x = float(field["maxX"])
	if field.has("minY"):
		_min_y = float(field["minY"])
	if field.has("maxY"):
		_max_y = float(field["maxY"])
	if field.has("radius"):
		_radius = float(field["radius"])
	if field.has("stepMs"):
		_tick = maxf(float(field["stepMs"]) / 1000.0, 0.05)
	if field.has("speed"):
		_speed = maxf(float(field["speed"]), 0.01)
	queue_redraw()

func show_units(next_units: Array, removed: Array, speed: float) -> void:
	_speed = maxf(speed, 0.01)
	var alive := {}
	for unit in next_units:
		if typeof(unit) == TYPE_DICTIONARY:
			alive[str(unit.get("id", ""))] = unit
	var gone := {}
	for removal in removed:
		if typeof(removal) == TYPE_DICTIONARY:
			gone[str(removal.get("id", ""))] = removal
	for id in _units.keys():
		var unit: Dictionary = _units[id]
		if unit["dying"]:
			continue
		if alive.has(id):
			var server: Dictionary = alive[id]
			unit["to_x"] = float(server["x"])
			unit["to_y"] = float(server["y"])
			unit["destX"] = float(server["destX"])
			unit["destY"] = float(server["destY"])
			unit["player"] = int(server.get("player", unit["player"]))
			unit["color"] = str(server.get("color", unit["color"]))
			if server.has("radius"):
				unit["radius"] = float(server["radius"])
		elif gone.has(id):
			var removal: Dictionary = gone[id]
			unit["dying"] = true
			unit["to_x"] = float(removal["x"])
			unit["to_y"] = float(removal["y"])
		else:
			_units.erase(id)
	for id in alive:
		if _units.has(id):
			continue
		var server: Dictionary = alive[id]
		_units[id] = {
			"x": float(server["x"]),
			"y": float(server["y"]),
			"to_x": float(server["x"]),
			"to_y": float(server["y"]),
			"destX": float(server["destX"]),
			"destY": float(server["destY"]),
			"player": int(server.get("player", 1)),
			"color": str(server.get("color", "")),
			"radius": float(server.get("radius", _radius)),
			"dying": false,
		}
	queue_redraw()

func _process(delta: float) -> void:
	if _units.is_empty():
		return
	for id in _units.keys():
		var unit: Dictionary = _units[id]
		var pos := Vector2(float(unit["x"]), float(unit["y"]))
		var target := Vector2(float(unit["to_x"]), float(unit["to_y"]))
		var dist := pos.distance_to(target)
		# Never slower than the snapshot pace; faster only when a late packet left it a full tick behind.
		var travel := maxf(_speed, dist / _tick) * delta
		if travel >= dist:
			pos = target
			if unit["dying"]:
				_units.erase(id)
				continue
		else:
			pos = pos.move_toward(target, travel)
		unit["x"] = pos.x
		unit["y"] = pos.y
	queue_redraw()

func _draw() -> void:
	if size.x < 10.0 or size.y < 10.0:
		return
	_fit()
	draw_rect(Rect2(Vector2.ZERO, size), Color(0.08, 0.09, 0.11))
	var wall := Color(0.92, 0.92, 0.92)
	draw_line(_to_screen(_min_x, _max_y), _to_screen(_min_x, _min_y), wall, 3.0)
	draw_line(_to_screen(_max_x, _max_y), _to_screen(_max_x, _min_y), wall, 3.0)
	for unit in _units.values():
		var pos := _to_screen(float(unit["x"]), float(unit["y"]))
		var color: Color = _COLORS.get(str(unit["color"]), Color.WHITE)
		var dest := _to_screen(float(unit["destX"]), float(unit["destY"]))
		var radius := float(unit.get("radius", _radius)) * _pixel
		draw_line(pos, dest, Color(color.r, color.g, color.b, 0.35), 1.0)
		draw_circle(pos, radius, color)
		if int(unit["player"]) == 2:
			draw_arc(pos, radius, 0.0, TAU, 24, Color(0.08, 0.08, 0.08), 1.5)

func _fit() -> void:
	var width := maxf(_max_x - _min_x, 0.01)
	var height := maxf(_max_y - _min_y, 0.01)
	var avail_w := maxf(size.x - 8.0, 1.0)
	var avail_h := maxf(size.y - 8.0, 1.0)
	_pixel = minf(avail_w / width, avail_h / height)
	_origin = Vector2(
		(size.x - width * _pixel) * 0.5 - _min_x * _pixel,
		(size.y - height * _pixel) * 0.5 + _max_y * _pixel)

func _to_screen(x: float, y: float) -> Vector2:
	return _origin + Vector2(x * _pixel, -y * _pixel)
