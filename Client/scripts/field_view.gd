extends SubViewportContainer

# Server field is still 2D (x, y). Here that plane is XZ; Y is up.
# Capsules are visuals only — no RigidBody / CharacterBody. Collision stays on the server.
#
# Side convention (matches server spawn): player 1 homes at minX and runs toward maxX;
# player 2 homes at maxX and runs toward minX. Wall tint / towers follow `_local_player`
# from snapshot `you` (defaults to 1 before assign) so the empty field still reads «you» vs «them».

var _units := {}
var _speed := 0.01
# Defaults match shared/field.json so the empty field is already framed before room-assign.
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
var _wall_left: MeshInstance3D
var _wall_right: MeshInstance3D
var _wall_decor: Node3D
var _gate_root: Node3D
var _road_root: Node3D
var _unit_root: Node3D
var _meshes := {} # id -> MeshInstance3D
var _paths := {} # id -> MeshInstance3D
var _clouds: Array = [] # fight puffs covering a collision so the capsules vanish inside them
var _gate_pads := {} # "x:y" -> MeshInstance3D spawn pad
var _gate_pulse_gen := {} # "x:y" -> int, cancels overlapping pulses

const _COLORS := {
	"yellow": Color(0.95, 0.78, 0.15),
	"green": Color(0.25, 0.72, 0.32),
	"blue": Color(0.25, 0.48, 0.92),
	"red": Color(0.86, 0.24, 0.22),
}

# «Ночной двор» palette — court floor, limestone walls, subtle roads.
const _FLOOR := Color(0.102, 0.114, 0.133) # #1A1D22
const _WALL := Color(0.902, 0.902, 0.918) # #E6E6EA limestone
const _WALL_YOURS := Color(0.93, 0.91, 0.86) # warm limestone (home)
const _WALL_ENEMY := Color(0.78, 0.80, 0.86) # cool limestone (them)
const _GATE := Color(0.72, 0.74, 0.78)
const _GATE_YOURS := Color(0.88, 0.84, 0.76)
const _GATE_ENEMY := Color(0.62, 0.66, 0.74)
const _ROAD := Color(0.22, 0.24, 0.28)
const _ROAD_EDGE := Color(0.32, 0.34, 0.38)
# Straight down. Length runs left to right, the three gates sit on horizontal lines.
const _PITCH_DEG := -90.0
const _YAW_DEG := 0.0
const _GATE_YS := [-2.0, 0.0, 2.0]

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
	_speed = maxf(speed, 0.01)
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
	_viewport.msaa_3d = Viewport.MSAA_2X
	_viewport.size = Vector2i(1280, 420)
	add_child(_viewport)

	_world = Node3D.new()
	_viewport.add_child(_world)

	var env := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_COLOR
	environment.background_color = Color(0.06, 0.07, 0.09)
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	# Soft fill — bright ambient turned limestone walls into glowing bars.
	environment.ambient_light_color = Color(0.32, 0.34, 0.38)
	environment.ambient_light_energy = 0.55
	env.environment = environment
	_world.add_child(env)

	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-90, 0, 0)
	sun.light_energy = 0.85
	sun.shadow_enabled = false
	_world.add_child(sun)

	_camera = Camera3D.new()
	_camera.projection = Camera3D.PROJECTION_ORTHOGONAL
	_camera.current = true
	_world.add_child(_camera)

	_ground = MeshInstance3D.new()
	_world.add_child(_ground)
	_wall_left = MeshInstance3D.new()
	_world.add_child(_wall_left)
	_wall_right = MeshInstance3D.new()
	_world.add_child(_wall_right)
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

func _is_ours_wall(wall_x: float) -> bool:
	return absf(wall_x - _home_x(_local_player)) < 0.001

func _rebuild_field() -> void:
	if _ground == null:
		return
	var width := maxf(_max_x - _min_x, 0.01)
	var depth := maxf(_max_y - _min_y, 0.01)
	var cx := (_min_x + _max_x) * 0.5
	var cz := -(_min_y + _max_y) * 0.5

	# Top-down court texture carries floor + wall bands; 3D walls are low ledge accents.
	var floor_mesh := PlaneMesh.new()
	floor_mesh.size = Vector2(width + 0.8, depth + 0.6)
	_ground.mesh = floor_mesh
	_ground.material_override = _tex_mat(KingdomSprites.FIELD_COURT, _FLOOR)
	_ground.position = Vector3(cx, 0.0, cz)

	_paint_wall(_wall_left, _min_x, depth, cz)
	_paint_wall(_wall_right, _max_x, depth, cz)
	_rebuild_wall_decor(depth, cz)
	_rebuild_roads(width, depth, cx, cz)
	_rebuild_gates()

func _paint_wall(wall: MeshInstance3D, wall_x: float, depth: float, cz: float) -> void:
	var ours := _is_ours_wall(wall_x)
	# From orthographic top-down, only wall thickness (X) reads as a band — keep it wide and low.
	var wall_h := 0.12
	var wall_t := 0.55 if ours else 0.48
	var wall_mesh := BoxMesh.new()
	wall_mesh.size = Vector3(wall_t, wall_h, depth + 0.15)
	wall.mesh = wall_mesh
	var mat := _mat(_WALL_YOURS if ours else _WALL_ENEMY)
	mat.albedo_color = mat.albedo_color.darkened(0.08)
	wall.material_override = mat
	wall.position = Vector3(wall_x, wall_h * 0.5, cz)

func _rebuild_wall_decor(depth: float, cz: float) -> void:
	if _wall_decor == null:
		return
	for child in _wall_decor.get_children():
		child.queue_free()
	for wall_x in [_min_x, _max_x]:
		var ours := _is_ours_wall(wall_x)
		var tint := _WALL_YOURS if ours else _WALL_ENEMY
		var cap := tint.lightened(0.08) if ours else tint.darkened(0.12)
		# Flat bastion pads at corners — readable from above, not tall shafts.
		var bastion_r := 0.28 if ours else 0.24
		for side in [-1.0, 1.0]:
			var z: float = cz + float(side) * (depth * 0.5 + 0.02)
			var pad := MeshInstance3D.new()
			var cyl := CylinderMesh.new()
			cyl.top_radius = bastion_r
			cyl.bottom_radius = bastion_r * 1.05
			cyl.height = 0.1
			pad.mesh = cyl
			pad.material_override = _mat(cap)
			pad.position = Vector3(wall_x, 0.06, z)
			_wall_decor.add_child(pad)
			var nub := MeshInstance3D.new()
			var nub_mesh := BoxMesh.new()
			nub_mesh.size = Vector3(bastion_r * 1.1, 0.06, bastion_r * 1.1)
			nub.mesh = nub_mesh
			nub.material_override = _mat(tint.darkened(0.12))
			nub.position = Vector3(wall_x, 0.12, z)
			_wall_decor.add_child(nub)
		_add_run_mark(wall_x, ours, cz)

func _add_run_mark(wall_x: float, ours: bool, cz: float) -> void:
	# Visual only — a short arrow on the court pointing the way units leave this wall.
	var inward := 1.0 if wall_x <= (_min_x + _max_x) * 0.5 else -1.0
	var mark := MeshInstance3D.new()
	var wedge := PrismMesh.new()
	wedge.size = Vector3(0.55, 0.02, 0.28)
	mark.mesh = wedge
	var ink := Color(_GATE_YOURS.r, _GATE_YOURS.g, _GATE_YOURS.b, 0.7) if ours else Color(_GATE_ENEMY.r, _GATE_ENEMY.g, _GATE_ENEMY.b, 0.55)
	var mat := _mat(ink)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	mark.material_override = mat
	mark.position = Vector3(wall_x + inward * 0.55, 0.015, cz)
	# Prism tip along +Z by default; yaw so tip aims along +X (toward enemy from minX).
	mark.rotation_degrees = Vector3(0.0, 90.0 if inward > 0.0 else -90.0, 0.0)
	_wall_decor.add_child(mark)

func _rebuild_roads(width: float, _depth: float, cx: float, cz: float) -> void:
	if _road_root == null:
		return
	for child in _road_root.get_children():
		child.queue_free()
	# Light road division between walls — visual only, no client physics.
	var avenue := MeshInstance3D.new()
	var avenue_mesh := BoxMesh.new()
	avenue_mesh.size = Vector3(maxf(width - 0.5, 0.01), 0.008, 0.55)
	avenue.mesh = avenue_mesh
	var avenue_mat := _mat(Color(_ROAD.r, _ROAD.g, _ROAD.b, 0.95))
	avenue.material_override = avenue_mat
	avenue.position = Vector3(cx, 0.005, cz)
	_road_root.add_child(avenue)
	# Soft edge rails along the lane bounds.
	for edge_y in [_min_y + 0.15, _max_y - 0.15]:
		var rail := MeshInstance3D.new()
		var rail_mesh := BoxMesh.new()
		rail_mesh.size = Vector3(maxf(width - 0.4, 0.01), 0.006, 0.04)
		rail.mesh = rail_mesh
		var rail_mat := _mat(Color(_ROAD_EDGE.r, _ROAD_EDGE.g, _ROAD_EDGE.b, 0.55))
		rail_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		rail.material_override = rail_mat
		rail.position = Vector3(cx, 0.004, -edge_y)
		_road_root.add_child(rail)
	# Dashed center ticks along the avenue (depth is Z in world).
	var span := maxf(width - 1.0, 0.01)
	var ticks := 7
	for i in ticks:
		var t := (float(i) + 0.5) / float(ticks)
		var tick := MeshInstance3D.new()
		var tick_mesh := BoxMesh.new()
		tick_mesh.size = Vector3(0.22, 0.009, 0.08)
		tick.mesh = tick_mesh
		tick.material_override = _mat(_ROAD_EDGE.lightened(0.12))
		tick.position = Vector3(_min_x + 0.5 + span * t, 0.006, cz)
		_road_root.add_child(tick)

func _rebuild_gates() -> void:
	if _gate_root == null:
		return
	for child in _gate_root.get_children():
		child.queue_free()
	_gate_pads.clear()
	var width := maxf(_max_x - _min_x, 0.01)
	for gate_y in _GATE_YS:
		# Lane road groove — still centered on the spawn Y, does not move gate coords.
		var line := MeshInstance3D.new()
		var strip := BoxMesh.new()
		strip.size = Vector3(width - 0.35, 0.01, 0.14)
		line.mesh = strip
		var line_mat := _mat(Color(_ROAD.r, _ROAD.g, _ROAD.b, 0.7))
		line_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		line.material_override = line_mat
		line.position = Vector3((_min_x + _max_x) * 0.5, 0.008, -gate_y)
		_gate_root.add_child(line)
		for gate_x in [_min_x, _max_x]:
			_add_gate_portal(gate_x, gate_y)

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
	var ours := _is_ours_wall(gate_x)
	var stone: Color = _GATE_YOURS if ours else _GATE_ENEMY
	var pad: MeshInstance3D = _gate_pads.get(key)
	if pad != null and is_instance_valid(pad) and pad.has_meta("base_color"):
		stone = pad.get_meta("base_color")
	var flash := MeshInstance3D.new()
	var puck := CylinderMesh.new()
	puck.top_radius = 0.2
	puck.bottom_radius = 0.22
	puck.height = 0.06
	flash.mesh = puck
	var mat := _mat(stone.lightened(0.42))
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	mat.albedo_color = Color(stone.r, stone.g, stone.b, 0.92).lightened(0.35)
	flash.material_override = mat
	flash.position = Vector3(gate_x, 0.05, -gate_y)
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

func _add_gate_portal(gate_x: float, gate_y: float) -> void:
	var ours := _is_ours_wall(gate_x)
	var stone := _GATE_YOURS if ours else _GATE_ENEMY
	var z: float = -gate_y
	# Spawn pad stays exactly on (gate_x, gate_y) — server spawn unchanged.
	var pad := MeshInstance3D.new()
	var puck := CylinderMesh.new()
	puck.top_radius = 0.18
	puck.bottom_radius = 0.18
	puck.height = 0.05
	pad.mesh = puck
	pad.material_override = _mat(stone)
	pad.position = Vector3(gate_x, 0.03, z)
	pad.set_meta("base_color", stone)
	_gate_root.add_child(pad)
	_gate_pads[_gate_key(gate_x, gate_y)] = pad
	# Flat gate cheeks from above — tall pillars read as dots/bars under ortho top-down.
	var flank := 0.28
	for side in [-1.0, 1.0]:
		var cheek := MeshInstance3D.new()
		var cheek_mesh := BoxMesh.new()
		cheek_mesh.size = Vector3(0.34 if ours else 0.3, 0.08, 0.12)
		cheek.mesh = cheek_mesh
		cheek.material_override = _mat(stone.darkened(0.1))
		cheek.position = Vector3(gate_x, 0.05, z + float(side) * flank)
		_gate_root.add_child(cheek)
	var inward := 1.0 if gate_x <= (_min_x + _max_x) * 0.5 else -1.0
	var sill := MeshInstance3D.new()
	var sill_mesh := BoxMesh.new()
	sill_mesh.size = Vector3(0.16, 0.03, flank * 2.0)
	sill.mesh = sill_mesh
	sill.material_override = _mat(stone.darkened(0.2))
	sill.position = Vector3(gate_x + inward * 0.14, 0.02, z)
	_gate_root.add_child(sill)

func _fit_camera() -> void:
	if _camera == null:
		return
	var cx := (_min_x + _max_x) * 0.5
	var cz := -(_min_y + _max_y) * 0.5
	var width := maxf(_max_x - _min_x, 0.01)
	var depth := maxf(_max_y - _min_y, 0.01)
	var aspect := 1.6
	if size.x > 1.0 and size.y > 1.0:
		aspect = size.x / size.y
	var pad := 1.25
	# Ortho size is the full vertical span. Fit both axes so the rectangle stays straight.
	var size_for_depth := depth * pad
	var size_for_width := width * pad / maxf(aspect, 0.01)
	_camera.size = maxf(size_for_depth, size_for_width)
	_camera.rotation_degrees = Vector3(_PITCH_DEG, _YAW_DEG, 0.0)
	_camera.global_position = Vector3(cx, 30.0, cz)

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
		# Quiet lane hint — not a neon debug ray.
		var path_mat := _mat(Color(color.r, color.g, color.b, 0.14))
		path_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		path_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		path.material_override = path_mat

# Everything stays inside r, the server collision radius, so what touches on screen is what collides.
func _build_token(root: Node3D, color_name: String, hits: int, player: int, r: float) -> void:
	var color: Color = _COLORS.get(color_name, Color.WHITE)
	var token := KingdomSprites.unit_tex(color_name)
	# Dark rim marks the opponent relative to local seat (not hard-coded player 2).
	if player != _local_player:
		var rim := _puck(r, r * 0.35, Color(0.05, 0.05, 0.06))
		rim.position.y = r * 0.15
		root.add_child(rim)
	if token != null:
		# Textured puck (not a square Sprite3D — unit jpgs have opaque backdrops).
		var inner := r * (0.78 if player != _local_player else 1.0)
		var body := _puck(inner, r * 0.55, Color.WHITE)
		var mat := StandardMaterial3D.new()
		mat.albedo_texture = token
		mat.albedo_color = Color.WHITE
		mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		mat.texture_filter = BaseMaterial3D.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS
		body.material_override = mat
		body.position.y = r * 0.28
		root.add_child(body)
	else:
		var inner := r * (0.78 if player != _local_player else 1.0)
		if color_name == "yellow":
			var ring := _puck(inner, r * 0.5, color.lightened(0.45))
			ring.position.y = r * 0.25
			root.add_child(ring)
			inner *= 0.72
		var body := _puck(inner, r * 0.6, color)
		body.position.y = r * 0.3
		root.add_child(body)
		_add_trait_mark(root, color_name, r)
	if hits > 1:
		var shown := mini(hits, 3)
		var gap := r * 0.42
		for pip in shown:
			var dot := _puck(r * 0.15, r * 0.2, Color(0.98, 0.98, 0.96))
			dot.position = Vector3(-gap * float(shown - 1) * 0.5 + gap * float(pip), r * 0.85, r * 0.45)
			root.add_child(dot)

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
			# look_at aims -Z at the destination, so the tip points that way.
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
	var x := float(unit["x"])
	var z := -float(unit["y"])
	root.position = Vector3(x, 0.0, z)
	var dest := Vector3(float(unit["destX"]), 0.0, -float(unit["destY"]))
	if dest.distance_to(root.position) > 0.001:
		root.look_at(dest, Vector3.UP)
	var path: MeshInstance3D = _paths.get(id)
	if path == null or not is_instance_valid(path):
		return
	var from := Vector3(x, 0.02, z)
	var delta := dest - from
	delta.y = 0.0
	var length := delta.length()
	var box := path.mesh as BoxMesh
	if box == null:
		box = BoxMesh.new()
		path.mesh = box
	var r := maxf(float(unit.get("radius", _radius)), 0.005)
	box.size = Vector3(r * 0.12, 0.008, maxf(length, 0.001))
	path.position = from.lerp(dest, 0.5)
	path.position.y = 0.015
	if length > 0.0001:
		path.look_at(dest, Vector3.UP)

func _fight_cloud(x: float, y: float) -> void:
	var at := Vector2(x, y)
	# Two touching units span four radii; the puff covers about that, not the whole lane.
	for cloud in _clouds:
		var age := float(cloud["age"])
		if age < 0.55 and at.distance_to(cloud["at"]) < _radius * 5.0:
			return
	var root := Node3D.new()
	root.position = Vector3(x, _radius * 0.8, -y)
	_unit_root.add_child(root)
	var rng := RandomNumberGenerator.new()
	rng.seed = int(absf(x * 1000.0 + y * 100.0)) + Time.get_ticks_msec()
	var mats: Array[StandardMaterial3D] = []
	for _blob in 7:
		var blob := MeshInstance3D.new()
		var sphere := SphereMesh.new()
		var puff := _radius * rng.randf_range(1.2, 1.8)
		sphere.radius = puff
		sphere.height = puff * 2.0
		blob.mesh = sphere
		blob.position = Vector3(
			rng.randf_range(-1.0, 1.0) * _radius * 1.4,
			rng.randf_range(0.0, 1.0) * _radius,
			rng.randf_range(-1.0, 1.0) * _radius * 1.4)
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
		# stretch=true copies our size; keep an explicit fallback for early layout.
		if size.x > 1.0 and size.y > 1.0:
			_viewport.size = Vector2i(maxi(int(size.x), 2), maxi(int(size.y), 2))
		_fit_camera()
