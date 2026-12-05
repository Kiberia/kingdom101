extends SubViewportContainer

# Server field is still 2D (x, y). Here that plane is XZ; Y is up.
# Capsules are visuals only — no RigidBody / CharacterBody. Collision stays on the server.

var _units := {}
var _speed := 0.01
# Defaults match shared/field.json so the empty field is already framed before room-assign.
var _min_x := 0.0
var _max_x := 12.0
var _min_y := -3.0
var _max_y := 3.0
var _radius := 0.05
var _tick := 0.5

var _viewport: SubViewport
var _world: Node3D
var _camera: Camera3D
var _ground: MeshInstance3D
var _wall_left: MeshInstance3D
var _wall_right: MeshInstance3D
var _unit_root: Node3D
var _meshes := {} # id -> MeshInstance3D
var _paths := {} # id -> MeshInstance3D
var _clouds: Array = [] # fight puffs covering a collision so the capsules vanish inside them

const _COLORS := {
	"yellow": Color(0.95, 0.78, 0.15),
	"green": Color(0.25, 0.72, 0.32),
	"blue": Color(0.25, 0.48, 0.92),
	"red": Color(0.86, 0.24, 0.22),
}

const _FLOOR := Color(0.18, 0.2, 0.23)
const _WALL := Color(0.88, 0.88, 0.9)
# Steeper than 45° so the field reads as a table, not a ground-level corridor.
const _PITCH_DEG := -62.0
const _YAW_DEG := 45.0

func _ready() -> void:
	stretch = true
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	_build_world()
	_rebuild_field()
	_fit_camera()

func reset() -> void:
	_units.clear()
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
	_rebuild_field()
	_fit_camera()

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
			_paint_mesh(id, unit)
		elif gone.has(id):
			var removal: Dictionary = gone[id]
			unit["dying"] = true
			unit["reason"] = str(removal.get("reason", ""))
			unit["to_x"] = float(removal["x"])
			unit["to_y"] = float(removal["y"])
			if unit["reason"] == "collision":
				_fight_cloud(float(removal["x"]), float(removal["y"]))
		else:
			_drop_unit(id)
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
		_ensure_mesh(id, _units[id])

func _process(delta: float) -> void:
	_step_clouds(delta)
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
				_drop_unit(id)
				continue
		else:
			pos = pos.move_toward(target, travel)
		unit["x"] = pos.x
		unit["y"] = pos.y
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
	environment.background_color = Color(0.08, 0.09, 0.11)
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	environment.ambient_light_color = Color(0.55, 0.58, 0.62)
	environment.ambient_light_energy = 0.85
	env.environment = environment
	_world.add_child(env)

	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-50, 35, 0)
	sun.light_energy = 1.15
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
	_unit_root = Node3D.new()
	_world.add_child(_unit_root)

func _rebuild_field() -> void:
	if _ground == null:
		return
	var width := maxf(_max_x - _min_x, 0.01)
	var depth := maxf(_max_y - _min_y, 0.01)
	var cx := (_min_x + _max_x) * 0.5
	var cz := -(_min_y + _max_y) * 0.5

	var floor_mesh := BoxMesh.new()
	floor_mesh.size = Vector3(width, 0.04, depth)
	_ground.mesh = floor_mesh
	_ground.material_override = _mat(_FLOOR)
	_ground.position = Vector3(cx, -0.02, cz)

	# Side walls must read clearly even when no units are on the field yet.
	var wall_h := 0.8
	var wall_t := 0.2
	var wall_mesh := BoxMesh.new()
	wall_mesh.size = Vector3(wall_t, wall_h, depth)
	var wall_mat := _mat(_WALL)
	_wall_left.mesh = wall_mesh
	_wall_left.material_override = wall_mat
	_wall_left.position = Vector3(_min_x, wall_h * 0.5, cz)
	_wall_right.mesh = wall_mesh.duplicate()
	_wall_right.material_override = wall_mat
	_wall_right.position = Vector3(_max_x, wall_h * 0.5, cz)

func _fit_camera() -> void:
	if _camera == null:
		return
	var cx := (_min_x + _max_x) * 0.5
	var cz := -(_min_y + _max_y) * 0.5
	var width := maxf(_max_x - _min_x, 0.01)
	var depth := maxf(_max_y - _min_y, 0.01)
	# Frame from lane depth so a shorter field looks shorter instead of filling the view.
	# Only widen if length would otherwise clip at the current pitch/yaw.
	var half := maxf(depth * 2.6, (width + depth) * 0.35)
	_camera.size = maxf(half, 1.0)
	var dist := maxf(half * 2.8, 10.0)
	var target := Vector3(cx, 0.0, cz)
	# Camera looks down local -Z, so sit on +Z of its basis and aim at the field.
	_camera.rotation_degrees = Vector3(_PITCH_DEG, _YAW_DEG, 0.0)
	_camera.global_position = target + _camera.global_transform.basis.z * dist

func _ensure_mesh(id: String, unit: Dictionary) -> void:
	if _meshes.has(id) and is_instance_valid(_meshes[id]):
		_paint_mesh(id, unit)
		_place_mesh(id, unit)
		return
	var mesh_inst := MeshInstance3D.new()
	mesh_inst.mesh = CapsuleMesh.new()
	_unit_root.add_child(mesh_inst)
	_meshes[id] = mesh_inst
	var path := MeshInstance3D.new()
	path.mesh = BoxMesh.new()
	_unit_root.add_child(path)
	_paths[id] = path
	_paint_mesh(id, unit)
	_place_mesh(id, unit)

func _paint_mesh(id: String, unit: Dictionary) -> void:
	var mesh_inst: MeshInstance3D = _meshes.get(id)
	if mesh_inst == null or not is_instance_valid(mesh_inst):
		return
	var radius := maxf(float(unit.get("radius", _radius)), 0.01)
	var height := radius * 6.0
	var capsule := mesh_inst.mesh as CapsuleMesh
	if capsule == null:
		capsule = CapsuleMesh.new()
		mesh_inst.mesh = capsule
	capsule.radius = radius
	capsule.height = height
	var color: Color = _COLORS.get(str(unit["color"]), Color.WHITE)
	var mat := _mat(color)
	if int(unit["player"]) == 2:
		mat.metallic = 0.35
		mat.roughness = 0.35
		mat.emission_enabled = true
		mat.emission = color.darkened(0.35)
		mat.emission_energy_multiplier = 0.35
	mesh_inst.material_override = mat
	var path: MeshInstance3D = _paths.get(id)
	if path != null and is_instance_valid(path):
		var path_mat := _mat(Color(color.r, color.g, color.b, 0.35))
		path_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
		path.material_override = path_mat

func _place_mesh(id: String, unit: Dictionary) -> void:
	var mesh_inst: MeshInstance3D = _meshes.get(id)
	if mesh_inst == null or not is_instance_valid(mesh_inst):
		return
	var radius := maxf(float(unit.get("radius", _radius)), 0.01)
	var height := radius * 6.0
	var x := float(unit["x"])
	var z := -float(unit["y"])
	mesh_inst.position = Vector3(x, height * 0.5, z)
	var path: MeshInstance3D = _paths.get(id)
	if path == null or not is_instance_valid(path):
		return
	var dest := Vector3(float(unit["destX"]), radius * 0.5, -float(unit["destY"]))
	var from := Vector3(x, radius * 0.5, z)
	var delta := dest - from
	var length := delta.length()
	var box := path.mesh as BoxMesh
	if box == null:
		box = BoxMesh.new()
		path.mesh = box
	box.size = Vector3(maxf(radius * 0.35, 0.01), maxf(radius * 0.35, 0.01), maxf(length, 0.001))
	path.position = from.lerp(dest, 0.5)
	if length > 0.0001:
		path.look_at(dest, Vector3.UP)

func _fight_cloud(x: float, y: float) -> void:
	var at := Vector2(x, y)
	for cloud in _clouds:
		var age := float(cloud["age"])
		if age < 0.55 and at.distance_to(cloud["at"]) < maxf(_radius * 8.0, 0.4):
			return
	var root := Node3D.new()
	var body := maxf(_radius * 6.0, 0.2)
	root.position = Vector3(x, body * 0.55, -y)
	_unit_root.add_child(root)
	var rng := RandomNumberGenerator.new()
	rng.seed = int(absf(x * 1000.0 + y * 100.0)) + Time.get_ticks_msec()
	var mats: Array[StandardMaterial3D] = []
	for _blob in 8:
		var blob := MeshInstance3D.new()
		var sphere := SphereMesh.new()
		var puff := _radius * rng.randf_range(7.0, 12.0)
		sphere.radius = puff
		sphere.height = puff * 2.0
		blob.mesh = sphere
		blob.position = Vector3(
			rng.randf_range(-1.0, 1.0) * _radius * 9.0,
			rng.randf_range(0.0, 1.0) * _radius * 8.0,
			rng.randf_range(-1.0, 1.0) * _radius * 9.0)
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
		var root: Node3D = cloud["root"]
		if not is_instance_valid(root):
			_clouds.remove_at(i)
			continue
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

func _free_node(node: Node) -> void:
	if is_instance_valid(node):
		node.queue_free()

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
