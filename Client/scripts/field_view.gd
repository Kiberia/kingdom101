extends SubViewportContainer

# Server field stays 2D (x along march, y across lanes). Presentation remaps so the
# local seat always sits NEAR the camera (bottom of view) and the enemy wall is FAR
# (top of view). World X = lane (server y). World Z = depth from home → enemy.
# Capsules/sprites are visuals only — collision stays on the server.

var _units := {}
var _speed := 0.01
# Defaults match shared/field.json so the empty field is framed before room-assign.
var _min_x := 0.0
var _max_x := 12.0
var _min_y := -3.0
var _max_y := 3.0
var _radius := 0.05
var _tick := 0.25
# Playback clock on the server's tick timeline (step * tick seconds), held one tick behind the newest snapshot.
var _clock := -1.0
var _latest_t := 0.0
var _local_step := 0
# Local seat from room/state `you`. 1 → home at minX; 2 → home at maxX.
var _local_player := 1

var _viewport: SubViewport
var _world: Node3D
var _camera: Camera3D
var _ground: MeshInstance3D
var _wall_home: MeshInstance3D
var _wall_enemy: MeshInstance3D
var _wall_decor: Node3D
var _gate_root: Node3D
var _road_root: Node3D
var _unit_root: Node3D
var _backdrop: MeshInstance3D
var _meshes := {} # id -> Node3D
var _paths := {} # id -> MeshInstance3D
var _clouds: Array = [] # fight puffs covering a collision so the tokens vanish inside them
var _floats: Array = [] # rising damage/heal Label3D nodes
var _gate_pads := {} # "x:y" -> MeshInstance3D spawn pad
var _gate_pulse_gen := {} # "x:y" -> int, cancels overlapping pulses
const _FLOAT_DAMAGE := Color(0.95, 0.42, 0.18)
const _FLOAT_HEAL := Color(0.38, 0.88, 0.48)

const _COLORS := {
	"yellow": Color(0.95, 0.78, 0.15),
	"green": Color(0.25, 0.72, 0.32),
	"blue": Color(0.25, 0.48, 0.92),
	"red": Color(0.86, 0.24, 0.22),
}

# Pixel court palette — dark yard, warm home stone, cool enemy stone.
const _FLOOR := Color(0.14, 0.13, 0.12)
const _WALL_YOURS := Color(0.82, 0.76, 0.62)
const _WALL_ENEMY := Color(0.55, 0.58, 0.66)
const _GATE_YOURS := Color(0.88, 0.82, 0.68)
const _GATE_ENEMY := Color(0.58, 0.62, 0.72)
const _ROAD := Color(0.28, 0.24, 0.18)
const _ROAD_EDGE := Color(0.38, 0.34, 0.26)
const _GATE_YS := [-2.0, 0.0, 2.0]
# Elevated rear view: look from behind the home castle toward the enemy wall.
const _CAM_HEIGHT := 5.4
const _CAM_BACK := 4.2
const _CAM_LOOK_ALONG := 0.52
# Sprite width ≈ this many collision diameters (radius*2). Keeps art near the hit disc.
const _UNIT_DIAMS := 2.2

func _ready() -> void:
	stretch = true
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	_build_world()
	_rebuild_field()
	_fit_camera()

func reset() -> void:
	_units.clear()
	_clock = -1.0
	_latest_t = 0.0
	_local_step = 0
	_gate_pulse_gen.clear()
	for id in _meshes.keys():
		_free_node(_meshes[id])
	_meshes.clear()
	for id in _paths.keys():
		_free_node(_paths[id])
	_paths.clear()
	for cloud in _clouds:
		_free_node(cloud["root"])
	_clouds.clear()
	for node in _floats:
		_free_node(node)
	_floats.clear()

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
		_speed = maxf(float(field["speed"]), 0.0)
	# Room/state snapshots carry `you`; keep walls oriented to the local seat.
	if field.has("you"):
		var seat := int(field["you"])
		if seat == 1 or seat == 2:
			_local_player = seat
	_rebuild_field()
	_fit_camera()

# `step` is the server tick counter. Snapshots sent on a play or draw repeat the current step,
# so they refine that tick's sample instead of adding a pause to the timeline.
func show_units(next_units: Array, removed: Array, speed: float, step: int = -1) -> void:
	_speed = maxf(speed, 0.0)
	if step < 0:
		_local_step += 1
		step = _local_step
	var t := float(step) * _tick
	_latest_t = maxf(_latest_t, t)
	if _clock < 0.0 or absf(_latest_t - _delay() - _clock) > _tick * 4.0:
		_clock = _latest_t - _delay()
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
			_add_sample(unit, t, float(server["x"]), float(server["y"]))
			unit["destX"] = float(server["destX"])
			unit["destY"] = float(server["destY"])
			unit["player"] = int(server.get("player", unit["player"]))
			unit["color"] = str(server.get("color", unit["color"]))
			unit["hits"] = int(server.get("hits", unit.get("hits", 1)))
			if server.has("radius"):
				unit["radius"] = float(server["radius"])
			_paint_mesh(id, unit)
		elif gone.has(id):
			var removal: Dictionary = gone[id]
			unit["dying"] = true
			unit["die_t"] = t
			unit["reason"] = str(removal.get("reason", ""))
			unit["cloud"] = unit["reason"] == "collision"
			_add_sample(unit, t, float(removal["x"]), float(removal["y"]))
		else:
			_drop_unit(id)
	var pulsed := {}
	for id in alive:
		if _units.has(id):
			continue
		var server: Dictionary = alive[id]
		var x := float(server["x"])
		var y := float(server["y"])
		var player := int(server.get("player", 1))
		_units[id] = {
			"x": x,
			"y": y,
			"samples": [Vector3(t, x, y)],
			"destX": float(server["destX"]),
			"destY": float(server["destY"]),
			"player": player,
			"color": str(server.get("color", "")),
			"hits": int(server.get("hits", 1)),
			"radius": float(server.get("radius", _radius)),
			"dying": false,
		}
		_ensure_mesh(id, _units[id])
		_meshes[id].visible = false
		_paths[id].visible = false
		# One short pulse per gate that released a unit this snapshot.
		var gate_key := _gate_key(_home_x(player), _nearest_gate_y(y))
		if not pulsed.has(gate_key):
			pulsed[gate_key] = true
			_pulse_gate(player, y)
	_popup_exits(removed)

## Wall-hit / medic-home numbers from this tick's `removed` exits.
func _popup_exits(removed: Array) -> void:
	for removal in removed:
		if typeof(removal) != TYPE_DICTIONARY:
			continue
		if str(removal.get("reason", "")) != "exit":
			continue
		var amount := float(removal.get("power", 0))
		if amount <= 0.05:
			continue
		var heal := str(removal.get("color", "")) == "green"
		_spawn_float(float(removal.get("x", 0)), float(removal.get("y", 0)), amount, heal)

## Bulk Δ on a player's wall meter (truce rebellion / saint heal) — no unit exit.
func popup_wall_delta(wall_player: int, delta: float) -> void:
	if absf(delta) <= 0.05:
		return
	var seat := 1 if wall_player == 1 else 2
	_spawn_float(_home_x(seat), 0.0, absf(delta), delta < 0.0)

func _spawn_float(server_x: float, server_y: float, amount: float, heal: bool) -> void:
	if _unit_root == null or amount <= 0.05:
		return
	var world := _to_world(server_x, server_y)
	var label := Label3D.new()
	label.text = _float_text(amount, heal)
	label.font_size = 72
	label.pixel_size = 0.011
	label.billboard = BaseMaterial3D.BILLBOARD_ENABLED
	label.shaded = false
	label.outline_size = 14
	label.modulate = _FLOAT_HEAL if heal else _FLOAT_DAMAGE
	label.outline_modulate = Color(0.05, 0.05, 0.07, 0.9)
	label.position = Vector3(
		world.x + randf_range(-0.18, 0.18),
		1.15,
		world.z + randf_range(-0.08, 0.08))
	_unit_root.add_child(label)
	_floats.append(label)
	var rise := label.position + Vector3(randf_range(-0.12, 0.12), 1.35, 0.0)
	var tween := create_tween()
	tween.set_parallel(true)
	tween.tween_property(label, "position", rise, 0.9)\
		.set_ease(Tween.EASE_OUT).set_trans(Tween.TRANS_QUAD)
	tween.tween_property(label, "modulate:a", 0.0, 0.7).set_delay(0.28)\
		.set_ease(Tween.EASE_IN).set_trans(Tween.TRANS_QUAD)
	tween.chain().tween_callback(func() -> void:
		_floats.erase(label)
		if is_instance_valid(label):
			label.queue_free()
	)

func _float_text(amount: float, _heal: bool) -> String:
	return str(int(round(amount))) if absf(amount - round(amount)) < 0.05 else ("%.1f" % amount)

func _delay() -> float:
	return _tick + 0.06

func _add_sample(unit: Dictionary, t: float, x: float, y: float) -> void:
	var samples: Array = unit["samples"]
	var last_t := -INF
	if not samples.is_empty():
		var last: Vector3 = samples[-1]
		last_t = last.x
	if absf(last_t - t) < 0.0001:
		samples[-1] = Vector3(t, x, y)
	elif t > last_t:
		samples.append(Vector3(t, x, y))
	while samples.size() > 6:
		samples.remove_at(0)

func _sample_at(samples: Array, at: float) -> Vector2:
	var first: Vector3 = samples[0]
	if at <= first.x:
		return Vector2(first.y, first.z)
	for i in range(samples.size() - 1):
		var a: Vector3 = samples[i]
		var b: Vector3 = samples[i + 1]
		if at <= b.x:
			var f := clampf((at - a.x) / maxf(b.x - a.x, 0.0001), 0.0, 1.0)
			return Vector2(lerpf(a.y, b.y, f), lerpf(a.z, b.z, f))
	var last: Vector3 = samples[-1]
	return Vector2(last.y, last.z)

func _process(delta: float) -> void:
	_step_clouds(delta)
	if _clock < 0.0:
		return
	_clock += delta
	# Ease toward one tick behind the newest snapshot; never play past data we have.
	var aim := _latest_t - _delay()
	_clock += (aim - _clock) * clampf(delta * 1.5, 0.0, 1.0)
	_clock = minf(_clock, _latest_t)
	for id in _units.keys():
		var unit: Dictionary = _units[id]
		var samples: Array = unit["samples"]
		if samples.is_empty():
			continue
		var first: Vector3 = samples[0]
		var shown: bool = _clock >= first.x - 0.0001
		if is_instance_valid(_meshes.get(id)):
			_meshes[id].visible = shown
		if is_instance_valid(_paths.get(id)):
			_paths[id].visible = shown
		if not shown:
			continue
		var pos := _sample_at(samples, _clock)
		unit["x"] = pos.x
		unit["y"] = pos.y
		if unit["dying"]:
			if _clock >= float(unit["die_t"]):
				if unit.get("cloud", false):
					var last: Vector3 = samples[-1]
					_fight_cloud(last.y, last.z)
				_drop_unit(id)
				continue
		_place_mesh(id, unit)

func _build_world() -> void:
	_viewport = SubViewport.new()
	_viewport.own_world_3d = true
	_viewport.transparent_bg = false
	_viewport.handle_input_locally = false
	_viewport.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	_viewport.msaa_3d = Viewport.MSAA_DISABLED
	_viewport.size = Vector2i(960, 720)
	add_child(_viewport)

	_world = Node3D.new()
	_viewport.add_child(_world)

	var env := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_COLOR
	environment.background_color = Color(0.08, 0.09, 0.11)
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	environment.ambient_light_color = Color(0.45, 0.44, 0.42)
	environment.ambient_light_energy = 0.75
	env.environment = environment
	_world.add_child(env)

	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-48, 25, 0)
	sun.light_energy = 0.95
	sun.shadow_enabled = false
	_world.add_child(sun)

	_camera = Camera3D.new()
	_camera.projection = Camera3D.PROJECTION_PERSPECTIVE
	_camera.fov = 42.0
	_camera.current = true
	_camera.near = 0.05
	_camera.far = 80.0
	_world.add_child(_camera)

	_backdrop = MeshInstance3D.new()
	_world.add_child(_backdrop)
	_ground = MeshInstance3D.new()
	_world.add_child(_ground)
	_wall_home = MeshInstance3D.new()
	_world.add_child(_wall_home)
	_wall_enemy = MeshInstance3D.new()
	_world.add_child(_wall_enemy)
	_wall_decor = Node3D.new()
	_world.add_child(_wall_decor)
	_road_root = Node3D.new()
	_world.add_child(_road_root)
	_gate_root = Node3D.new()
	_world.add_child(_gate_root)
	_unit_root = Node3D.new()
	_world.add_child(_unit_root)

func _home_x(player: int) -> float:
	return _min_x if player == 1 else _max_x

func _enemy_x() -> float:
	return _max_x if _local_player == 1 else _min_x

func _field_length() -> float:
	return maxf(absf(_enemy_x() - _home_x(_local_player)), 0.01)

## Server (x,y) → world. Local home is always z≈0 (near), enemy wall at z≈length (far).
func _to_world(sx: float, sy: float) -> Vector3:
	var home := _home_x(_local_player)
	var enemy := _enemy_x()
	var length := absf(enemy - home)
	var along := 0.0
	if length > 0.0001:
		along = (sx - home) / (enemy - home)
	return Vector3(sy, 0.0, along * length)

func _rebuild_field() -> void:
	if _ground == null:
		return
	var length := _field_length()
	var lane_span := maxf(_max_y - _min_y, 0.01)
	var cz := length * 0.5

	# Soft vertical backdrop (pixel lanes art) far behind the enemy wall.
	var back := QuadMesh.new()
	back.size = Vector2(lane_span + 4.0, length + 6.0)
	_backdrop.mesh = back
	var back_mat := _tex_mat(KingdomSprites.FIELD_LANES, Color(0.1, 0.11, 0.13))
	back_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	back_mat.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
	_backdrop.material_override = back_mat
	_backdrop.position = Vector3(0.0, length * 0.28, length + 1.6)
	_backdrop.rotation_degrees = Vector3(0.0, 0.0, 0.0)

	var floor_mesh := PlaneMesh.new()
	floor_mesh.size = Vector2(lane_span + 1.6, length + 1.2)
	_ground.mesh = floor_mesh
	var floor_mat := _mat(_FLOOR)
	floor_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	_ground.material_override = floor_mat
	_ground.position = Vector3(0.0, 0.0, cz)

	_paint_wall(_wall_home, 0.0, lane_span, true)
	_paint_wall(_wall_enemy, length, lane_span, false)
	_rebuild_wall_decor(length, lane_span)
	_rebuild_roads(length, lane_span)
	_rebuild_gates(length)

func _paint_wall(wall: MeshInstance3D, z: float, lane_span: float, ours: bool) -> void:
	var wall_h := 1.35 if ours else 1.55
	var wall_t := 0.55
	var wall_mesh := BoxMesh.new()
	wall_mesh.size = Vector3(lane_span + 1.4, wall_h, wall_t)
	wall.mesh = wall_mesh
	var tex_path := KingdomSprites.WALL_HOME if ours else KingdomSprites.WALL_ENEMY
	var mat := _tex_mat(tex_path, _WALL_YOURS if ours else _WALL_ENEMY)
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	mat.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
	mat.uv1_scale = Vector3(3.0, 1.2, 1.0)
	if ours:
		# See through your own wall so units leaving the gates stay readable.
		mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		mat.albedo_color = Color(1, 1, 1, 0.42)
		mat.cull_mode = BaseMaterial3D.CULL_DISABLED
	else:
		mat.albedo_color = Color(1, 1, 1, 1)
	wall.material_override = mat
	wall.position = Vector3(0.0, wall_h * 0.5, z)

func _rebuild_wall_decor(length: float, lane_span: float) -> void:
	if _wall_decor == null:
		return
	for child in _wall_decor.get_children():
		child.queue_free()
	# Bastion pads + king marks at home (near) and enemy balcony (far).
	for item in [[0.0, true], [length, false]]:
		var z: float = item[0]
		var ours: bool = item[1]
		var tint := _WALL_YOURS if ours else _WALL_ENEMY
		for side in [-1.0, 1.0]:
			var pad := MeshInstance3D.new()
			var cyl := CylinderMesh.new()
			cyl.top_radius = 0.32 if ours else 0.28
			cyl.bottom_radius = 0.34 if ours else 0.3
			cyl.height = 1.6 if ours else 1.85
			pad.mesh = cyl
			var pad_mat := _tex_mat(KingdomSprites.WALL_HOME if ours else KingdomSprites.WALL_ENEMY, tint.darkened(0.08))
			pad_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
			pad_mat.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
			if ours:
				pad_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
				pad_mat.albedo_color = Color(1, 1, 1, 0.4)
				pad_mat.cull_mode = BaseMaterial3D.CULL_DISABLED
			pad.material_override = pad_mat
			pad.position = Vector3(side * (lane_span * 0.5 + 0.15), cyl.height * 0.5, z)
			_wall_decor.add_child(pad)
		# Throne / balcony cue — simple block, readable from rear camera.
		var seat := MeshInstance3D.new()
		var seat_mesh := BoxMesh.new()
		seat_mesh.size = Vector3(0.7, 0.55 if ours else 0.35, 0.4)
		seat.mesh = seat_mesh
		var seat_mat := _flat(tint.lightened(0.08 if ours else 0.02))
		if ours:
			seat_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
			seat_mat.albedo_color = Color(tint.r, tint.g, tint.b, 0.45)
		seat.material_override = seat_mat
		var seat_z := z + (-0.35 if ours else 0.25)
		seat.position = Vector3(0.0, 0.9 if ours else 1.35, seat_z)
		_wall_decor.add_child(seat)

func _rebuild_roads(length: float, lane_span: float) -> void:
	if _road_root == null:
		return
	for child in _road_root.get_children():
		child.queue_free()
	# Three vertical lanes (forward/back) matching gate Y.
	for gate_y in _GATE_YS:
		var lane := MeshInstance3D.new()
		var strip := BoxMesh.new()
		strip.size = Vector3(0.85, 0.01, length - 0.3)
		lane.mesh = strip
		var mat := _mat(Color(_ROAD.r, _ROAD.g, _ROAD.b, 0.92))
		mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		lane.material_override = mat
		lane.position = Vector3(float(gate_y), 0.006, length * 0.5)
		_road_root.add_child(lane)
		# Soft edge rails.
		for side in [-1.0, 1.0]:
			var rail := MeshInstance3D.new()
			var rail_mesh := BoxMesh.new()
			rail_mesh.size = Vector3(0.05, 0.008, length - 0.4)
			rail.mesh = rail_mesh
			var rail_mat := _mat(Color(_ROAD_EDGE.r, _ROAD_EDGE.g, _ROAD_EDGE.b, 0.55))
			rail_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
			rail_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
			rail.material_override = rail_mat
			rail.position = Vector3(float(gate_y) + side * 0.44, 0.005, length * 0.5)
			_road_root.add_child(rail)
	# Outer court rails.
	for edge in [_min_y + 0.2, _max_y - 0.2]:
		var bound := MeshInstance3D.new()
		var bound_mesh := BoxMesh.new()
		bound_mesh.size = Vector3(0.04, 0.006, length - 0.2)
		bound.mesh = bound_mesh
		bound.material_override = _flat(_ROAD_EDGE.darkened(0.15))
		bound.position = Vector3(edge, 0.004, length * 0.5)
		_road_root.add_child(bound)
	# Depth tick marks so forward motion reads clearly.
	var ticks := 8
	for i in ticks:
		var t := (float(i) + 0.5) / float(ticks)
		var tick := MeshInstance3D.new()
		var tick_mesh := BoxMesh.new()
		tick_mesh.size = Vector3(lane_span * 0.55, 0.009, 0.08)
		tick.mesh = tick_mesh
		tick.material_override = _flat(_ROAD_EDGE.lightened(0.08))
		tick.position = Vector3(0.0, 0.007, length * t)
		_road_root.add_child(tick)

func _rebuild_gates(length: float) -> void:
	if _gate_root == null:
		return
	for child in _gate_root.get_children():
		child.queue_free()
	_gate_pads.clear()
	for gate_y in _GATE_YS:
		# Home gates near (z≈0), enemy gates far (z≈length).
		_add_gate_portal(_home_x(_local_player), float(gate_y), 0.0, true)
		_add_gate_portal(_enemy_x(), float(gate_y), length, false)

func _gate_key(gate_x: float, gate_y: float) -> String:
	return "%.3f:%.3f" % [gate_x, gate_y]

func _nearest_gate_y(y: float) -> float:
	var best := _GATE_YS[0]
	var best_d := absf(y - best)
	for gate_y in _GATE_YS:
		var d := absf(y - float(gate_y))
		if d < best_d:
			best_d = d
			best = float(gate_y)
	return best

## Short flash over the spawn pad. Lives under `_unit_root` so field rebuilds do not cut it off.
func _pulse_gate(player: int, y: float) -> void:
	if _unit_root == null:
		return
	var gate_x := _home_x(player)
	var gate_y := _nearest_gate_y(y)
	var key := _gate_key(gate_x, gate_y)
	var gen := int(_gate_pulse_gen.get(key, 0)) + 1
	_gate_pulse_gen[key] = gen
	var ours := player == _local_player
	var stone: Color = _GATE_YOURS if ours else _GATE_ENEMY
	var pad: MeshInstance3D = _gate_pads.get(key)
	if pad != null and is_instance_valid(pad) and pad.has_meta("base_color"):
		stone = pad.get_meta("base_color")
	var world := _to_world(gate_x, gate_y)
	var flash := MeshInstance3D.new()
	var puck := CylinderMesh.new()
	puck.top_radius = 0.22
	puck.bottom_radius = 0.24
	puck.height = 0.08
	flash.mesh = puck
	var mat := _mat(stone.lightened(0.42))
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	mat.albedo_color = Color(stone.r, stone.g, stone.b, 0.92).lightened(0.35)
	flash.material_override = mat
	flash.position = Vector3(world.x, 0.06, world.z)
	_unit_root.add_child(flash)
	var tween := create_tween()
	tween.set_parallel(true)
	tween.tween_property(flash, "scale", Vector3(1.7, 2.2, 1.7), 0.12)\
		.set_ease(Tween.EASE_OUT).set_trans(Tween.TRANS_QUAD)
	tween.tween_property(mat, "albedo_color:a", 0.0, 0.34)\
		.set_ease(Tween.EASE_IN).set_trans(Tween.TRANS_QUAD)
	tween.chain().tween_callback(func() -> void:
		if is_instance_valid(flash):
			flash.queue_free()
	)

func _add_gate_portal(gate_x: float, gate_y: float, z: float, ours: bool) -> void:
	var stone := _GATE_YOURS if ours else _GATE_ENEMY
	var x := float(gate_y)
	# Textured arch plate facing the camera.
	var arch := MeshInstance3D.new()
	var arch_mesh := QuadMesh.new()
	arch_mesh.size = Vector2(0.85, 1.15 if ours else 1.25)
	arch.mesh = arch_mesh
	var arch_mat := _tex_mat(KingdomSprites.GATE, stone.darkened(0.1))
	arch_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	arch_mat.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
	if ours:
		arch_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		arch_mat.albedo_color = Color(1, 1, 1, 0.55)
		arch_mat.cull_mode = BaseMaterial3D.CULL_DISABLED
	arch.material_override = arch_mat
	arch.position = Vector3(x, arch_mesh.size.y * 0.5, z + (-0.02 if ours else 0.02))
	_gate_root.add_child(arch)
	# Spawn pad on the court.
	var pad := MeshInstance3D.new()
	var puck := CylinderMesh.new()
	puck.top_radius = 0.2
	puck.bottom_radius = 0.2
	puck.height = 0.05
	pad.mesh = puck
	var pad_mat := _flat(stone)
	if ours:
		pad_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		pad_mat.albedo_color = Color(stone.r, stone.g, stone.b, 0.55)
	pad.material_override = pad_mat
	pad.position = Vector3(x, 0.03, z + (0.28 if ours else -0.28))
	pad.set_meta("base_color", stone)
	_gate_root.add_child(pad)
	_gate_pads[_gate_key(gate_x, gate_y)] = pad
	for side in [-1.0, 1.0]:
		var cheek := MeshInstance3D.new()
		var cheek_mesh := BoxMesh.new()
		cheek_mesh.size = Vector3(0.16, 1.05 if ours else 1.15, 0.28)
		cheek.mesh = cheek_mesh
		var cheek_mat := _tex_mat(KingdomSprites.WALL_HOME if ours else KingdomSprites.WALL_ENEMY, stone)
		cheek_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		cheek_mat.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
		if ours:
			cheek_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
			cheek_mat.albedo_color = Color(1, 1, 1, 0.5)
			cheek_mat.cull_mode = BaseMaterial3D.CULL_DISABLED
		cheek.material_override = cheek_mat
		cheek.position = Vector3(x + side * 0.42, cheek_mesh.size.y * 0.5, z)
		_gate_root.add_child(cheek)

func _fit_camera() -> void:
	if _camera == null:
		return
	var length := _field_length()
	# Sit behind the home castle, look toward the enemy wall / mid-field.
	_camera.global_position = Vector3(0.0, _CAM_HEIGHT, -_CAM_BACK)
	_camera.look_at(Vector3(0.0, 0.35, length * _CAM_LOOK_ALONG), Vector3.UP)

func _ensure_mesh(id: String, unit: Dictionary) -> void:
	if _meshes.has(id) and is_instance_valid(_meshes[id]):
		_paint_mesh(id, unit)
		_place_mesh(id, unit)
		return
	var root := Node3D.new()
	_unit_root.add_child(root)
	_meshes[id] = root
	var path := MeshInstance3D.new()
	path.mesh = BoxMesh.new()
	_unit_root.add_child(path)
	_paths[id] = path
	_paint_mesh(id, unit)
	_place_mesh(id, unit)

func _paint_mesh(id: String, unit: Dictionary) -> void:
	if not is_instance_valid(_meshes.get(id)):
		return
	var root: Node3D = _meshes[id]
	var color_name := str(unit.get("color", ""))
	var hits := maxi(int(unit.get("hits", 1)), 1)
	var player := int(unit.get("player", 1))
	var r := maxf(float(unit.get("radius", _radius)), 0.005)
	var look := "%s:%d:%d:%d:%f" % [color_name, hits, player, _local_player, r]
	if str(root.get_meta("look", "")) != look:
		root.set_meta("look", look)
		for child in root.get_children():
			child.queue_free()
		_build_token(root, color_name, hits, player, r)
	var path: MeshInstance3D = _paths.get(id)
	if path != null and is_instance_valid(path):
		var color: Color = _COLORS.get(color_name, Color.WHITE)
		var path_mat := _mat(Color(color.r, color.g, color.b, 0.16))
		path_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		path_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		path.material_override = path_mat

func _build_token(root: Node3D, color_name: String, hits: int, player: int, r: float) -> void:
	var color: Color = _COLORS.get(color_name, Color.WHITE)
	var token := KingdomSprites.unit_tex(color_name)
	var hit_r := maxf(r, 0.04)
	# True server hitbox disc — collisions use radius, not the tall billboard.
	var hit := _puck(hit_r, 0.016, Color(color.r, color.g, color.b, 0.6))
	var hit_mat := hit.material_override as StandardMaterial3D
	if hit_mat != null:
		hit_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	hit.position.y = 0.01
	root.add_child(hit)
	# Soft ground shadow ≈ hit disc.
	var shadow := _puck(hit_r * 1.15, 0.01, Color(0.02, 0.02, 0.03, 0.4))
	var shadow_mat := shadow.material_override as StandardMaterial3D
	if shadow_mat != null:
		shadow_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	shadow.position.y = 0.005
	root.add_child(shadow)
	if token != null:
		var sprite := Sprite3D.new()
		sprite.texture = token
		# Fit sprite width to a few collision diameters so art tracks the hit circle.
		var tex_w := maxf(float(token.get_width()), 1.0)
		var tex_h := maxf(float(token.get_height()), 1.0)
		var target_w := hit_r * 2.0 * _UNIT_DIAMS
		var pixel := target_w / tex_w
		sprite.pixel_size = pixel
		sprite.centered = true
		sprite.billboard = BaseMaterial3D.BILLBOARD_ENABLED
		sprite.transparent = true
		sprite.alpha_cut = SpriteBase3D.ALPHA_CUT_DISABLED
		sprite.alpha_antialiasing_mode = BaseMaterial3D.ALPHA_ANTIALIASING_OFF
		sprite.texture_filter = BaseMaterial3D.TEXTURE_FILTER_NEAREST
		# Centered billboard: lift by half sprite height so feet sit on the court.
		var world_h := tex_h * pixel
		sprite.position.y = world_h * 0.5
		# Same silhouette both ways (Civ-1 palette swap). Opponent gets a dark foot-rim.
		if player == _local_player:
			sprite.modulate = Color(1.0, 1.0, 1.0)
		else:
			sprite.modulate = Color(1.05, 1.0, 0.98)
			var rim := _puck(hit_r * 1.25, 0.02, Color(0.05, 0.05, 0.07, 0.85))
			var rim_mat := rim.material_override as StandardMaterial3D
			if rim_mat != null:
				rim_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
			rim.position.y = 0.015
			root.add_child(rim)
		root.add_child(sprite)
		if hits > 1:
			var shown := mini(hits, 3)
			var gap := hit_r * 1.1
			var pip_y := world_h + hit_r * 0.6
			for pip in shown:
				var dot := _puck(hit_r * 0.35, hit_r * 0.4, Color(0.98, 0.98, 0.96))
				dot.position = Vector3(-gap * float(shown - 1) * 0.5 + gap * float(pip), pip_y, 0.0)
				root.add_child(dot)
	else:
		# Fallback colored marker if pixel art failed to load.
		var body := _puck(hit_r, hit_r * 1.2, color)
		body.position.y = hit_r * 0.6
		root.add_child(body)
		_add_trait_mark(root, color_name, hit_r)
		if hits > 1:
			var shown_fb := mini(hits, 3)
			var gap_fb := hit_r * 1.1
			for pip in shown_fb:
				var dot_fb := _puck(hit_r * 0.35, hit_r * 0.4, Color(0.98, 0.98, 0.96))
				dot_fb.position = Vector3(-gap_fb * float(shown_fb - 1) * 0.5 + gap_fb * float(pip), hit_r * 2.2, 0.0)
				root.add_child(dot_fb)

func _add_trait_mark(root: Node3D, color_name: String, r: float) -> void:
	var ink := Color(0.98, 0.97, 0.93)
	if color_name == "yellow":
		ink = Color(0.25, 0.18, 0.05)
	match color_name:
		"red":
			var cone := MeshInstance3D.new()
			var mesh := CylinderMesh.new()
			mesh.top_radius = 0.0
			mesh.bottom_radius = r * 0.32
			mesh.height = r * 0.8
			cone.mesh = mesh
			cone.rotation_degrees = Vector3(-90, 0, 0)
			cone.position = Vector3(0, r * 0.75, -r * 0.1)
			cone.material_override = _flat(ink)
			root.add_child(cone)
		"green":
			root.add_child(_bar(Vector3(r * 1.1, r * 0.2, r * 0.26), ink, r * 0.75))
			root.add_child(_bar(Vector3(r * 0.26, r * 0.2, r * 1.1), ink, r * 0.75))
		"yellow":
			var dot := _puck(r * 0.18, r * 0.2, ink)
			dot.position.y = r * 0.75
			root.add_child(dot)
		"blue":
			for step in 3:
				var bead := _puck(r * 0.14, r * 0.2, ink)
				var along := float(step - 1) * r * 0.36
				bead.position = Vector3(sin(float(step - 1) * 1.6) * r * 0.3, r * 0.75, along)
				root.add_child(bead)

func _puck(radius: float, height: float, color: Color) -> MeshInstance3D:
	var node := MeshInstance3D.new()
	var mesh := CylinderMesh.new()
	mesh.top_radius = radius
	mesh.bottom_radius = radius
	mesh.height = height
	node.mesh = mesh
	node.material_override = _flat(color)
	return node

func _bar(extent: Vector3, color: Color, lift: float) -> MeshInstance3D:
	var node := MeshInstance3D.new()
	var mesh := BoxMesh.new()
	mesh.size = extent
	node.mesh = mesh
	node.position.y = lift
	node.material_override = _flat(color)
	return node

func _flat(color: Color) -> StandardMaterial3D:
	var mat := _mat(color)
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	return mat

func _place_mesh(id: String, unit: Dictionary) -> void:
	if not is_instance_valid(_meshes.get(id)):
		return
	var root: Node3D = _meshes[id]
	var at := _to_world(float(unit["x"]), float(unit["y"]))
	root.position = at
	var dest := _to_world(float(unit["destX"]), float(unit["destY"]))
	# Billboard sprites face the camera; keep a quiet lane path on the ground.
	var path: MeshInstance3D = _paths.get(id)
	if path == null or not is_instance_valid(path):
		return
	var from := Vector3(at.x, 0.02, at.z)
	var to := Vector3(dest.x, 0.02, dest.z)
	var delta := to - from
	delta.y = 0.0
	var span := delta.length()
	var box := path.mesh as BoxMesh
	if box == null:
		box = BoxMesh.new()
		path.mesh = box
	var r := maxf(float(unit.get("radius", _radius)), 0.005)
	box.size = Vector3(r * 0.9, 0.01, maxf(span, 0.001))
	path.position = from.lerp(to, 0.5)
	path.position.y = 0.015
	if span > 0.0001:
		path.look_at(to, Vector3.UP)

func _fight_cloud(x: float, y: float) -> void:
	var at := Vector2(x, y)
	for cloud in _clouds:
		var age := float(cloud["age"])
		if age < 0.55 and at.distance_to(cloud["at"]) < _radius * 5.0:
			return
	var world := _to_world(x, y)
	var root := Node3D.new()
	root.position = Vector3(world.x, 0.35, world.z)
	_unit_root.add_child(root)
	var rng := RandomNumberGenerator.new()
	rng.seed = int(absf(x * 1000.0 + y * 100.0)) + Time.get_ticks_msec()
	var mats: Array[StandardMaterial3D] = []
	for _blob in 9:
		var blob := MeshInstance3D.new()
		var sphere := SphereMesh.new()
		var puff := 0.18 * rng.randf_range(1.0, 1.7)
		sphere.radius = puff
		sphere.height = puff * 2.0
		blob.mesh = sphere
		blob.position = Vector3(
			rng.randf_range(-1.0, 1.0) * 0.22,
			rng.randf_range(0.0, 1.0) * 0.28,
			rng.randf_range(-1.0, 1.0) * 0.22)
		var shade := rng.randf_range(0.8, 0.96)
		var mat := StandardMaterial3D.new()
		mat.albedo_color = Color(shade, shade, shade * 0.97, 0.94)
		mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		mat.roughness = 1.0
		mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		mat.cull_mode = BaseMaterial3D.CULL_DISABLED
		blob.material_override = mat
		mats.append(mat)
		root.add_child(blob)
	_clouds.append({
		"root": root,
		"at": at,
		"age": 0.0,
		"life": 0.9,
		"mats": mats,
		"spin": rng.randf_range(-1.6, 1.6),
	})

func _step_clouds(delta: float) -> void:
	for i in range(_clouds.size() - 1, -1, -1):
		var cloud: Dictionary = _clouds[i]
		cloud["age"] = float(cloud["age"]) + delta
		var age := float(cloud["age"])
		var life := float(cloud["life"])
		if not is_instance_valid(cloud["root"]):
			_clouds.remove_at(i)
			continue
		var root: Node3D = cloud["root"]
		var swell := lerpf(0.82, 1.08, clampf(age / 0.16, 0.0, 1.0))
		var boil := 1.0 + sin(age * 26.0) * 0.05
		root.scale = Vector3.ONE * swell * boil
		root.rotate_y(float(cloud["spin"]) * delta)
		var alpha := 0.94
		var fade_at := life * 0.42
		if age > fade_at:
			alpha = lerpf(0.94, 0.0, clampf((age - fade_at) / (life - fade_at), 0.0, 1.0))
		for mat in cloud["mats"]:
			var tint: Color = mat.albedo_color
			tint.a = alpha
			mat.albedo_color = tint
		if age >= life:
			_free_node(root)
			_clouds.remove_at(i)

func _drop_unit(id: String) -> void:
	_units.erase(id)
	if _meshes.has(id):
		_free_node(_meshes[id])
		_meshes.erase(id)
	if _paths.has(id):
		_free_node(_paths[id])
		_paths.erase(id)

func _free_node(node: Variant) -> void:
	if is_instance_valid(node):
		node.queue_free()

func _tex_mat(path: String, fallback: Color) -> StandardMaterial3D:
	var mat := StandardMaterial3D.new()
	var tex := KingdomSprites.tex(path)
	if tex != null:
		mat.albedo_texture = tex
		mat.albedo_color = Color.WHITE
	else:
		mat.albedo_color = fallback
	mat.roughness = 1.0
	mat.metallic = 0.0
	return mat

func _mat(color: Color) -> StandardMaterial3D:
	var mat := StandardMaterial3D.new()
	mat.albedo_color = color
	mat.roughness = 0.7
	return mat

func _notification(what: int) -> void:
	if what == NOTIFICATION_RESIZED and _viewport != null:
		if size.x > 1.0 and size.y > 1.0:
			_viewport.size = Vector2i(maxi(int(size.x), 2), maxi(int(size.y), 2))
		_fit_camera()
