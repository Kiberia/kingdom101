extends Control

const _ERRORS := {
	"not_your_turn": "Сейчас ход соперника",
	"unknown_card": "Неизвестная карта",
	"missing_card": "Такой карты нет в руке",
	"illegal_card": "Нужна карта того же цвета или достоинства",
	"empty_deck": "Колода пуста",
	"already_drew": "За ход можно взять только одну карту",
	"choose_color": "Трендосетер: выберите цвет следующей карты",
	"must_play": "Есть чем покрыть шестёрку — ходите этой картой",
	"round_closed": "В этом раунде ходить уже нельзя",
	"match_over": "Матч уже закончен",
	"spawning": "Подождите — юниты ещё выходят из ворот",
	"marching": "Подождите — войска ещё на марше",
}

var _player_id := ""
var _room_id := ""
var _stream_key := ""
var _latest: Dictionary = {}
var _card_key := ""
var _hand_cards: Array[Card] = []
## Todo-list hand rows: {color, rank, root, mark, title, button}
var _hand_rows: Array = []

var _stomp: Node
@onready var _join_row: HBoxContainer = $Hud/TopWrap/TopPanel/Top/JoinRow
@onready var _url_edit: LineEdit = $Hud/TopWrap/TopPanel/Top/JoinRow/UrlEdit
@onready var _name_edit: LineEdit = $Hud/TopWrap/TopPanel/Top/JoinRow/NameEdit
@onready var _join_button: Button = $Hud/TopWrap/TopPanel/Top/JoinRow/JoinButton
@onready var _bot_button: Button = $Hud/TopWrap/TopPanel/Top/JoinRow/BotButton
@onready var _log_button: Button = $Hud/TopWrap/TopPanel/Top/JoinRow/LogButton
var _vs_bot := false
@onready var _turn_banner: Label = $Hud/TurnBanner
@onready var _tag_tip: PanelContainer = $Hud/TagTip
@onready var _tip_title: Label = $Hud/TagTip/TipBody/TipTitle
@onready var _tip_text: RichTextLabel = $Hud/TagTip/TipBody/TipText
const _TIP_WIDTH := 280.0
const _TIP_GAP := 10.0
@onready var _menu_button: Button = $Hud/TopWrap/TopPanel/Top/InfoRow/MenuButton
@onready var _status_label: Label = $Hud/TopWrap/TopPanel/Top/InfoRow/StatusLabel
@onready var _hourglass_label: Label = $Hud/TopWrap/TopPanel/Top/InfoRow/HourglassLabel
@onready var _hourglass: ProgressBar = $Hud/TopWrap/TopPanel/Top/InfoRow/Hourglass
@onready var _enemy_title: Label = $Hud/RightWrap/RightPanel/Table/EnemyKing/EnemyStats/EnemyTitle
@onready var _enemy_army: Label = $Hud/RightWrap/RightPanel/Table/EnemyKing/EnemyStats/EnemyArmy
@onready var _enemy_wall: Label = $Hud/RightWrap/RightPanel/Table/EnemyKing/EnemyStats/EnemyWall
@onready var _enemy_portrait: TextureRect = $Hud/RightWrap/RightPanel/Table/EnemyKing/EnemyPortrait
@onready var _player_title: Label = $Hud/RightWrap/RightPanel/Table/PlayerKing/PlayerStats/PlayerTitle
@onready var _player_army: Label = $Hud/RightWrap/RightPanel/Table/PlayerKing/PlayerStats/PlayerArmy
@onready var _player_wall: Label = $Hud/RightWrap/RightPanel/Table/PlayerKing/PlayerStats/PlayerWall
@onready var _player_portrait: TextureRect = $Hud/RightWrap/RightPanel/Table/PlayerKing/PlayerPortrait
@onready var _discard_note: Label = $Hud/RightWrap/RightPanel/Table/DiscardNote
@onready var _discard_slot: CardSlot = $Hud/RightWrap/RightPanel/Table/DiscardRow/DiscardSlot
@onready var _order_hint: PanelContainer = $Hud/RightWrap/RightPanel/Table/DiscardRow/OrderHint
@onready var _order_hint_label: Label = $Hud/RightWrap/RightPanel/Table/DiscardRow/OrderHint/OrderHintLabel
var _discard_key := ""
var _deadline_ms := 0.0
var _hourglass_yours := false
var _turn_seconds := 20
var _fast_speed := 1.8
var _battle_ui := false
var _join_expanded := false
var _last_your_turn := -1
var _turn_flash_gen := 0
var _damage1 := 0.0
var _damage2 := 0.0
var _damage_ready := false
@onready var _field: Control = $Field
@onready var _hand: CardHand = $Hud/RightWrap/RightPanel/Table/Hand
@onready var _hand_list: ScrollContainer = $Hud/RightWrap/RightPanel/Table/HandList
@onready var _hand_rows_box: VBoxContainer = $Hud/RightWrap/RightPanel/Table/HandList/Rows
@onready var _order_row: HBoxContainer = $Hud/RightWrap/RightPanel/Table/OrderRow
@onready var _top_panel: PanelContainer = $Hud/TopWrap/TopPanel
@onready var _right_panel: PanelContainer = $Hud/RightWrap/RightPanel
@onready var _hand_title: Label = $Hud/RightWrap/RightPanel/Table/HandTitle
@onready var _order_title: Label = $Hud/RightWrap/RightPanel/Table/OrderRow/OrderTitle
var _pending_queen := ""
@onready var _deck_label: Label = $Hud/RightWrap/RightPanel/Table/DeckHeader/DeckLabel
@onready var _draw_button: Button = $Hud/RightWrap/RightPanel/Table/DeckHeader/DrawButton
@onready var _log_window: Window = $LogWindow
@onready var _log_scroll: ScrollContainer = $LogWindow/Margin/Scroll
@onready var _log_text: RichTextLabel = $LogWindow/Margin/Scroll/LogText
var _log_key := ""
var _ping: Timer

const _COURT_BG := Color(0.102, 0.114, 0.133) # #1A1D22
const _HUD_PANEL := Color(0.039, 0.051, 0.071, 0.78) # #0A0D12 @ 78%
const _SAND := Color(0.949, 0.549, 0.122) # #F28C1F
const _TEXT := Color(0.949, 0.949, 0.969) # #F2F2F7
const _TURN_FLASH_SEC := 1.2
const _HAND_OK := Color(1, 1, 1, 1)
const _HAND_DIM := Color(0.58, 0.58, 0.62, 0.82)
const _HAND_LOCK := Color(0.72, 0.72, 0.74, 1)
const _PLAY_MOVE_SEC := 0.18
const _ROW_BG := Color(0.07, 0.08, 0.1, 0.92)
const _ROW_BG_OK := Color(0.12, 0.14, 0.12, 0.95)
const _ROW_BG_DIM := Color(0.06, 0.06, 0.07, 0.75)

func _ready() -> void:
	_player_id = "p%s" % str(randi()).sha256_text().substr(0, 8)
	var theme := Theme.new()
	theme.default_font_size = 16
	self.theme = theme
	if CardGlobal.has_layout(LayoutID.KINGDOM_LAYOUT):
		CardGlobal.def_front_layout = LayoutID.KINGDOM_LAYOUT
	if CardGlobal.has_layout(LayoutID.KINGDOM_BACK):
		CardGlobal.def_back_layout = LayoutID.KINGDOM_BACK
	KingdomSprites.clear_cache()
	_style_hud()
	_bind_sprite_icons()
	_style_tag_tip()
	_reset_tag_tip()
	_discard_note.visible = false
	_set_battle_ui(false)
	_log_button.pressed.connect(_show_log_window)
	_menu_button.pressed.connect(_on_menu_pressed)
	_log_window.close_requested.connect(_on_log_close)
	_log_window.hide()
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
	_paint_hourglass()

func _style_hud() -> void:
	# Court backdrop behind field/HUD chrome («Ночной двор»).
	var court := ColorRect.new()
	court.name = "CourtBg"
	court.color = _COURT_BG
	court.mouse_filter = Control.MOUSE_FILTER_IGNORE
	court.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	add_child(court)
	move_child(court, 0)
	_style_panel(_top_panel)
	_style_panel(_right_panel)
	for label in [
		_status_label, _hourglass_label, _discard_note, _hand_title, _order_title, _deck_label,
		_enemy_title, _enemy_army, _enemy_wall, _player_title, _player_army, _player_wall,
	]:
		_style_label(label)
	_enemy_portrait.texture = KingdomSprites.rank_tex("king")
	_player_portrait.texture = KingdomSprites.rank_tex("king")
	_enemy_portrait.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	_player_portrait.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	_turn_banner.add_theme_color_override("font_color", _TEXT)
	_turn_banner.add_theme_font_size_override("font_size", 22)
	var sand := StyleBoxFlat.new()
	sand.bg_color = _SAND
	_hourglass.add_theme_stylebox_override("fill", sand)
	_join_button.pressed.connect(_on_join)
	_bot_button.pressed.connect(_on_bot)
	_draw_button.pressed.connect(_on_draw)
	for color in ["yellow", "green", "blue", "red"]:
		var pick: Button = _order_row.get_node(color.capitalize())
		var ink := KingdomCardResource.ink_for(color)
		pick.add_theme_color_override("font_color", ink)
		pick.add_theme_color_override("font_hover_color", ink)
		pick.add_theme_color_override("font_pressed_color", ink)
		pick.add_theme_stylebox_override("normal", KingdomCardResource.panel_style(color, false))
		pick.add_theme_stylebox_override("hover", KingdomCardResource.panel_style(color, true))
		pick.add_theme_stylebox_override("pressed", KingdomCardResource.panel_style(color, true))
		pick.pressed.connect(_on_order.bind(color))
	var cancel: Button = _order_row.get_node("Cancel")
	cancel.pressed.connect(_hide_order)

func _style_panel(panel: PanelContainer) -> void:
	var box := StyleBoxFlat.new()
	box.bg_color = _HUD_PANEL
	box.set_corner_radius_all(10)
	box.content_margin_left = 12
	box.content_margin_right = 12
	box.content_margin_top = 10
	box.content_margin_bottom = 10
	panel.add_theme_stylebox_override("panel", box)

func _style_label(label: Label) -> void:
	label.add_theme_color_override("font_color", _TEXT)
	label.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.85))
	label.add_theme_constant_override("outline_size", 4)

func _set_battle_ui(active: bool) -> void:
	_battle_ui = active
	_menu_button.visible = active
	if active:
		_join_row.visible = _join_expanded
		_menu_button.text = "Скрыть" if _join_expanded else "Меню"
	else:
		_join_expanded = false
		_join_row.visible = true
		_menu_button.text = "Меню"
		_turn_banner.visible = false
		_turn_flash_gen += 1
		_last_your_turn = -1
	var legend := _top_panel.get_node_or_null("Top/ColorLegend")
	if legend != null:
		legend.visible = not active

func _on_menu_pressed() -> void:
	if not _battle_ui:
		return
	_join_expanded = not _join_expanded
	_join_row.visible = _join_expanded
	_menu_button.text = "Скрыть" if _join_expanded else "Меню"

func _style_tag_tip() -> void:
	var box := StyleBoxFlat.new()
	box.bg_color = _HUD_PANEL
	box.border_color = Color(0.22, 0.24, 0.28, 0.95)
	box.set_border_width_all(1)
	box.set_corner_radius_all(8)
	box.content_margin_left = 12
	box.content_margin_right = 12
	box.content_margin_top = 10
	box.content_margin_bottom = 10
	box.shadow_color = Color(0, 0, 0, 0.55)
	box.shadow_size = 8
	_tag_tip.add_theme_stylebox_override("panel", box)
	_tag_tip.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_tag_tip.custom_minimum_size = Vector2(_TIP_WIDTH, 0)
	_tip_text.custom_minimum_size = Vector2(_TIP_WIDTH - 24.0, 0)
	_tip_title.add_theme_color_override("font_color", _TEXT)
	_tip_title.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.85))
	_tip_title.add_theme_constant_override("outline_size", 2)
	_tip_text.add_theme_color_override("default_color", Color(0.86, 0.87, 0.9, 0.95))
	_tag_tip.visible = false

func _reset_tag_tip() -> void:
	if _tag_tip != null:
		_tag_tip.visible = false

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
	_damage1 = 0.0
	_damage2 = 0.0
	_damage_ready = false
	# Fresh id each attempt so a dropped socket cannot leave a ghost seat that ignores re-join.
	_player_id = "p%s" % str(randi()).sha256_text().substr(0, 8)
	_field.reset()
	_turn_banner.visible = false
	_turn_flash_gen += 1
	_last_your_turn = -1
	_status_label.text = "Подключение…"
	_set_battle_ui(false)
	_log_key = ""
	_log_text.text = ""
	_player_army.text = "Армия: —"
	_enemy_army.text = "Армия: —"
	_player_wall.text = "Урон стены: 0 / 101"
	_enemy_wall.text = "Урон стены: 0 / 101"
	_join_button.disabled = true
	_bot_button.disabled = true
	_ping.stop()
	var name := _name_edit.text.strip_edges()
	if name == "":
		name = "Игрок"
		_name_edit.text = name
	_append_log("Подключаемся...")
	_stomp.connect_to(_url_edit.text.strip_edges())

func _on_stomp_connected() -> void:
	var join_id := _player_id
	_stomp.subscribe("/topic/room-assign/%s" % join_id)
	# Let SUBSCRIBE register before /app/join, or room-assign is published to nobody.
	await get_tree().create_timer(0.15).timeout
	if join_id != _player_id or _room_id != "":
		return
	var name := _name_edit.text.strip_edges()
	_stomp.send_json("/app/join", {
		"playerId": join_id,
		"name": name,
		"vsBot": _vs_bot,
	})
	if _vs_bot:
		_append_log("Матч с ботом")
	else:
		_append_log("Ждём соперника")
		# Immediate ping: eligibility used to expire in 5s while the first timer tick waited 5s.
		_stomp.send_json("/app/queue/ping", {"playerId": join_id})
		_ping.start()

func _on_ping() -> void:
	if _room_id != "":
		_ping.stop()
		return
	_stomp.send_json("/app/queue/ping", {"playerId": _player_id})

func _on_stomp_failed(reason: String) -> void:
	_append_log(reason)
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
	_append_log("Матч найден")
	if _stream_key == "":
		return
	# Server waits for every seat before dealing / opening the hourglass.
	_stomp.send_json("/app/loadingComplete", {
		"roomId": _room_id,
		"playerId": _player_id,
		"streamKey": _stream_key,
	})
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
		_append_log(str(_ERRORS.get(str(err), err)))
		# Undo optimistic play fly if the server rejected the action.
		_discard_key = "reset"
		_card_key = ""
		if not _latest.is_empty():
			var ordered = _latest.get("orderedColor")
			_show_discard(_latest.get("discard"), "" if ordered == null else str(ordered))
			_refresh_cards(_latest)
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
	_field.show_units(units, removed, float(state.get("speed", 0.01)), int(state.get("step", -1)))

func _show_status(state: Dictionary) -> void:
	var you := int(state.get("you", 1))
	var damage1 := float(state.get("damage1", 0))
	var damage2 := float(state.get("damage2", 0))
	var notice := str(state.get("notice", ""))
	_popup_truce_damage(notice, damage1, damage2)
	_damage1 = damage1
	_damage2 = damage2
	_damage_ready = true
	var cap := int(state.get("losingDamage", 101))
	var mine := int(round(damage1 if you == 1 else damage2))
	var theirs := int(round(damage2 if you == 1 else damage1))
	var my_hand := 0
	var hand_cards = state.get("hand", [])
	if typeof(hand_cards) == TYPE_ARRAY:
		my_hand = hand_cards.size()
	var their_hand := int(state.get("opponentHand", 0))
	_player_wall.text = "Урон стены: %d / %d" % [mine, cap]
	_enemy_wall.text = "Урон стены: %d / %d" % [theirs, cap]
	_player_army.text = "Армия: %d" % my_hand
	_enemy_army.text = "Армия: %d" % their_hand

	var ordered = state.get("orderedColor")
	_show_discard(state.get("discard"), "" if ordered == null else str(ordered))

	var phase := str(state.get("phase", ""))
	var winner = state.get("winner")
	var has_winner := winner != null and str(winner) != ""
	if has_winner or phase == "GAMEOVER":
		_set_battle_ui(false)
		_turn_banner.visible = false
		_turn_flash_gen += 1
		_join_button.disabled = false
		_bot_button.disabled = false
		if str(winner) == "draw":
			_status_label.text = "Ничья"
			_log_event("winner:draw", "Ничья")
		elif has_winner and int(winner) == you:
			_status_label.text = "Победа"
			_log_event("winner:you", "Победа. Соперник набрал %d урона" % cap)
		else:
			_status_label.text = "Поражение"
			_log_event("winner:them", "Поражение. По вам %d урона" % cap)
		return

	_set_battle_ui(phase == "BATTLE")
	var your_turn := bool(state.get("yourTurn", false))
	_paint_turn_status(state, your_turn)
	var line := ""
	if notice == "passed":
		line = "Нечем ходить"
	elif notice == "played":
		line = "На поле вышли юниты"
	elif notice == "queen":
		var ordered_name := _color_label(str(state.get("orderedColor", "")))
		line = ("Трендосетер: соперник заказал %s" if your_turn else "Трендосетер: вы заказали %s") % ordered_name
	elif notice == "six":
		line = "Застрельщик: покройте его, берите карты, пока не найдётся" if your_turn else "Соперник кроет Застрельщика"
	elif notice == "seven":
		line = "Агитатор: вы взяли две карты" if your_turn else "Агитатор: соперник берёт две карты"
	elif notice == "red_king":
		line = "Инфильтратор: вы взяли пять карт" if your_turn else "Инфильтратор: соперник берёт пять карт"
	elif notice == "ace":
		line = "Диверсант: соперник пропускает ход" if your_turn else "Диверсант: вы пропускаете ход"
	elif notice == "drew":
		line = "Карта взята в руку"
	elif notice == "timeout":
		line = "Время вышло, взята карта"
	elif notice == "truce":
		line = "Раунд окончен: карты бьют вполовину, юниты ускорились"
	elif notice == "rush":
		line = "Юниты ускорились"
	elif notice == "round":
		line = "Новый раунд"
	if bool(state.get("mustCover", false)) and notice != "six":
		var cover := "Покройте Застрельщика" if your_turn else "Соперник кроет Застрельщика"
		line = cover if line == "" else "%s · %s" % [line, cover]
	if float(state.get("speed", 0.0)) >= _fast_speed - 0.001 and notice != "rush" and notice != "round" and notice != "truce":
		line = "Юниты ускорились" if line == "" else "%s · юниты ускорились" % line
	if line != "":
		_log_event("%s:%s:%s" % [notice, your_turn, line], line)

## Truce / saint change wall meters without unit `exit` — float those bulk deltas once.
func _popup_truce_damage(notice: String, damage1: float, damage2: float) -> void:
	if not _damage_ready or notice != "truce":
		return
	if _field == null:
		return
	var d1 := damage1 - _damage1
	var d2 := damage2 - _damage2
	if absf(d1) > 0.05:
		_field.popup_wall_delta(1, d1)
	if absf(d2) > 0.05:
		_field.popup_wall_delta(2, d2)

func _refresh_cards(state: Dictionary) -> void:
	var key := JSON.stringify({
		"hand": state.get("hand", []),
		"yourTurn": state.get("yourTurn", false),
		"canPlay": state.get("canPlay", false),
		"spawning": state.get("spawning", false),
		"marching": state.get("marching", false),
		"roundClosed": state.get("roundClosed", false),
		"discard": state.get("discard", null),
		"orderedColor": state.get("orderedColor", null),
		"phase": state.get("phase", ""),
		"winner": state.get("winner", null),
	})
	if key == _card_key:
		_apply_enabled()
		return
	_card_key = key
	_fill_hand(state.get("hand", []))
	_apply_enabled()

func _fill_hand(cards: Variant) -> void:
	_clear_hand_rows()
	_hand_cards.clear()
	if is_instance_valid(_hand):
		_hand.clear_and_free()
	if typeof(cards) != TYPE_ARRAY:
		return
	for card in cards:
		if typeof(card) != TYPE_DICTIONARY:
			continue
		var color := str(card["color"])
		var rank := str(card["rank"])
		_hand_rows.append(_make_hand_row(color, rank))

func _clear_hand_rows() -> void:
	for row in _hand_rows:
		var root: Control = row.get("root")
		if is_instance_valid(root):
			root.queue_free()
	_hand_rows.clear()
	if is_instance_valid(_hand_rows_box):
		for child in _hand_rows_box.get_children():
			child.queue_free()

func _make_hand_row(color: String, rank: String) -> Dictionary:
	var root := PanelContainer.new()
	root.mouse_filter = Control.MOUSE_FILTER_STOP
	root.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	var box := StyleBoxFlat.new()
	box.bg_color = _ROW_BG
	box.set_corner_radius_all(6)
	box.content_margin_left = 8
	box.content_margin_right = 8
	box.content_margin_top = 6
	box.content_margin_bottom = 6
	box.border_color = KingdomCardResource.ink_for(color)
	box.set_border_width_all(1)
	root.add_theme_stylebox_override("panel", box)

	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 8)
	root.add_child(row)

	var mark := CheckBox.new()
	mark.focus_mode = Control.FOCUS_NONE
	mark.button_pressed = false
	mark.disabled = true
	mark.mouse_filter = Control.MOUSE_FILTER_IGNORE
	row.add_child(mark)

	var icon := TextureRect.new()
	icon.custom_minimum_size = Vector2(36, 36)
	icon.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	icon.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	icon.texture = KingdomSprites.unit_tex(color)
	icon.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	icon.mouse_filter = Control.MOUSE_FILTER_IGNORE
	row.add_child(icon)

	var texts := VBoxContainer.new()
	texts.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	texts.add_theme_constant_override("separation", 0)
	row.add_child(texts)

	var title := Label.new()
	title.text = "%s · %s" % [_rank_label(rank), _color_label(color)]
	title.add_theme_color_override("font_color", _TEXT)
	title.add_theme_font_size_override("font_size", 14)
	texts.add_child(title)

	var units := int(KingdomCardResource.RANK_UNITS.get(rank, 1))
	var sub := Label.new()
	sub.text = "юнитов: %d" % units
	sub.add_theme_color_override("font_color", Color(0.75, 0.76, 0.8))
	sub.add_theme_font_size_override("font_size", 12)
	texts.add_child(sub)

	var play := Button.new()
	play.text = "Выпустить"
	play.focus_mode = Control.FOCUS_NONE
	play.custom_minimum_size = Vector2(96, 32)
	play.pressed.connect(_on_play.bind(color, rank))
	row.add_child(play)

	root.gui_input.connect(func(event: InputEvent) -> void:
		if event is InputEventMouseButton and event.pressed and event.button_index == MOUSE_BUTTON_LEFT:
			if not play.disabled:
				_on_play(color, rank)
	)
	root.mouse_entered.connect(func() -> void: _show_tag_tip(color, rank, root))
	root.mouse_exited.connect(_reset_tag_tip)
	_hand_rows_box.add_child(root)
	return {
		"color": color,
		"rank": rank,
		"root": root,
		"mark": mark,
		"title": title,
		"button": play,
		"box": box,
	}

func _show_log_window() -> void:
	_log_window.popup()

func _on_log_close() -> void:
	_log_window.hide()

func _log_event(key: String, line: String) -> void:
	if key == _log_key:
		return
	_log_key = key
	_append_log(line)

func _append_log(line: String) -> void:
	if line == "":
		return
	if _log_text.text == "":
		_log_text.text = line
	else:
		_log_text.text = "%s\n%s" % [_log_text.text, line]
	call_deferred("_scroll_log_to_end")

func _scroll_log_to_end() -> void:
	if is_instance_valid(_log_scroll):
		_log_scroll.scroll_vertical = int(_log_scroll.get_v_scroll_bar().max_value)

func _paint_turn_status(state: Dictionary, your_turn: bool) -> void:
	if str(state.get("phase", "")) != "BATTLE":
		_turn_banner.visible = false
		_status_label.text = ""
		_last_your_turn = -1
		return
	if bool(state.get("roundClosed", false)):
		_turn_banner.visible = false
		_status_label.text = "Раунд закрыт"
		_status_label.add_theme_color_override("font_color", _TEXT)
		_last_your_turn = -1
		return
	# Spawn lock: neither seat may act until gate waves finish. March runs with the think timer.
	if bool(state.get("spawning", false)):
		_status_label.text = "Юниты выходят"
		_status_label.add_theme_color_override("font_color", Color(0.86, 0.84, 0.78))
		# Do not flash banner on spawn lock — keep turn-change quiet.
		return
	_status_label.text = "Ваш ход" if your_turn else "Ход соперника"
	var ink := _SAND if your_turn else Color(0.78, 0.82, 0.88)
	_status_label.add_theme_color_override("font_color", ink)
	var flag := 1 if your_turn else 0
	if flag != _last_your_turn:
		_last_your_turn = flag
		_flash_turn_banner(your_turn)

func _flash_turn_banner(your_turn: bool) -> void:
	_turn_flash_gen += 1
	var gen := _turn_flash_gen
	_turn_banner.text = "ВАШ ХОД" if your_turn else "ХОД ПРОТИВНИКА"
	var ink := _SAND if your_turn else Color(0.78, 0.82, 0.88)
	_turn_banner.add_theme_color_override("font_color", ink)
	_turn_banner.visible = true
	await get_tree().create_timer(_TURN_FLASH_SEC).timeout
	if gen == _turn_flash_gen:
		_turn_banner.visible = false

func _paint_hourglass() -> void:
	if _hourglass == null:
		return
	if str(_latest.get("phase", "")) != "BATTLE":
		_hourglass.visible = false
		_hourglass_label.text = ""
		return
	var now_ms := Time.get_unix_time_from_system() * 1000.0
	var turn_left := 0.0
	if _deadline_ms > 0.0:
		turn_left = maxf((_deadline_ms - now_ms) / 1000.0, 0.0)
	var march_until := float(_latest.get("marchUntilMs", 0))
	var march_left := 0.0
	if bool(_latest.get("marching", false)) and march_until > 0.0:
		march_left = maxf((march_until - now_ms) / 1000.0, 0.0)
	# Show the think timer; when march overlaps, also show the 5s field countdown.
	if _deadline_ms <= 0.0 and march_left <= 0.0:
		_hourglass.visible = false
		_hourglass_label.text = ""
		return
	var yours := bool(_latest.get("yourTurn", false))
	var display := turn_left if _deadline_ms > 0.0 else march_left
	if yours != _hourglass_yours:
		_hourglass_yours = yours
		_hourglass.max_value = maxf(display, 1.0)
	if yours and _deadline_ms > 0.0:
		_hourglass.max_value = float(_turn_seconds)
	elif _deadline_ms <= 0.0 and march_left > 0.0:
		_hourglass.max_value = maxf(float(_latest.get("marchMs", 5)) / 1000.0, 1.0)
	_hourglass.visible = true
	_hourglass.value = display
	var label := "%d" % int(ceil(display))
	if march_left > 0.0 and _deadline_ms > 0.0:
		label = "%d · %d" % [int(ceil(turn_left)), int(ceil(march_left))]
	if _hourglass_label.text != label:
		_hourglass_label.text = label

func _apply_enabled() -> void:
	var phase := str(_latest.get("phase", ""))
	var your_turn := bool(_latest.get("yourTurn", false))
	var closed := bool(_latest.get("roundClosed", false))
	var spawning := bool(_latest.get("spawning", false))
	var can_play := bool(_latest.get("canPlay", false))
	# Opponent turn, spawn lock, closed round, or non-battle → whole hand locked.
	# March is concurrent with the think timer — hand stays open.
	var hand_locked := not your_turn or spawning or phase != "BATTLE" or closed
	for row in _hand_rows:
		var root: Control = row.get("root")
		var button: Button = row.get("button")
		var mark: CheckBox = row.get("mark")
		var box: StyleBoxFlat = row.get("box")
		if not is_instance_valid(root) or not is_instance_valid(button):
			continue
		var color := str(row.get("color", ""))
		var rank := str(row.get("rank", ""))
		var legal := (not hand_locked) and can_play and _is_legal_play(color, rank)
		button.disabled = not legal
		if is_instance_valid(mark):
			mark.button_pressed = legal
			mark.disabled = true
		root.modulate = _HAND_OK if legal else (_HAND_LOCK if hand_locked else _HAND_DIM)
		if box != null:
			box.bg_color = _ROW_BG_OK if legal else _ROW_BG_DIM
	if hand_locked:
		_hide_order()
	var deck_count := int(_latest.get("deck", 0))
	_deck_label.text = "Колода: %d" % deck_count
	var drew := bool(_latest.get("drew", false))
	var draw_locked := hand_locked
	if bool(_latest.get("mustCover", false)):
		_draw_button.disabled = draw_locked or deck_count == 0 or can_play
	else:
		_draw_button.disabled = draw_locked or deck_count == 0 or drew

## Client-side legality for hand highlighting only — mirrors MatchFlow.fits.
func _is_legal_play(color: String, rank: String) -> bool:
	# trendsetter (queen) is always legal, including over ordered color / uncovered six.
	if rank == "queen":
		return true
	var discard = _latest.get("discard")
	if typeof(discard) != TYPE_DICTIONARY:
		return true
	var ordered = _latest.get("orderedColor")
	var need_color := str(discard["color"])
	if ordered != null and str(ordered) != "":
		need_color = str(ordered)
	return color == need_color or rank == str(discard["rank"])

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
	_animate_play_to_discard(color, rank, order)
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

func _find_hand_row(color: String, rank: String) -> Dictionary:
	for row in _hand_rows:
		if str(row.get("color", "")) == color and str(row.get("rank", "")) == rank:
			return row
	return {}

## Optimistic: tick the list row off and drop a card face into discard.
func _animate_play_to_discard(color: String, rank: String, order: String) -> void:
	var row := _find_hand_row(color, rank)
	if not row.is_empty():
		_hand_rows.erase(row)
		var root: Control = row.get("root")
		var mark: CheckBox = row.get("mark")
		if is_instance_valid(mark):
			mark.button_pressed = true
		if is_instance_valid(root):
			var tween := create_tween()
			tween.tween_property(root, "modulate:a", 0.0, _PLAY_MOVE_SEC)
			tween.tween_callback(func() -> void:
				if is_instance_valid(root):
					root.queue_free()
			)
	var ordered_key := order if rank == "queen" and order != "" else ""
	_discard_key = "%s:%s:%s" % [color, rank, ordered_key]
	_discard_note.visible = false
	_order_hint.visible = false
	_discard_slot.clear_and_free()
	var top := _make_simple_card(color, rank, false)
	top.move_to(_discard_slot, Card.MoveConfig.new(0.0))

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
	_discard_slot.clear_and_free()
	if typeof(discard) != TYPE_DICTIONARY:
		_discard_note.visible = true
		_discard_note.text = "Сброс пуст — первая карта любая"
		_order_hint.visible = false
		return
	_discard_note.visible = false
	var color := str(discard["color"])
	var rank := str(discard["rank"])
	var top := _make_simple_card(color, rank, false)
	top.move_to(_discard_slot, Card.MoveConfig.new(0.0))
	if ordered == "":
		_order_hint.visible = false
		return
	_order_hint.visible = true
	_order_hint.add_theme_stylebox_override("panel", KingdomCardResource.panel_style(ordered, true))
	_order_hint_label.text = "Заказан\n%s" % _color_label(ordered)
	_order_hint_label.add_theme_color_override("font_color", KingdomCardResource.ink_for(ordered))
	if not _order_hint.mouse_entered.is_connected(_on_order_hint_entered):
		_order_hint.mouse_entered.connect(_on_order_hint_entered)
		_order_hint.mouse_exited.connect(_reset_tag_tip)

func _on_order_hint_entered() -> void:
	var ordered := str(_latest.get("orderedColor", ""))
	if ordered != "":
		_show_tag_tip(ordered, "", _order_hint)

func _bind_sprite_icons() -> void:
	var hourglass_icon := get_node_or_null("Hud/TopWrap/TopPanel/Top/InfoRow/HourglassIcon") as TextureRect
	if hourglass_icon != null:
		hourglass_icon.texture = KingdomSprites.tex(KingdomSprites.HOURGLASS)
		hourglass_icon.visible = hourglass_icon.texture != null
	var deck_icon := get_node_or_null("Hud/RightWrap/RightPanel/Table/DeckHeader/DeckIcon") as TextureRect
	if deck_icon != null:
		deck_icon.texture = KingdomSprites.tex(KingdomSprites.DECK)
		deck_icon.visible = deck_icon.texture != null

func _make_simple_card(color: String, rank: String, in_hand: bool) -> Card:
	var data := KingdomCardResource.from_color_rank(color, rank)
	var card := Card.new(data)
	card.front_layout_name = LayoutID.KINGDOM_LAYOUT
	if CardGlobal.has_layout(LayoutID.KINGDOM_BACK):
		card.back_layout_name = LayoutID.KINGDOM_BACK
	card.undraggable = true
	card.card_hovered.connect(_on_simple_card_hovered.bind(card))
	card.card_unhovered.connect(_reset_tag_tip)
	if in_hand:
		card.card_clicked.connect(_on_simple_card_clicked)
	return card

func _on_simple_card_hovered(card: Card) -> void:
	var data := card.card_data as KingdomCardResource
	if data == null:
		return
	_show_tag_tip(data.color, data.rank, card)

func _on_simple_card_clicked(card: Card) -> void:
	if card.disabled:
		return
	var data := card.card_data as KingdomCardResource
	if data == null:
		return
	_on_play(data.color, data.rank)

func _show_tag_tip(color: String, rank: String, anchor: Control = null) -> void:
	if _tag_tip == null:
		return
	if rank == "":
		_tip_title.text = _color_label(color)
		_tip_text.text = KingdomCardResource.format_tag_blurbs(KingdomCardResource.COLOR_TAGS.get(color, []))
	else:
		_tip_title.text = "%s · %s" % [_rank_label(rank), _color_label(color)]
		_tip_text.text = KingdomCardResource.format_tag_blurbs(KingdomCardResource.card_tags(color, rank))
	_tag_tip.visible = true
	_tag_tip.reset_size()
	# Defer place so fit_content RichTextLabel has real height this frame.
	call_deferred("_place_tag_tip", anchor)

func _place_tag_tip(anchor: Control) -> void:
	if _tag_tip == null or not _tag_tip.visible:
		return
	_tag_tip.reset_size()
	var tip_size: Vector2 = _tag_tip.get_combined_minimum_size()
	tip_size.x = maxf(tip_size.x, _TIP_WIDTH)
	# Cap height so a long blurb never shoves the whole HUD.
	var max_h: float = 260.0
	if size.y > 1.0:
		max_h = minf(size.y * 0.45, 260.0)
	if tip_size.y > max_h:
		tip_size.y = max_h
		_tip_text.scroll_active = true
		_tip_text.custom_minimum_size = Vector2(_TIP_WIDTH - 24.0, max_h - 48.0)
	else:
		_tip_text.scroll_active = false
		_tip_text.custom_minimum_size = Vector2(_TIP_WIDTH - 24.0, 0.0)
	_tag_tip.size = tip_size
	var pos := Vector2.ZERO
	if is_instance_valid(anchor):
		var rect: Rect2 = anchor.get_global_rect()
		# Sit to the left of the hand row / card (field side), aligned to its top.
		pos = Vector2(rect.position.x - tip_size.x - _TIP_GAP, rect.position.y)
	else:
		pos = get_global_mouse_position() + Vector2(16.0, 12.0)
	# Clamp inside the match root.
	var view: Rect2 = get_global_rect()
	pos.x = clampf(pos.x, view.position.x + 8.0, view.end.x - tip_size.x - 8.0)
	pos.y = clampf(pos.y, view.position.y + 8.0, view.end.y - tip_size.y - 8.0)
	_tag_tip.global_position = pos

func _rank_label(rank: String) -> String:
	return str(KingdomCardResource.RANK_LABELS.get(rank, rank))

func _color_label(color: String) -> String:
	return str(KingdomCardResource.COLOR_LABELS.get(color, color))
