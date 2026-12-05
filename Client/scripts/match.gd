extends Control

const _ERRORS := {
	"not_your_turn": "Сейчас ход соперника",
	"unknown_card": "Неизвестная карта",
	"missing_card": "Такой карты нет в руке",
	"illegal_card": "Нужна карта того же цвета или достоинства",
	"empty_deck": "Колода пуста",
	"already_drew": "За ход можно взять только одну карту",
	"choose_color": "Дама: выберите цвет следующей карты",
	"must_play": "Есть чем покрыть шестёрку — ходите этой картой",
	"round_closed": "В этом раунде ходить уже нельзя",
	"match_over": "Матч уже закончен",
}

const _RANK_LABELS := {
	"jack": "В",
	"queen": "Д",
	"king": "К",
	"ace": "Т",
}

const _COLOR_LABELS := {
	"yellow": "жёлтый",
	"green": "зелёный",
	"blue": "синий",
	"red": "красный",
}

const _CARD_COLORS := {
	"yellow": Color(0.95, 0.78, 0.15),
	"green": Color(0.2, 0.62, 0.28),
	"blue": Color(0.22, 0.42, 0.86),
	"red": Color(0.78, 0.2, 0.18),
}

var _player_id := ""
var _room_id := ""
var _stream_key := ""
var _latest: Dictionary = {}
var _card_key := ""
var _card_buttons: Array[Button] = []

var _stomp: Node
@onready var _url_edit: LineEdit = $Hud/TopWrap/TopPanel/Top/JoinRow/UrlEdit
@onready var _name_edit: LineEdit = $Hud/TopWrap/TopPanel/Top/JoinRow/NameEdit
@onready var _join_button: Button = $Hud/TopWrap/TopPanel/Top/JoinRow/JoinButton
@onready var _bot_button: Button = $Hud/TopWrap/TopPanel/Top/JoinRow/BotButton
var _vs_bot := false
@onready var _status: Label = $Hud/TopWrap/TopPanel/Top/Status
@onready var _damage: Label = $Hud/TopWrap/TopPanel/Top/InfoRow/Damage
@onready var _candle_label: Label = $Hud/TopWrap/TopPanel/Top/InfoRow/CandleLabel
@onready var _candle: ProgressBar = $Hud/TopWrap/TopPanel/Top/InfoRow/Candle
@onready var _discard_note: Label = $Hud/BottomWrap/BottomPanel/Table/DiscardNote
@onready var _discard_row: HBoxContainer = $Hud/BottomWrap/BottomPanel/Table/DiscardRow
var _discard_key := ""
var _deadline_ms := 0.0
var _candle_yours := false
var _turn_seconds := 20
var _fast_speed := 1.8
@onready var _field: Control = $Field
@onready var _hand_row: HBoxContainer = $Hud/BottomWrap/BottomPanel/Table/HandScroll/HandRow
@onready var _order_row: HBoxContainer = $Hud/BottomWrap/BottomPanel/Table/OrderRow
@onready var _top_panel: PanelContainer = $Hud/TopWrap/TopPanel
@onready var _bottom_panel: PanelContainer = $Hud/BottomWrap/BottomPanel
@onready var _hand_title: Label = $Hud/BottomWrap/BottomPanel/Table/HandTitle
@onready var _order_title: Label = $Hud/BottomWrap/BottomPanel/Table/OrderRow/OrderTitle
var _pending_queen := ""
@onready var _deck_label: Label = $Hud/BottomWrap/BottomPanel/Table/DeckHeader/DeckLabel
@onready var _draw_button: Button = $Hud/BottomWrap/BottomPanel/Table/DeckHeader/DrawButton
var _ping: Timer

func _ready() -> void:
	_player_id = "p%s" % str(randi()).sha256_text().substr(0, 8)
	var theme := Theme.new()
	theme.default_font_size = 16
	self.theme = theme
	_style_hud()
	_stomp = load("res://scripts/stomp_socket.gd").new()
	add_child(_stomp)
	_stomp.stomp_connected.connect(_on_stomp_connected)
	_stomp.stomp_message.connect(_on_stomp_message)
	_stomp.stomp_failed.connect(_on_stomp_failed)
	_ping = Timer.new()
	_ping.wait_time = 5.0
	_ping.timeout.connect(_on_ping)
	add_child(_ping)

func _process(_delta: float) -> void:
	_paint_candle()

func _build_ui() -> void:
	_field = load("res://scripts/field_view.gd").new()
	_field.set_anchors_preset(Control.PRESET_FULL_RECT)
	_field.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(_field)

	var hud := Control.new()
	hud.set_anchors_preset(Control.PRESET_FULL_RECT)
	hud.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(hud)

	var top_wrap := MarginContainer.new()
	top_wrap.set_anchors_and_offsets_preset(Control.PRESET_TOP_WIDE)
	top_wrap.grow_vertical = Control.GROW_DIRECTION_END
	top_wrap.add_theme_constant_override("margin_left", 12)
	top_wrap.add_theme_constant_override("margin_right", 12)
	top_wrap.add_theme_constant_override("margin_top", 12)
	top_wrap.mouse_filter = Control.MOUSE_FILTER_IGNORE
	hud.add_child(top_wrap)

	var top_panel := _hud_panel()
	top_wrap.add_child(top_panel)
	var top := VBoxContainer.new()
	top.add_theme_constant_override("separation", 6)
	top_panel.add_child(top)

	var join_row := HBoxContainer.new()
	join_row.add_theme_constant_override("separation", 8)
	top.add_child(join_row)

	_url_edit = LineEdit.new()
	_url_edit.text = "ws://127.0.0.1:8080/ws"
	_url_edit.custom_minimum_size = Vector2(320, 0)
	_url_edit.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	join_row.add_child(_url_edit)

	_name_edit = LineEdit.new()
	_name_edit.text = "Игрок"
	_name_edit.placeholder_text = "Имя"
	_name_edit.custom_minimum_size = Vector2(160, 0)
	join_row.add_child(_name_edit)

	_join_button = Button.new()
	_join_button.text = "В очередь"
	_join_button.pressed.connect(_on_join)
	join_row.add_child(_join_button)

	_bot_button = Button.new()
	_bot_button.text = "Против бота"
	_bot_button.pressed.connect(_on_bot)
	join_row.add_child(_bot_button)

	_status = _hud_label("В очередь — живой соперник. Против бота — партия сразу.")
	top.add_child(_status)

	var info_row := HBoxContainer.new()
	info_row.add_theme_constant_override("separation", 16)
	top.add_child(info_row)

	_damage = _hud_label("По вам: 0 / 101    По сопернику: 0 / 101")
	_damage.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	info_row.add_child(_damage)

	_candle_label = _hud_label("Свечка")
	info_row.add_child(_candle_label)

	_candle = ProgressBar.new()
	_candle.custom_minimum_size = Vector2(180, 18)
	_candle.max_value = 10
	_candle.value = 10
	_candle.show_percentage = false
	_candle.visible = false
	var flame := StyleBoxFlat.new()
	flame.bg_color = Color(0.95, 0.55, 0.12)
	_candle.add_theme_stylebox_override("fill", flame)
	info_row.add_child(_candle)

	var bottom_wrap := MarginContainer.new()
	bottom_wrap.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_WIDE)
	bottom_wrap.grow_vertical = Control.GROW_DIRECTION_BEGIN
	bottom_wrap.add_theme_constant_override("margin_left", 12)
	bottom_wrap.add_theme_constant_override("margin_right", 12)
	bottom_wrap.add_theme_constant_override("margin_bottom", 12)
	bottom_wrap.mouse_filter = Control.MOUSE_FILTER_IGNORE
	hud.add_child(bottom_wrap)

	var bottom_panel := _hud_panel()
	bottom_wrap.add_child(bottom_panel)
	_table = VBoxContainer.new()
	_table.add_theme_constant_override("separation", 6)
	bottom_panel.add_child(_table)

	_discard_note = _hud_label("Сброс пуст — первая карта любая")
	_table.add_child(_discard_note)
	_discard_row = HBoxContainer.new()
	_table.add_child(_discard_row)

	_table.add_child(_section("Рука"))
	_hand_row = _card_row(_table)
	_ensure_order_row()
	var deck_header := HBoxContainer.new()
	deck_header.add_theme_constant_override("separation", 8)
	_table.add_child(deck_header)
	_deck_label = _section("Колода: 0")
	deck_header.add_child(_deck_label)
	_draw_button = Button.new()
	_draw_button.text = "Взять верхнюю"
	_draw_button.disabled = true
	_draw_button.pressed.connect(_on_draw)
	deck_header.add_child(_draw_button)

# Built on demand as well as in _build_ui: a script hot-reloaded into a running game never reruns _build_ui.
func _ensure_order_row() -> void:
	if is_instance_valid(_order_row):
		return
	if not is_instance_valid(_table) or not is_instance_valid(_hand_row):
		return
	var scroll := _hand_row.get_parent()
	_order_row = HBoxContainer.new()
	_order_row.add_theme_constant_override("separation", 6)
	_order_row.visible = false
	_table.add_child(_order_row)
	_table.move_child(_order_row, scroll.get_index() + 1)
	_order_row.add_child(_section("Дама: выберите цвет следующей карты"))
	for color in ["yellow", "green", "blue", "red"]:
		var pick := Button.new()
		pick.text = _color_label(color)
		pick.custom_minimum_size = Vector2(96, 36)
		var ink := _ink(color)
		pick.add_theme_color_override("font_color", ink)
		pick.add_theme_color_override("font_hover_color", ink)
		pick.add_theme_color_override("font_pressed_color", ink)
		pick.add_theme_stylebox_override("normal", _card_style(color, false))
		pick.add_theme_stylebox_override("hover", _card_style(color, true))
		pick.add_theme_stylebox_override("pressed", _card_style(color, true))
		pick.pressed.connect(_on_order.bind(color))
		_order_row.add_child(pick)
	var cancel := Button.new()
	cancel.text = "Отмена"
	cancel.pressed.connect(_hide_order)
	_order_row.add_child(cancel)

func _hud_panel() -> PanelContainer:
	var panel := PanelContainer.new()
	var box := StyleBoxFlat.new()
	box.bg_color = Color(0.04, 0.05, 0.07, 0.78)
	box.set_corner_radius_all(10)
	box.content_margin_left = 12
	box.content_margin_right = 12
	box.content_margin_top = 10
	box.content_margin_bottom = 10
	panel.add_theme_stylebox_override("panel", box)
	return panel

func _hud_label(text: String) -> Label:
	var label := Label.new()
	label.text = text
	label.add_theme_color_override("font_color", Color(0.95, 0.95, 0.97))
	label.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.85))
	label.add_theme_constant_override("outline_size", 4)
	return label

func _section(title: String) -> Label:
	return _hud_label(title)

func _card_row(parent: Node) -> HBoxContainer:
	var scroll := ScrollContainer.new()
	scroll.custom_minimum_size = Vector2(0, 88)
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_AUTO
	scroll.vertical_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	parent.add_child(scroll)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 6)
	scroll.add_child(row)
	return row

func _on_join() -> void:
	_start_match(false)

func _on_bot() -> void:
	_start_match(true)

func _start_match(vs_bot: bool) -> void:
	_vs_bot = vs_bot
	_discard_key = "reset"
	_room_id = ""
	_stream_key = ""
	_card_key = ""
	_latest = {}
	_deadline_ms = 0.0
	_field.reset()
	_join_button.disabled = true
	_bot_button.disabled = true
	var name := _name_edit.text.strip_edges()
	if name == "":
		name = "Игрок"
		_name_edit.text = name
	_status.text = "Подключаемся..."
	_stomp.connect_to(_url_edit.text.strip_edges())

func _on_stomp_connected() -> void:
	_stomp.subscribe("/topic/room-assign/%s" % _player_id)
	var name := _name_edit.text.strip_edges()
	_stomp.send_json("/app/join", {
		"playerId": _player_id,
		"name": name,
		"vsBot": _vs_bot,
	})
	if _vs_bot:
		_status.text = "Матч с ботом"
	else:
		_ping.start()
		_status.text = "Ждём соперника"

func _on_ping() -> void:
	if _room_id != "":
		_ping.stop()
		return
	_stomp.send_json("/app/queue/ping", {"playerId": _player_id})

func _on_stomp_failed(reason: String) -> void:
	_status.text = reason
	_join_button.disabled = false
	_bot_button.disabled = false

func _on_stomp_message(destination: String, body: String) -> void:
	if destination.begins_with("/topic/room-assign/"):
		_on_assign(body)
	elif destination.begins_with("/topic/room/"):
		_on_state(body)

func _on_assign(body: String) -> void:
	var parsed = JSON.parse_string(body)
	if typeof(parsed) != TYPE_DICTIONARY:
		return
	_room_id = str(parsed["roomId"])
	_stream_key = str(parsed["streamKey"])
	_apply_field(parsed)
	_ping.stop()
	_stomp.subscribe("/topic/room/%s/%s" % [_room_id, _stream_key])
	_status.text = "Матч найден"
	await get_tree().create_timer(0.2).timeout
	if _stream_key == "":
		return
	_stomp.send_json("/app/sync", {
		"roomId": _room_id,
		"playerId": _player_id,
		"streamKey": _stream_key,
	})

func _apply_field(msg: Dictionary) -> void:
	if msg.has("fastSpeed"):
		_fast_speed = float(msg["fastSpeed"])
	if msg.has("turnSeconds"):
		_turn_seconds = int(msg["turnSeconds"])
	_field.apply_field(msg)

func _on_state(body: String) -> void:
	var parsed = JSON.parse_string(body)
	if typeof(parsed) != TYPE_DICTIONARY:
		return
	var state: Dictionary = parsed
	var err = state.get("error")
	var phase = state.get("phase")
	if err != null and str(err) != "" and (phase == null or str(phase) == ""):
		_status.text = str(_ERRORS.get(str(err), err))
		return
	_latest = state
	_apply_field(state)
	_deadline_ms = float(state.get("turnDeadlineMs", 0))
	_turn_seconds = int(state.get("turnSeconds", _turn_seconds))
	_show_status(state)
	_refresh_cards(state)
	var units = state.get("units", [])
	var removed = state.get("removed", [])
	if typeof(units) != TYPE_ARRAY:
		units = []
	if typeof(removed) != TYPE_ARRAY:
		removed = []
	_field.show_units(units, removed, float(state.get("speed", 0.01)))

func _show_status(state: Dictionary) -> void:
	var you := int(state.get("you", 1))
	var damage1 := int(state.get("damage1", 0))
	var damage2 := int(state.get("damage2", 0))
	var cap := int(state.get("losingDamage", 101))
	var mine := damage1 if you == 1 else damage2
	var theirs := damage2 if you == 1 else damage1
	_damage.text = "По вам: %d / %d    По сопернику: %d / %d" % [mine, cap, theirs, cap]

	var ordered = state.get("orderedColor")
	_show_discard(state.get("discard"), "" if ordered == null else str(ordered))

	var winner = state.get("winner")
	if winner != null and str(winner) != "":
		_join_button.disabled = false
		_bot_button.disabled = false
		if str(winner) == "draw":
			_status.text = "Ничья"
		elif int(winner) == you:
			_status.text = "Победа. Соперник набрал %d урона" % cap
		else:
			_status.text = "Поражение. По вам %d урона" % cap
		return

	var your_turn := bool(state.get("yourTurn", false))
	var turn := "Ваш ход" if your_turn else "Ход соперника"
	var notice := str(state.get("notice", ""))
	var extra := ""
	if notice == "passed":
		extra = " · нечем ходить"
	elif notice == "played":
		extra = " · на поле вышли юниты"
	elif notice == "queen":
		var ordered_name := _color_label(str(state.get("orderedColor", "")))
		extra = (" · дама: соперник заказал %s" if your_turn else " · дама: вы заказали %s") % ordered_name
	elif notice == "six":
		extra = " · шестёрка: покройте её, берите карты, пока не найдётся" if your_turn else " · соперник кроет шестёрку"
	elif notice == "seven":
		extra = " · семёрка: вы взяли две карты" if your_turn else " · семёрка: соперник берёт две карты"
	elif notice == "red_king":
		extra = " · красный король: вы взяли пять карт" if your_turn else " · красный король: соперник берёт пять карт"
	elif notice == "ace":
		extra = " · туз: соперник пропускает ход" if your_turn else " · туз: вы пропускаете ход"
	elif notice == "drew":
		extra = " · карта взята в руку"
	elif notice == "timeout":
		extra = " · время вышло, взята карта"
	elif notice == "truce":
		extra = " · раунд окончен: карты бьют вполовину, юниты ускорились"
	elif notice == "rush":
		extra = " · юниты ускорились"
	elif notice == "round":
		extra = " · новый раунд"
	if bool(state.get("mustCover", false)) and notice != "six":
		extra += " · покройте шестёрку" if your_turn else " · соперник кроет шестёрку"
	if float(state.get("speed", 0.0)) >= _fast_speed - 0.001 and notice != "rush" and notice != "round" and notice != "truce":
		extra += " · юниты ускорились"
	_status.text = "%s%s · у соперника рука %d" % [
		turn,
		extra,
		int(state.get("opponentHand", 0)),
	]

func _refresh_cards(state: Dictionary) -> void:
	var key := JSON.stringify({
		"hand": state.get("hand", []),
		"yourTurn": state.get("yourTurn", false),
		"phase": state.get("phase", ""),
		"winner": state.get("winner", null),
	})
	if key == _card_key:
		_apply_enabled()
		return
	_card_key = key
	_card_buttons.clear()
	_fill_row(_hand_row, state.get("hand", []))
	_apply_enabled()

func _fill_row(row: HBoxContainer, cards: Variant) -> void:
	for child in row.get_children():
		row.remove_child(child)
		child.free()
	if typeof(cards) != TYPE_ARRAY:
		return
	for card in cards:
		if typeof(card) != TYPE_DICTIONARY:
			continue
		var color := str(card["color"])
		var rank := str(card["rank"])
		var button := Button.new()
		button.text = "%s\n%s" % [_rank_label(rank), _color_label(color)]
		button.custom_minimum_size = Vector2(116, 72)
		var ink := _ink(color)
		button.add_theme_color_override("font_color", ink)
		button.add_theme_color_override("font_hover_color", ink)
		button.add_theme_color_override("font_pressed_color", ink)
		button.add_theme_color_override("font_focus_color", ink)
		button.add_theme_color_override("font_disabled_color", ink)
		button.add_theme_stylebox_override("normal", _card_style(color, false))
		button.add_theme_stylebox_override("disabled", _card_style(color, false))
		button.add_theme_stylebox_override("hover", _card_style(color, true))
		button.add_theme_stylebox_override("pressed", _card_style(color, true))
		button.add_theme_stylebox_override("focus", _card_style(color, true))
		button.pressed.connect(_on_play.bind(color, rank))
		row.add_child(button)
		_card_buttons.append(button)

func _paint_candle() -> void:
	if _candle == null:
		return
	if _deadline_ms <= 0.0 or str(_latest.get("phase", "")) != "BATTLE":
		_candle.visible = false
		_candle_label.text = ""
		return
	var left := (_deadline_ms - Time.get_unix_time_from_system() * 1000.0) / 1000.0
	if left < 0.0:
		left = 0.0
	var yours := bool(_latest.get("yourTurn", false))
	if yours != _candle_yours:
		_candle_yours = yours
		_candle.max_value = maxf(left, 1.0)
	if yours:
		_candle.max_value = float(_turn_seconds)
	_candle.visible = true
	_candle.value = left
	var label := "Свечка %d" % int(ceil(left))
	if _candle_label.text != label:
		_candle_label.text = label
	
func _apply_enabled() -> void:
	var phase := str(_latest.get("phase", ""))
	var your_turn := bool(_latest.get("yourTurn", false))
	var closed := bool(_latest.get("roundClosed", false))
	var locked := not your_turn or phase != "BATTLE" or closed
	for button in _card_buttons:
		button.disabled = locked
	if locked:
		_hide_order()
	var deck_count := int(_latest.get("deck", 0))
	_deck_label.text = "Колода: %d" % deck_count
	var drew := bool(_latest.get("drew", false))
	if bool(_latest.get("mustCover", false)):
		_draw_button.disabled = locked or deck_count == 0 or bool(_latest.get("canPlay", false))
	else:
		_draw_button.disabled = locked or deck_count == 0 or drew

func _on_play(color: String, rank: String) -> void:
	if _room_id == "":
		return
	if rank == "queen":
		_pending_queen = color
		_order_row.visible = true
		return
	_hide_order()
	_send_play(color, rank, "")

func _on_order(order: String) -> void:
	var queen := _pending_queen
	_hide_order()
	if queen == "" or _room_id == "":
		return
	_send_play(queen, "queen", order)

func _hide_order() -> void:
	_pending_queen = ""
	if is_instance_valid(_order_row):
		_order_row.visible = false

func _send_play(color: String, rank: String, order: String) -> void:
	var payload := {
		"roomId": _room_id,
		"playerId": _player_id,
		"streamKey": _stream_key,
		"color": color,
		"rank": rank,
	}
	if order != "":
		payload["orderColor"] = order
	_stomp.send_json("/app/play", payload)

func _on_draw() -> void:
	if _room_id == "":
		return
	_stomp.send_json("/app/draw", {
		"roomId": _room_id,
		"playerId": _player_id,
		"streamKey": _stream_key,
	})

func _show_discard(discard, ordered: String) -> void:
	var key := ""
	if typeof(discard) == TYPE_DICTIONARY:
		key = "%s:%s:%s" % [str(discard["color"]), str(discard["rank"]), ordered]
	if key == _discard_key:
		return
	_discard_key = key
	for child in _discard_row.get_children():
		_discard_row.remove_child(child)
		child.free()
	if typeof(discard) != TYPE_DICTIONARY:
		_discard_note.visible = true
		_discard_note.text = "Сброс пуст — первая карта любая"
		return
	_discard_note.visible = false
	var color := str(discard["color"])
	var rank := str(discard["rank"])
	var face := PanelContainer.new()
	face.custom_minimum_size = Vector2(116, 72)
	face.add_theme_stylebox_override("panel", _card_style(color, false))
	var label := Label.new()
	label.text = "%s\n%s" % [_rank_label(rank), _color_label(color)]
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	label.size_flags_vertical = Control.SIZE_EXPAND_FILL
	label.add_theme_color_override("font_color", _ink(color))
	face.add_child(label)
	_discard_row.add_child(face)
	if ordered == "":
		return
	var order := PanelContainer.new()
	order.custom_minimum_size = Vector2(116, 72)
	order.add_theme_stylebox_override("panel", _card_style(ordered, true))
	var order_label := Label.new()
	order_label.text = "заказан\n%s" % _color_label(ordered)
	order_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	order_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	order_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	order_label.size_flags_vertical = Control.SIZE_EXPAND_FILL
	order_label.add_theme_color_override("font_color", _ink(ordered))
	order.add_child(order_label)
	_discard_row.add_child(order)

func _card_style(color: String, outlined: bool) -> StyleBoxFlat:
	var box := StyleBoxFlat.new()
	box.bg_color = _CARD_COLORS.get(color, Color.GRAY)
	box.set_corner_radius_all(6)
	box.content_margin_left = 8
	box.content_margin_right = 8
	box.content_margin_top = 6
	box.content_margin_bottom = 6
	if outlined:
		box.set_border_width_all(3)
		box.border_color = Color(0.08, 0.06, 0.04)
	return box

func _ink(color: String) -> Color:
	if color == "yellow":
		return Color(0.12, 0.1, 0.08)
	return Color(0.97, 0.96, 0.93)

func _rank_label(rank: String) -> String:
	return str(_RANK_LABELS.get(rank, rank))

func _color_label(color: String) -> String:
	return str(_COLOR_LABELS.get(color, color))
