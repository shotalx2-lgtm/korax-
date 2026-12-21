extends Node3D

const SIZE := 5
const TILE := 1.12
const COLORS := [Color("#55f2b0"), Color("#41c7ff"), Color("#a78bfa"), Color("#ffd166")]
var arrows: Array[Dictionary] = []
var arrow_nodes: Array[Node3D] = []
var moves := 0
var removed := 0
var hud: Label
var hint_label: Label
var camera: Camera3D
var board_root: Node3D

func _ready() -> void:
	_make_world()
	_make_ui()
	_new_level()

func _make_world() -> void:
	camera = Camera3D.new()
	camera.position = Vector3(0, 7.7, 9.8)
	camera.rotation_degrees = Vector3(-39, 0, 0)
	camera.current = true
	add_child(camera)
	var light := DirectionalLight3D.new()
	light.rotation_degrees = Vector3(-48, -25, 0)
	light.light_energy = 1.35
	add_child(light)
	var fill := OmniLight3D.new()
	fill.position = Vector3(0, 4, 2)
	fill.light_energy = 0.65
	fill.omni_range = 18
	add_child(fill)
	var env := WorldEnvironment.new()
	var e := Environment.new()
	e.background_mode = Environment.BG_COLOR
	e.background_color = Color("#080f1d")
	e.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	e.ambient_light_color = Color("#91b7d4")
	e.ambient_light_energy = 0.55
	env.environment = e
	add_child(env)
	board_root = Node3D.new()
	add_child(board_root)

func _make_ui() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)
	var panel := PanelContainer.new()
	panel.position = Vector2(24, 28)
	panel.size = Vector2(672, 120)
	var style := StyleBoxFlat.new()
	style.bg_color = Color(0.025, 0.07, 0.10, 0.92)
	style.corner_radius_top_left = 24
	style.corner_radius_top_right = 24
	style.corner_radius_bottom_left = 24
	style.corner_radius_bottom_right = 24
	panel.add_theme_stylebox_override("panel", style)
	layer.add_child(panel)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", 8)
	panel.add_child(v)
	var title := Label.new()
	title.text = "ARROW FLOW 3D"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 30)
	title.add_theme_color_override("font_color", Color("#65f5bb"))
	v.add_child(title)
	hud = Label.new()
	hud.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	hud.add_theme_font_size_override("font_size", 20)
	hud.text = "LEVEL 01   •   MOVES 0   •   0 / 16"
	v.add_child(hud)
	hint_label = Label.new()
	hint_label.position = Vector2(28, 1090)
	hint_label.size = Vector2(664, 54)
	hint_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	hint_label.add_theme_font_size_override("font_size", 19)
	hint_label.add_theme_color_override("font_color", Color("#b7c8d8"))
	layer.add_child(hint_label)
	var row := HBoxContainer.new()
	row.position = Vector2(70, 1160)
	row.size = Vector2(580, 76)
	row.add_theme_constant_override("separation", 18)
	layer.add_child(row)
	_add_button(row, "تلميح", _hint)
	_add_button(row, "تراجع", _undo)
	_add_button(row, "إعادة", _new_level)

func _add_button(parent: Control, caption: String, action: Callable) -> void:
	var b := Button.new()
	b.text = caption
	b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	b.custom_minimum_size = Vector2(0, 64)
	b.add_theme_font_size_override("font_size", 22)
	b.add_theme_color_override("font_color", Color("#e9fff6"))
	var s := StyleBoxFlat.new()
	s.bg_color = Color("#123b39")
	s.corner_radius_top_left = 18
	s.corner_radius_top_right = 18
	s.corner_radius_bottom_left = 18
	s.corner_radius_bottom_right = 18
	b.add_theme_stylebox_override("normal", s)
	b.pressed.connect(action)
	parent.add_child(b)

func _new_level() -> void:
	for n in arrow_nodes:
		if is_instance_valid(n): n.queue_free()
	arrow_nodes.clear()
	arrows.clear()
	moves = 0
	removed = 0
	# A deterministic interwoven starter board. Each arrow occupies one cell.
	var dirs := [Vector2i.RIGHT, Vector2i.DOWN, Vector2i.LEFT, Vector2i.UP]
	var cells := [
		[0,0,0],[1,0,1],[2,0,0],[3,0,1],
		[0,1,1],[1,1,0],[2,1,1],[3,1,0],
		[0,2,0],[1,2,1],[2,2,0],[3,2,1],
		[0,3,1],[1,3,0],[2,3,1],[3,3,0]
	]
	for c in cells:
		var d: Vector2i = dirs[c[2]]
		arrows.append({"cell": Vector2i(c[0],c[1]), "dir": d, "color": COLORS[(c[0]+c[1])%COLORS.size()], "active": true})
	_build_board()
	_update_hud()
	hint_label.text = "أخرج الأسهم التي أمامها طريق مفتوح إلى حافة اللوحة."

func _build_board() -> void:
	for child in board_root.get_children(): child.queue_free()
	for y in range(SIZE):
		for x in range(SIZE):
			var tile := MeshInstance3D.new()
			var box := BoxMesh.new()
			box.size = Vector3(1.04, 0.12, 1.04)
			tile.mesh = box
			tile.position = Vector3((x-2)*TILE, -0.12, (y-2)*TILE)
			var mat := StandardMaterial3D.new()
			mat.albedo_color = Color("#14283a") if (x+y)%2==0 else Color("#1a3042")
			mat.metallic = 0.25
			mat.roughness = 0.32
			tile.material_override = mat
			board_root.add_child(tile)
	for i in range(arrows.size()):
		var a = arrows[i]
		var node := _make_arrow(a)
		board_root.add_child(node)
		arrow_nodes.append(node)

func _make_arrow(a: Dictionary) -> Node3D:
	var root := Node3D.new()
	var cell: Vector2i = a.cell
	root.position = Vector3((cell.x-2)*TILE, 0.10, (cell.y-2)*TILE)
	var d: Vector2i = a.dir
	var angle := 0.0
	if d == Vector2i.RIGHT: angle = PI/2
	elif d == Vector2i.LEFT: angle = -PI/2
	elif d == Vector2i.UP: angle = PI
	root.rotation.y = angle
	var mat := StandardMaterial3D.new()
	mat.albedo_color = a.color
	mat.metallic = 0.55
	mat.roughness = 0.22
	mat.emission_enabled = true
	mat.emission = a.color * 0.28
	var shaft := MeshInstance3D.new()
	var shaft_mesh := BoxMesh.new()
	shaft_mesh.size = Vector3(0.23, 0.16, 0.64)
	shaft.mesh = shaft_mesh
	shaft.position.z = 0.08
	shaft.material_override = mat
	root.add_child(shaft)
	var head := MeshInstance3D.new()
	var cone := CylinderMesh.new()
	cone.top_radius = 0.0
	cone.bottom_radius = 0.25
	cone.height = 0.42
	head.mesh = cone
	head.rotation.x = PI/2
	head.position.z = -0.43
	head.material_override = mat
	root.add_child(head)
	return root

func _input(event: InputEvent) -> void:
	if event is InputEventScreenTouch and event.pressed:
		_try_pick(event.position)
	elif event is InputEventMouseButton and event.pressed and event.button_index == MOUSE_BUTTON_LEFT:
		_try_pick(event.position)

func _try_pick(pos: Vector2) -> void:
	var from := camera.project_ray_origin(pos)
	var dir := camera.project_ray_normal(pos)
	var plane := Plane(Vector3.UP, 0.0)
	var hit = plane.intersects_ray(from, dir)
	if hit == null: return
	var gx := roundi(hit.x / TILE) + 2
	var gy := roundi(hit.z / TILE) + 2
	for i in range(arrows.size()):
		var a = arrows[i]
		if a.active and a.cell == Vector2i(gx,gy):
			_attempt_remove(i)
			return

func _is_clear(index: int) -> bool:
	var a = arrows[index]
	var cell: Vector2i = a.cell
	var d: Vector2i = a.dir
	var p := cell + d
	while p.x >= 0 and p.x < SIZE and p.y >= 0 and p.y < SIZE:
		for j in range(arrows.size()):
			if j != index and arrows[j].active and arrows[j].cell == p:
				return false
		p += d
	return true

func _attempt_remove(index: int) -> void:
	if not _is_clear(index):
		hint_label.text = "السهم محجوب! أزل السهم الذي يعترض طريقه أولًا."
		return
	arrows[index].active = false
	moves += 1
	removed += 1
	var node := arrow_nodes[index]
	var tween := create_tween()
	tween.tween_property(node, "position:y", 1.4, 0.22).set_trans(Tween.TRANS_BACK)
	tween.parallel().tween_property(node, "scale", Vector3.ZERO, 0.22)
	tween.tween_callback(node.queue_free)
	_update_hud()
	if removed == arrows.size():
		hint_label.text = "ممتاز! أنهيت اللغز. اضغط إعادة للعب مرة أخرى."
	else:
		hint_label.text = "رائع! سهم خرج بنجاح."

func _hint() -> void:
	for i in range(arrows.size()):
		if arrows[i].active and _is_clear(i):
			hint_label.text = "تلميح: جرّب السهم المتجه إلى " + _direction_name(arrows[i].dir) + "."
			return
	hint_label.text = "لا يوجد سهم متاح الآن."

func _direction_name(d: Vector2i) -> String:
	if d == Vector2i.RIGHT: return "اليمين"
	if d == Vector2i.LEFT: return "اليسار"
	if d == Vector2i.UP: return "الأعلى"
	return "الأسفل"

func _undo() -> void:
	hint_label.text = "التراجع سيُضاف مع نظام حفظ الحركات في التحديث القادم."

func _update_hud() -> void:
	hud.text = "LEVEL 01   •   MOVES %d   •   %d / %d" % [moves, removed, arrows.size()]
