@tool
class_name KingdomCardLayout
extends CardLayout

@onready var _panel: PanelContainer = $PanelContainer
@onready var _portrait: TextureRect = $PanelContainer/Body/PortraitFrame/Portrait
@onready var _units: Label = $PanelContainer/Body/PortraitFrame/Units
@onready var _title: Label = $PanelContainer/Body/Title
@onready var _key_mark: Label = $PanelContainer/Body/KeyMark

func _layout_ready() -> void:
	if card_size == Vector2i.ZERO:
		card_size = Vector2i(120, 168)
	super._layout_ready()

func _update_display() -> void:
	var data := card_resource as KingdomCardResource
	if data == null:
		display_updated.emit()
		return
	if not is_node_ready():
		call_deferred("_update_display")
		return
	var ink := KingdomCardResource.FACE_TEXT
	_panel.add_theme_stylebox_override("panel", KingdomCardResource.panel_style(data.color, false))
	_portrait.texture = KingdomSprites.rank_tex(data.rank)
	_units.text = str(data.units)
	_title.text = data.title
	_key_mark.text = data.key_mark
	_key_mark.visible = data.key_mark != ""
	for label in [_units, _title, _key_mark]:
		label.add_theme_color_override("font_color", ink)
		label.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.75))
		label.add_theme_constant_override("outline_size", 3)
	display_updated.emit()
